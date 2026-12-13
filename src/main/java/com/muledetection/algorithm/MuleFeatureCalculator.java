package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.Transaction;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

// We take the rows for one account and turn them into facts we can explain, like how quickly money left.
@Component
public class MuleFeatureCalculator {

    private final ApplicationConfig config;

    public MuleFeatureCalculator(ApplicationConfig config) {
        this.config = config;
    }

    public AccountFeature calculateFeaturesForAccount(String accountId,
                                                      List<Transaction> incomingTxs,
                                                      List<Transaction> outgoingTxs,
                                                      GraphMetricsCalculator.GraphMetricResult graphMetrics) {
        AccountFeature feature = new AccountFeature(accountId);

        // 1. Transaction Features - Incoming
        BigDecimal totalIn = BigDecimal.ZERO;
        BigDecimal minIn = null;
        BigDecimal maxIn = null;
        Set<String> uniqueSenders = new HashSet<>();

        for (Transaction tx : incomingTxs) {
            BigDecimal amt = tx.getAmount();
            totalIn = totalIn.add(amt);
            if (minIn == null || amt.compareTo(minIn) < 0) minIn = amt;
            if (maxIn == null || amt.compareTo(maxIn) > 0) maxIn = amt;
            uniqueSenders.add(tx.getSenderAccount());
        }

        feature.setIncomingAmount(totalIn);
        feature.setIncomingCount(incomingTxs.size());
        feature.setMinIncomingAmount(minIn != null ? minIn : BigDecimal.ZERO);
        feature.setMaxIncomingAmount(maxIn != null ? maxIn : BigDecimal.ZERO);
        feature.setUniqueSenders(uniqueSenders.size());
        if (!incomingTxs.isEmpty()) {
            feature.setAvgIncomingAmount(totalIn.divide(BigDecimal.valueOf(incomingTxs.size()), 2, RoundingMode.HALF_UP));
        }

        // 2. Transaction Features - Outgoing
        BigDecimal totalOut = BigDecimal.ZERO;
        BigDecimal minOut = null;
        BigDecimal maxOut = null;
        Set<String> uniqueReceivers = new HashSet<>();

        for (Transaction tx : outgoingTxs) {
            BigDecimal amt = tx.getAmount();
            totalOut = totalOut.add(amt);
            if (minOut == null || amt.compareTo(minOut) < 0) minOut = amt;
            if (maxOut == null || amt.compareTo(maxOut) > 0) maxOut = amt;
            uniqueReceivers.add(tx.getReceiverAccount());
        }

        feature.setOutgoingAmount(totalOut);
        feature.setOutgoingCount(outgoingTxs.size());
        feature.setMinOutgoingAmount(minOut != null ? minOut : BigDecimal.ZERO);
        feature.setMaxOutgoingAmount(maxOut != null ? maxOut : BigDecimal.ZERO);
        feature.setUniqueReceivers(uniqueReceivers.size());
        if (!outgoingTxs.isEmpty()) {
            feature.setAvgOutgoingAmount(totalOut.divide(BigDecimal.valueOf(outgoingTxs.size()), 2, RoundingMode.HALF_UP));
        }

        // General Transaction Statistics
        long totalCount = incomingTxs.size() + outgoingTxs.size();
        feature.setTotalTransactions(totalCount);

        BigDecimal grandTotal = totalIn.add(totalOut);
        if (totalCount > 0) {
            feature.setAvgTransactionAmount(grandTotal.divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP));
        }

        Set<String> allCounterparties = new HashSet<>(uniqueSenders);
        allCounterparties.addAll(uniqueReceivers);
        feature.setCounterpartyCount(allCounterparties.size());

        // Both ratio fields here use outgoing divided by incoming. Receiving 100 and sending 90 gives 0.9.
        // The outgoing money could also come from an earlier balance, so this ratio can go above 1.
        if (totalIn.compareTo(BigDecimal.ZERO) > 0) {
            feature.setIncomingOutgoingRatio(totalOut.divide(totalIn, 4, RoundingMode.HALF_UP).doubleValue());
            feature.setPassThroughRatio(totalOut.divide(totalIn, 4, RoundingMode.HALF_UP).doubleValue());
        } else {
            feature.setIncomingOutgoingRatio(0.0);
            feature.setPassThroughRatio(0.0);
        }

        if (uniqueReceivers.size() > 0) {
            feature.setCounterpartyDiversityRatio((double) uniqueSenders.size() / (double) uniqueReceivers.size());
        } else {
            feature.setCounterpartyDiversityRatio((double) uniqueSenders.size());
        }

        // 3. Temporal & Mule Behavioral Analysis: Holding Time & Rapid Transfers
        calculateTemporalMuleFeatures(feature, incomingTxs, outgoingTxs);

        // 4. Graph Metrics Integration
        if (graphMetrics != null) {
            feature.setInDegree(graphMetrics.getInDegree());
            feature.setOutDegree(graphMetrics.getOutDegree());
            feature.setDegree(graphMetrics.getDegree());
            feature.setBetweennessCentrality(graphMetrics.getBetweennessCentrality());
            feature.setPageRank(graphMetrics.getPageRank());
            feature.setConnectedAccountsCount(graphMetrics.getAllNeighbors().size());
        }

        return feature;
    }

    /**
     * Calculates holding time by associating incoming funds with subsequent outgoing transactions.
     * Methodology:
     * - Chronological FIFO matching within configurable window (default 48 hours).
     * - Each incoming transaction is paired with the earliest available subsequent outgoing transaction.
     * - Rapid transfers are defined as transfers occurring within configurable rapid window (e.g. <= 15 minutes).
     */
    public void calculateTemporalMuleFeatures(AccountFeature feature,
                                             List<Transaction> incomingTxs,
                                             List<Transaction> outgoingTxs) {
        // 
        //  outgoingTxs.isEmpty())
        // Without both sides there is no delay to measure. A zero here can mean no match at all.
        // Returning here also skips the burst and hourly calculations below for one-sided accounts.
        if (incomingTxs.isEmpty() || outgoingTxs.isEmpty()) {
            feature.setAvgHoldingTimeMinutes(0.0);
            feature.setMinHoldingTimeMinutes(0.0);
            feature.setMaxHoldingTimeMinutes(0.0);
            feature.setRapidTransferCount(0);
            return;
        }

        // A CSV can be out of order. Sorting copies lets us follow the timeline without rearranging the caller's lists.
        List<Transaction> sortedIn = new ArrayList<>(incomingTxs);
        sortedIn.sort(Comparator.comparing(Transaction::getTimestamp));

        List<Transaction> sortedOut = new ArrayList<>(outgoingTxs);
        sortedOut.sort(Comparator.comparing(Transaction::getTimestamp));

        List<Double> holdingTimesMinutes = new ArrayList<>();
        int rapidCount = 0;
        long maxWindowMinutes = config.getMaxHoldingTimeHours() * 60L;
        int rapidWindowMinutes = config.getRapidTransferWindowMinutes();

        // We pair by time only. For a deposit at 10:00 and the next available payment at 10:05 we record
        // five minutes. This estimate cannot prove that the payment used those exact funds.
        int outIndex = 0;
        for (Transaction inTx : sortedIn) {
            LocalDateTime inTime = inTx.getTimestamp();

            // Find subsequent outgoing transactions
            while (outIndex < sortedOut.size() && sortedOut.get(outIndex).getTimestamp().isBefore(inTime)) {
                outIndex++;
            }

            if (outIndex < sortedOut.size()) {
                Transaction outTx = sortedOut.get(outIndex);
                LocalDateTime outTime = outTx.getTimestamp();

                // Using seconds first preserves short gaps. For example, 30 seconds becomes half a minute.
                double diffMinutes = Duration.between(inTime, outTime).toSeconds() / 60.0;
                if (diffMinutes >= 0 && diffMinutes <= maxWindowMinutes) {
                    holdingTimesMinutes.add(diffMinutes);
                    if (diffMinutes <= rapidWindowMinutes) {
                        rapidCount++;
                    }
                    // Use a payment only once. A payment too late for this deposit stays available for a later one.
                    outIndex++; // Pair used
                }
            }
        }

        if (!holdingTimesMinutes.isEmpty()) {
            double sum = 0;
            double min = Double.MAX_VALUE;
            double max = 0;

            for (Double ht : holdingTimesMinutes) {
                sum += ht;
                if (ht < min) min = ht;
                if (ht > max) max = ht;
            }

            feature.setAvgHoldingTimeMinutes(sum / holdingTimesMinutes.size());
            feature.setMinHoldingTimeMinutes(min);
            feature.setMaxHoldingTimeMinutes(max);
        } else {
            feature.setAvgHoldingTimeMinutes(0.0);
            feature.setMinHoldingTimeMinutes(0.0);
            feature.setMaxHoldingTimeMinutes(0.0);
        }

        feature.setRapidTransferCount(rapidCount);

        // Transaction bursts & transactions per hour
        List<Transaction> allTxs = new ArrayList<>(incomingTxs);
        allTxs.addAll(outgoingTxs);
        allTxs.sort(Comparator.comparing(Transaction::getTimestamp));

        if (allTxs.size() >= 2) {
            LocalDateTime first = allTxs.get(0).getTimestamp();
            LocalDateTime last = allTxs.get(allTxs.size() - 1).getTimestamp();
            // Even when all the transfers happened within minutes we need a nonzero divisor for the hourly rate.
            long totalHours = Math.max(1, Duration.between(first, last).toHours());
            feature.setTransactionsPerHour((double) allTxs.size() / (double) totalHours);

            // Bursts: count occurrences where 4+ transactions happen in a 60-minute rolling window
            int burstCount = 0;
            // Start a new window at each payment. Windows can overlap, so one busy period can add several bursts.
            // The comparison below uses whole minutes, which drops any leftover seconds.
            int burstThreshold = config.getBurstThresholdCount();
            for (int i = 0; i < allTxs.size(); i++) {
                LocalDateTime start = allTxs.get(i).getTimestamp();
                int countInHour = 0;
                for (int j = i; j < allTxs.size(); j++) {
                    if (Duration.between(start, allTxs.get(j).getTimestamp()).toMinutes() <= 60) {
                        countInHour++;
                    } else {
                        break;
                    }
                }
                if (countInHour >= burstThreshold) {
                    burstCount++;
                }
            }
            feature.setBurstCount(burstCount);
        }
    }
}

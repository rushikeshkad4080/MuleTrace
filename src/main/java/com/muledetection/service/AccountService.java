package com.muledetection.service;

import com.muledetection.algorithm.GraphMetricsCalculator;
import com.muledetection.dto.AccountInvestigationDTO;
import com.muledetection.exception.ResourceNotFoundException;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.RiskCategory;
import com.muledetection.model.RiskResult;
import com.muledetection.model.Transaction;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

// This brings the score, measurements and linked accounts together for the investigation screen.
@Service
public class AccountService {

    private final DetectionService detectionService;
    private final CSVService csvService;
    private final GraphService graphService;

    public AccountService(DetectionService detectionService, CSVService csvService, GraphService graphService) {
        this.detectionService = detectionService;
        this.csvService = csvService;
        this.graphService = graphService;
    }

    public AccountInvestigationDTO getInvestigationProfile(String accountId) {
        return getInvestigationProfile(accountId, getAccountTransactions(accountId));
    }

    // The archive already has the right rows grouped by account. Accepting those rows here lets the
    // screen and saved reports use the same calculations without searching the full dataset again.
    AccountInvestigationDTO getInvestigationProfile(String accountId, List<Transaction> transactions) {
        RiskResult riskResult = detectionService.getRiskResultForAccount(accountId);
        AccountFeature feature = detectionService.getFeatureForAccount(accountId);

        if (riskResult == null && feature == null) {
            throw new ResourceNotFoundException("Account " + accountId + " not found in current dataset.");
        }

        AccountInvestigationDTO dto = new AccountInvestigationDTO();
        dto.setAccountId(accountId);

        if (riskResult != null) {
            dto.setRiskScore(riskResult.getRiskScore());
            dto.setRiskCategory(riskResult.getRiskCategory());
            dto.setIndicators(riskResult.getIndicators());
            dto.setExplanation(riskResult.getExplanation());
            dto.setRuleScore(riskResult.getRuleScore());
            dto.setAnomalyScore(riskResult.getAnomalyScore());
            dto.setClusterId(riskResult.getClusterId());
        }

        if (feature != null) {
            dto.setIncomingAmount(feature.getIncomingAmount());
            dto.setOutgoingAmount(feature.getOutgoingAmount());
            dto.setIncomingCount(feature.getIncomingCount());
            dto.setOutgoingCount(feature.getOutgoingCount());
            dto.setAvgIncomingAmount(feature.getAvgIncomingAmount());
            dto.setAvgOutgoingAmount(feature.getAvgOutgoingAmount());
            dto.setUniqueSenders(feature.getUniqueSenders());
            dto.setUniqueReceivers(feature.getUniqueReceivers());
            dto.setTotalTransactions(feature.getTotalTransactions());
            dto.setAvgTransactionAmount(feature.getAvgTransactionAmount());
            dto.setCounterpartyCount(feature.getCounterpartyCount());

            dto.setAvgHoldingTimeMinutes(feature.getAvgHoldingTimeMinutes());
            dto.setMinHoldingTimeMinutes(feature.getMinHoldingTimeMinutes());
            dto.setMaxHoldingTimeMinutes(feature.getMaxHoldingTimeMinutes());
            dto.setRapidTransferCount(feature.getRapidTransferCount());
            dto.setTransactionsPerHour(feature.getTransactionsPerHour());
            dto.setBurstCount(feature.getBurstCount());
            dto.setPassThroughRatio(feature.getPassThroughRatio());
            dto.setCounterpartyDiversityRatio(feature.getCounterpartyDiversityRatio());

            dto.setDegree(feature.getDegree());
            dto.setInDegree(feature.getInDegree());
            dto.setOutDegree(feature.getOutDegree());
            dto.setBetweennessCentrality(feature.getBetweennessCentrality());
            dto.setPageRank(feature.getPageRank());
            dto.setConnectedAccountsCount(feature.getConnectedAccountsCount());
            dto.setHighRiskConnectedCount(feature.getHighRiskConnectedCount());
        }

        // Populate connected accounts and identify high-risk connections
        Map<String, GraphMetricsCalculator.GraphMetricResult> graphMetrics = graphService.getGraphMetrics();
        GraphMetricsCalculator.GraphMetricResult gm = graphMetrics.get(accountId);

        if (gm != null) {
            dto.setIncomingAccounts(new ArrayList<>(gm.getPredecessors()));
            dto.setOutgoingAccounts(new ArrayList<>(gm.getSuccessors()));

            // Find high-risk connections with transfer details

            // For each neighbor we add transfers in both directions. If 100 came in and 40 went back,
            // the amount moved between them is 140. The direction field tells us it went both ways.
            Map<String, BigDecimal> transferredToNeighbor = new HashMap<>();

            for (Transaction tx : transactions) {
                if (tx.getSenderAccount().equalsIgnoreCase(accountId)) {
                    String dst = tx.getReceiverAccount();
                    transferredToNeighbor.put(dst, transferredToNeighbor.getOrDefault(dst, BigDecimal.ZERO).add(tx.getAmount()));
                } else if (tx.getReceiverAccount().equalsIgnoreCase(accountId)) {
                    String src = tx.getSenderAccount();
                    transferredToNeighbor.put(src, transferredToNeighbor.getOrDefault(src, BigDecimal.ZERO).add(tx.getAmount()));
                }
            }

            List<AccountInvestigationDTO.ConnectedAccountInfo> highRiskList = new ArrayList<>();
            for (String neighbor : gm.getAllNeighbors()) {
                RiskResult neighborRisk = detectionService.getRiskResultForAccount(neighbor);
                if (neighborRisk != null && (neighborRisk.getRiskCategory() == RiskCategory.HIGH || neighborRisk.getRiskCategory() == RiskCategory.CRITICAL)) {
                    boolean isIncoming = gm.getPredecessors().contains(neighbor);
                    boolean isOutgoing = gm.getSuccessors().contains(neighbor);
                    String dir = (isIncoming && isOutgoing) ? "BOTH" : (isIncoming ? "INCOMING" : "OUTGOING");

                    highRiskList.add(new AccountInvestigationDTO.ConnectedAccountInfo(
                            neighbor,
                            neighborRisk.getRiskScore(),
                            neighborRisk.getRiskCategory(),
                            dir,
                            transferredToNeighbor.getOrDefault(neighbor, BigDecimal.ZERO)
                    ));
                }
            }

            // Show the neighbors with the highest scores first so a reviewer can start with those links.
            highRiskList.sort((a, b) -> Double.compare(b.getRiskScore(), a.getRiskScore()));
            dto.setHighRiskConnections(highRiskList);
        }

        return dto;
    }

    public List<Transaction> getAccountTransactions(String accountId) {
        List<Transaction> all = csvService.getActiveTransactions();
        List<Transaction> filtered = new ArrayList<>();

        for (Transaction tx : all) {
            if (accountId.equalsIgnoreCase(tx.getSenderAccount()) || accountId.equalsIgnoreCase(tx.getReceiverAccount())) {
                filtered.add(tx);
            }
        }

        // A time-ordered list makes it easier to check the sequence of deposits and payments against the explanation.
        filtered.sort(Comparator.comparing(Transaction::getTimestamp));
        return filtered;
    }
}

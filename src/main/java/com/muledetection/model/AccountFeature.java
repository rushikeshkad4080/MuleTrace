package com.muledetection.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

// These are the measurements we calculated for one account. Keeping them separate from the final
// score lets us show which facts the rules and clustering used.
@Entity
@Table(name = "account_features")
public class AccountFeature {

    @Id
    @Column(name = "account_id", nullable = false, length = 100)
    private String accountId;

    // Transaction features
    @Column(name = "incoming_amount", precision = 18, scale = 2)
    private BigDecimal incomingAmount = BigDecimal.ZERO;

    @Column(name = "outgoing_amount", precision = 18, scale = 2)
    private BigDecimal outgoingAmount = BigDecimal.ZERO;

    @Column(name = "incoming_count")
    private long incomingCount = 0;

    @Column(name = "outgoing_count")
    private long outgoingCount = 0;

    @Column(name = "avg_incoming_amount", precision = 18, scale = 2)
    private BigDecimal avgIncomingAmount = BigDecimal.ZERO;

    @Column(name = "avg_outgoing_amount", precision = 18, scale = 2)
    private BigDecimal avgOutgoingAmount = BigDecimal.ZERO;

    @Column(name = "min_incoming_amount", precision = 18, scale = 2)
    private BigDecimal minIncomingAmount = BigDecimal.ZERO;

    @Column(name = "max_incoming_amount", precision = 18, scale = 2)
    private BigDecimal maxIncomingAmount = BigDecimal.ZERO;

    @Column(name = "min_outgoing_amount", precision = 18, scale = 2)
    private BigDecimal minOutgoingAmount = BigDecimal.ZERO;

    @Column(name = "max_outgoing_amount", precision = 18, scale = 2)
    private BigDecimal maxOutgoingAmount = BigDecimal.ZERO;

    @Column(name = "unique_senders")
    private int uniqueSenders = 0;

    @Column(name = "unique_receivers")
    private int uniqueReceivers = 0;

    @Column(name = "total_transactions")
    private long totalTransactions = 0;

    @Column(name = "avg_transaction_amount", precision = 18, scale = 2)
    private BigDecimal avgTransactionAmount = BigDecimal.ZERO;

    @Column(name = "counterparty_count")
    private int counterpartyCount = 0;

    @Column(name = "incoming_outgoing_ratio")
    private double incomingOutgoingRatio = 0.0;

    // Temporal / Mule behavioral features
    @Column(name = "avg_holding_time_minutes")
    private double avgHoldingTimeMinutes = 0.0;

    @Column(name = "min_holding_time_minutes")
    private double minHoldingTimeMinutes = 0.0;

    @Column(name = "max_holding_time_minutes")
    private double maxHoldingTimeMinutes = 0.0;

    @Column(name = "rapid_transfer_count")
    private int rapidTransferCount = 0;

    @Column(name = "transactions_per_hour")
    private double transactionsPerHour = 0.0;

    @Column(name = "burst_count")
    private int burstCount = 0;

    @Column(name = "pass_through_ratio")
    private double passThroughRatio = 0.0;

    @Column(name = "counterparty_diversity_ratio")
    private double counterpartyDiversityRatio = 0.0;

    // Graph features (JGraphT)
    @Column(name = "degree")
    private int degree = 0;

    @Column(name = "in_degree")
    private int inDegree = 0;

    @Column(name = "out_degree")
    private int outDegree = 0;

    @Column(name = "betweenness_centrality")
    private double betweennessCentrality = 0.0;

    @Column(name = "pagerank")
    private double pageRank = 0.0;

    @Column(name = "connected_accounts_count")
    private int connectedAccountsCount = 0;

    @Column(name = "high_risk_connected_count")
    private int highRiskConnectedCount = 0;

    public AccountFeature() {}

    public AccountFeature(String accountId) {
        this.accountId = accountId;
    }

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public BigDecimal getIncomingAmount() { return incomingAmount; }
    public void setIncomingAmount(BigDecimal incomingAmount) { this.incomingAmount = incomingAmount; }

    public BigDecimal getOutgoingAmount() { return outgoingAmount; }
    public void setOutgoingAmount(BigDecimal outgoingAmount) { this.outgoingAmount = outgoingAmount; }

    public long getIncomingCount() { return incomingCount; }
    public void setIncomingCount(long incomingCount) { this.incomingCount = incomingCount; }

    public long getOutgoingCount() { return outgoingCount; }
    public void setOutgoingCount(long outgoingCount) { this.outgoingCount = outgoingCount; }

    public BigDecimal getAvgIncomingAmount() { return avgIncomingAmount; }
    public void setAvgIncomingAmount(BigDecimal avgIncomingAmount) { this.avgIncomingAmount = avgIncomingAmount; }

    public BigDecimal getAvgOutgoingAmount() { return avgOutgoingAmount; }
    public void setAvgOutgoingAmount(BigDecimal avgOutgoingAmount) { this.avgOutgoingAmount = avgOutgoingAmount; }

    public BigDecimal getMinIncomingAmount() { return minIncomingAmount; }
    public void setMinIncomingAmount(BigDecimal minIncomingAmount) { this.minIncomingAmount = minIncomingAmount; }

    public BigDecimal getMaxIncomingAmount() { return maxIncomingAmount; }
    public void setMaxIncomingAmount(BigDecimal maxIncomingAmount) { this.maxIncomingAmount = maxIncomingAmount; }

    public BigDecimal getMinOutgoingAmount() { return minOutgoingAmount; }
    public void setMinOutgoingAmount(BigDecimal minOutgoingAmount) { this.minOutgoingAmount = minOutgoingAmount; }

    public BigDecimal getMaxOutgoingAmount() { return maxOutgoingAmount; }
    public void setMaxOutgoingAmount(BigDecimal maxOutgoingAmount) { this.maxOutgoingAmount = maxOutgoingAmount; }

    public int getUniqueSenders() { return uniqueSenders; }
    public void setUniqueSenders(int uniqueSenders) { this.uniqueSenders = uniqueSenders; }

    public int getUniqueReceivers() { return uniqueReceivers; }
    public void setUniqueReceivers(int uniqueReceivers) { this.uniqueReceivers = uniqueReceivers; }

    public long getTotalTransactions() { return totalTransactions; }
    public void setTotalTransactions(long totalTransactions) { this.totalTransactions = totalTransactions; }

    public BigDecimal getAvgTransactionAmount() { return avgTransactionAmount; }
    public void setAvgTransactionAmount(BigDecimal avgTransactionAmount) { this.avgTransactionAmount = avgTransactionAmount; }

    public int getCounterpartyCount() { return counterpartyCount; }
    public void setCounterpartyCount(int counterpartyCount) { this.counterpartyCount = counterpartyCount; }

    public double getIncomingOutgoingRatio() { return incomingOutgoingRatio; }
    public void setIncomingOutgoingRatio(double incomingOutgoingRatio) { this.incomingOutgoingRatio = incomingOutgoingRatio; }

    public double getAvgHoldingTimeMinutes() { return avgHoldingTimeMinutes; }
    public void setAvgHoldingTimeMinutes(double avgHoldingTimeMinutes) { this.avgHoldingTimeMinutes = avgHoldingTimeMinutes; }

    public double getMinHoldingTimeMinutes() { return minHoldingTimeMinutes; }
    public void setMinHoldingTimeMinutes(double minHoldingTimeMinutes) { this.minHoldingTimeMinutes = minHoldingTimeMinutes; }

    public double getMaxHoldingTimeMinutes() { return maxHoldingTimeMinutes; }
    public void setMaxHoldingTimeMinutes(double maxHoldingTimeMinutes) { this.maxHoldingTimeMinutes = maxHoldingTimeMinutes; }

    public int getRapidTransferCount() { return rapidTransferCount; }
    public void setRapidTransferCount(int rapidTransferCount) { this.rapidTransferCount = rapidTransferCount; }

    public double getTransactionsPerHour() { return transactionsPerHour; }
    public void setTransactionsPerHour(double transactionsPerHour) { this.transactionsPerHour = transactionsPerHour; }

    public int getBurstCount() { return burstCount; }
    public void setBurstCount(int burstCount) { this.burstCount = burstCount; }

    public double getPassThroughRatio() { return passThroughRatio; }
    public void setPassThroughRatio(double passThroughRatio) { this.passThroughRatio = passThroughRatio; }

    public double getCounterpartyDiversityRatio() { return counterpartyDiversityRatio; }
    public void setCounterpartyDiversityRatio(double counterpartyDiversityRatio) { this.counterpartyDiversityRatio = counterpartyDiversityRatio; }

    public int getDegree() { return degree; }
    public void setDegree(int degree) { this.degree = degree; }

    public int getInDegree() { return inDegree; }
    public void setInDegree(int inDegree) { this.inDegree = inDegree; }

    public int getOutDegree() { return outDegree; }
    public void setOutDegree(int outDegree) { this.outDegree = outDegree; }

    public double getBetweennessCentrality() { return betweennessCentrality; }
    public void setBetweennessCentrality(double betweennessCentrality) { this.betweennessCentrality = betweennessCentrality; }

    public double getPageRank() { return pageRank; }
    public void setPageRank(double pageRank) { this.pageRank = pageRank; }

    public int getConnectedAccountsCount() { return connectedAccountsCount; }
    public void setConnectedAccountsCount(int connectedAccountsCount) { this.connectedAccountsCount = connectedAccountsCount; }

    public int getHighRiskConnectedCount() { return highRiskConnectedCount; }
    public void setHighRiskConnectedCount(int highRiskConnectedCount) { this.highRiskConnectedCount = highRiskConnectedCount; }
}

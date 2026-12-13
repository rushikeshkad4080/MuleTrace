package com.muledetection.dto;

import com.muledetection.model.RiskCategory;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// This is the information we put on a single account's investigation page. Keeping the reasons
// beside the numbers helps the reader check why the account stood out.
public class AccountInvestigationDTO implements Serializable {
    private String accountId;
    private double riskScore;
    private RiskCategory riskCategory;
    private List<String> indicators = new ArrayList<>();
    private String explanation;
    private double ruleScore;
    private double anomalyScore;
    private Integer clusterId;

    // Transaction features
    private BigDecimal incomingAmount = BigDecimal.ZERO;
    private BigDecimal outgoingAmount = BigDecimal.ZERO;
    private long incomingCount;
    private long outgoingCount;
    private BigDecimal avgIncomingAmount = BigDecimal.ZERO;
    private BigDecimal avgOutgoingAmount = BigDecimal.ZERO;
    private int uniqueSenders;
    private int uniqueReceivers;
    private long totalTransactions;
    private BigDecimal avgTransactionAmount = BigDecimal.ZERO;
    private int counterpartyCount;

    // Temporal / Mule behavioral features
    private double avgHoldingTimeMinutes;
    private double minHoldingTimeMinutes;
    private double maxHoldingTimeMinutes;
    private int rapidTransferCount;
    private double transactionsPerHour;
    private int burstCount;
    private double passThroughRatio;
    private double counterpartyDiversityRatio;

    // Graph metrics
    private int degree;
    private int inDegree;
    private int outDegree;
    private double betweennessCentrality;
    private double pageRank;
    private int connectedAccountsCount;
    private int highRiskConnectedCount;

    // Connected accounts
    private List<String> incomingAccounts = new ArrayList<>();
    private List<String> outgoingAccounts = new ArrayList<>();
    private List<ConnectedAccountInfo> highRiskConnections = new ArrayList<>();

    // A linked account only needs a small summary here. Including its entire investigation could
    // lead us straight back to the original account and repeat the same details.
    public static class ConnectedAccountInfo implements Serializable {
        private String accountId;
        private double riskScore;
        private RiskCategory riskCategory;
        private String direction; // INCOMING, OUTGOING, BOTH
        private BigDecimal totalTransferred;

        public ConnectedAccountInfo() {}

        public ConnectedAccountInfo(String accountId, double riskScore, RiskCategory riskCategory, String direction, BigDecimal totalTransferred) {
            this.accountId = accountId;
            this.riskScore = riskScore;
            this.riskCategory = riskCategory;
            this.direction = direction;
            this.totalTransferred = totalTransferred;
        }

        public String getAccountId() { return accountId; }
        public void setAccountId(String accountId) { this.accountId = accountId; }
        public double getRiskScore() { return riskScore; }
        public void setRiskScore(double riskScore) { this.riskScore = riskScore; }
        public RiskCategory getRiskCategory() { return riskCategory; }
        public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }
        public String getDirection() { return direction; }
        public void setDirection(String direction) { this.direction = direction; }
        public BigDecimal getTotalTransferred() { return totalTransferred; }
        public void setTotalTransferred(BigDecimal totalTransferred) { this.totalTransferred = totalTransferred; }
    }

    public AccountInvestigationDTO() {}

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }

    public RiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }

    public List<String> getIndicators() { return indicators; }
    public void setIndicators(List<String> indicators) { this.indicators = indicators; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public double getRuleScore() { return ruleScore; }
    public void setRuleScore(double ruleScore) { this.ruleScore = ruleScore; }

    public double getAnomalyScore() { return anomalyScore; }
    public void setAnomalyScore(double anomalyScore) { this.anomalyScore = anomalyScore; }

    public Integer getClusterId() { return clusterId; }
    public void setClusterId(Integer clusterId) { this.clusterId = clusterId; }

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

    public List<String> getIncomingAccounts() { return incomingAccounts; }
    public void setIncomingAccounts(List<String> incomingAccounts) { this.incomingAccounts = incomingAccounts; }

    public List<String> getOutgoingAccounts() { return outgoingAccounts; }
    public void setOutgoingAccounts(List<String> outgoingAccounts) { this.outgoingAccounts = outgoingAccounts; }

    public List<ConnectedAccountInfo> getHighRiskConnections() { return highRiskConnections; }
    public void setHighRiskConnections(List<ConnectedAccountInfo> highRiskConnections) { this.highRiskConnections = highRiskConnections; }
}

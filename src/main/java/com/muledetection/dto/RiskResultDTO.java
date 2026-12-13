package com.muledetection.dto;

import com.muledetection.model.RiskCategory;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// This is one row of the account directory. We include the score breakdown so the page can show
// how the account scored without sending its full transaction history.
public class RiskResultDTO implements Serializable {
    private String accountId;
    private double riskScore;
    private RiskCategory riskCategory;
    private List<String> indicators = new ArrayList<>();
    private String explanation;
    private double ruleScore;
    private double anomalyScore;
    private Integer clusterId;
    private LocalDateTime analysisTimestamp;

    private double passThroughRatio;
    private double avgHoldingTimeMinutes;
    private int rapidTransferCount;
    private int degree;
    private double betweennessCentrality;
    private double pageRank;
    private int highRiskConnectedCount;

    public RiskResultDTO() {}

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

    public LocalDateTime getAnalysisTimestamp() { return analysisTimestamp; }
    public void setAnalysisTimestamp(LocalDateTime analysisTimestamp) { this.analysisTimestamp = analysisTimestamp; }

    public double getPassThroughRatio() { return passThroughRatio; }
    public void setPassThroughRatio(double passThroughRatio) { this.passThroughRatio = passThroughRatio; }

    public double getAvgHoldingTimeMinutes() { return avgHoldingTimeMinutes; }
    public void setAvgHoldingTimeMinutes(double avgHoldingTimeMinutes) { this.avgHoldingTimeMinutes = avgHoldingTimeMinutes; }

    public int getRapidTransferCount() { return rapidTransferCount; }
    public void setRapidTransferCount(int rapidTransferCount) { this.rapidTransferCount = rapidTransferCount; }

    public int getDegree() { return degree; }
    public void setDegree(int degree) { this.degree = degree; }

    public double getBetweennessCentrality() { return betweennessCentrality; }
    public void setBetweennessCentrality(double betweennessCentrality) { this.betweennessCentrality = betweennessCentrality; }

    public double getPageRank() { return pageRank; }
    public void setPageRank(double pageRank) { this.pageRank = pageRank; }

    public int getHighRiskConnectedCount() { return highRiskConnectedCount; }
    public void setHighRiskConnectedCount(int highRiskConnectedCount) { this.highRiskConnectedCount = highRiskConnectedCount; }
}

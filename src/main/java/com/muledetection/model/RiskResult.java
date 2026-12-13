package com.muledetection.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Keep the rule points, anomaly score and explanation alongside the final score. A single number
// would make it hard to answer why an account was flagged.
@Entity
@Table(name = "risk_results")
public class RiskResult {

    @Id
    @Column(name = "account_id", nullable = false, length = 100)
    private String accountId;

    @Column(name = "risk_score", nullable = false)
    private double riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", nullable = false, length = 30)
    private RiskCategory riskCategory;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "risk_indicators", joinColumns = @JoinColumn(name = "account_id"))
    @Column(name = "indicator")
    private List<String> indicators = new ArrayList<>();

    @Column(name = "explanation", length = 2000)
    private String explanation;

    @Column(name = "rule_score")
    private double ruleScore;

    @Column(name = "anomaly_score")
    private double anomalyScore;

    @Column(name = "cluster_id")
    private Integer clusterId;

    @Column(name = "analysis_timestamp")
    private LocalDateTime analysisTimestamp;

    public RiskResult() {}

    public RiskResult(String accountId, double riskScore, RiskCategory riskCategory,
                      List<String> indicators, String explanation, double ruleScore,
                      double anomalyScore, Integer clusterId) {
        this.accountId = accountId;
        this.riskScore = riskScore;
        this.riskCategory = riskCategory;
        this.indicators = indicators;
        this.explanation = explanation;
        this.ruleScore = ruleScore;
        this.anomalyScore = anomalyScore;
        this.clusterId = clusterId;
        this.analysisTimestamp = LocalDateTime.now();
    }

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
}

package com.muledetection.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

// We keep the settings here so a rule and the code that measures it can use the same time window.
@Configuration
@ConfigurationProperties(prefix = "app.detection")
public class ApplicationConfig {

    private int rapidTransferWindowMinutes = 15;
    private int maxHoldingTimeHours = 48;
    private double highPassthroughMin = 0.85;
    private double highPassthroughMax = 1.15;
    private int burstThresholdCount = 4;
    private int highCounterpartyThreshold = 6;
    private int minTransactionsForAnalysis = 2;
    private double highRiskThreshold = 60.0;
    private double criticalRiskThreshold = 80.0;

    // This class reads the app.detection prefix. The separate app.graph keys in the properties file
    // do not bind here, so these graph fields use their defaults unless set under app.detection.
    private double pagerankDampingFactor = 0.85;
    private int pagerankMaxIterations = 100;
    private int subgraphHopLimit = 2;
    private int maxRenderedNodes = 200;

    public int getRapidTransferWindowMinutes() { return rapidTransferWindowMinutes; }
    public void setRapidTransferWindowMinutes(int rapidTransferWindowMinutes) { this.rapidTransferWindowMinutes = rapidTransferWindowMinutes; }

    public int getMaxHoldingTimeHours() { return maxHoldingTimeHours; }
    public void setMaxHoldingTimeHours(int maxHoldingTimeHours) { this.maxHoldingTimeHours = maxHoldingTimeHours; }

    public double getHighPassthroughMin() { return highPassthroughMin; }
    public void setHighPassthroughMin(double highPassthroughMin) { this.highPassthroughMin = highPassthroughMin; }

    public double getHighPassthroughMax() { return highPassthroughMax; }
    public void setHighPassthroughMax(double highPassthroughMax) { this.highPassthroughMax = highPassthroughMax; }

    public int getBurstThresholdCount() { return burstThresholdCount; }
    public void setBurstThresholdCount(int burstThresholdCount) { this.burstThresholdCount = burstThresholdCount; }

    public int getHighCounterpartyThreshold() { return highCounterpartyThreshold; }
    public void setHighCounterpartyThreshold(int highCounterpartyThreshold) { this.highCounterpartyThreshold = highCounterpartyThreshold; }

    public int getMinTransactionsForAnalysis() { return minTransactionsForAnalysis; }
    public void setMinTransactionsForAnalysis(int minTransactionsForAnalysis) { this.minTransactionsForAnalysis = minTransactionsForAnalysis; }

    public double getHighRiskThreshold() { return highRiskThreshold; }
    public void setHighRiskThreshold(double highRiskThreshold) { this.highRiskThreshold = highRiskThreshold; }

    public double getCriticalRiskThreshold() { return criticalRiskThreshold; }
    public void setCriticalRiskThreshold(double criticalRiskThreshold) { this.criticalRiskThreshold = criticalRiskThreshold; }

    public double getPagerankDampingFactor() { return pagerankDampingFactor; }
    public void setPagerankDampingFactor(double pagerankDampingFactor) { this.pagerankDampingFactor = pagerankDampingFactor; }

    public int getPagerankMaxIterations() { return pagerankMaxIterations; }
    public void setPagerankMaxIterations(int pagerankMaxIterations) { this.pagerankMaxIterations = pagerankMaxIterations; }

    public int getSubgraphHopLimit() { return subgraphHopLimit; }
    public void setSubgraphHopLimit(int subgraphHopLimit) { this.subgraphHopLimit = subgraphHopLimit; }

    public int getMaxRenderedNodes() { return maxRenderedNodes; }
    public void setMaxRenderedNodes(int maxRenderedNodes) { this.maxRenderedNodes = maxRenderedNodes; }
}

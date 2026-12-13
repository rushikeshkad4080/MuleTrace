package com.muledetection.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// Each row describes one choice of input measurements. Keeping the names and results together
// lets the reader see exactly what changed between runs.
public class ModelComparisonDTO implements Serializable {

    public static class ModelVariantSummary implements Serializable {
        private String modelCode; // MODEL_A, MODEL_B, MODEL_C, MODEL_D
        private String name;
        private String description;
        private List<String> featuresUsed = new ArrayList<>();
        private int totalAccountsAnalyzed;
        private int highOrCriticalCount;
        private int lowRiskCount;
        private int mediumRiskCount;
        private double averageAnomalyScore;
        private double maxAnomalyScore;
        private String clusteringSummary;

        public ModelVariantSummary() {}

        public ModelVariantSummary(String modelCode, String name, String description, List<String> featuresUsed) {
            this.modelCode = modelCode;
            this.name = name;
            this.description = description;
            this.featuresUsed = featuresUsed;
        }

        public String getModelCode() { return modelCode; }
        public void setModelCode(String modelCode) { this.modelCode = modelCode; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public List<String> getFeaturesUsed() { return featuresUsed; }
        public void setFeaturesUsed(List<String> featuresUsed) { this.featuresUsed = featuresUsed; }

        public int getTotalAccountsAnalyzed() { return totalAccountsAnalyzed; }
        public void setTotalAccountsAnalyzed(int totalAccountsAnalyzed) { this.totalAccountsAnalyzed = totalAccountsAnalyzed; }

        public int getHighOrCriticalCount() { return highOrCriticalCount; }
        public void setHighOrCriticalCount(int highOrCriticalCount) { this.highOrCriticalCount = highOrCriticalCount; }

        public int getLowRiskCount() { return lowRiskCount; }
        public void setLowRiskCount(int lowRiskCount) { this.lowRiskCount = lowRiskCount; }

        public int getMediumRiskCount() { return mediumRiskCount; }
        public void setMediumRiskCount(int mediumRiskCount) { this.mediumRiskCount = mediumRiskCount; }

        public double getAverageAnomalyScore() { return averageAnomalyScore; }
        public void setAverageAnomalyScore(double averageAnomalyScore) { this.averageAnomalyScore = averageAnomalyScore; }

        public double getMaxAnomalyScore() { return maxAnomalyScore; }
        public void setMaxAnomalyScore(double maxAnomalyScore) { this.maxAnomalyScore = maxAnomalyScore; }

        public String getClusteringSummary() { return clusteringSummary; }
        public void setClusteringSummary(String clusteringSummary) { this.clusteringSummary = clusteringSummary; }
    }

    private String researchObjective = "Evaluating whether combining graph structure with transaction and temporal behavioral features improves money-mule detection";
    private String methodologyReference = "Adapted from GCF-MLD paper: Graph Centrality (Degree, Betweenness, PageRank) + ML Clustering extended with Temporal Holding-Time and Pass-Through features";
    private List<ModelVariantSummary> variants = new ArrayList<>();

    public ModelComparisonDTO() {}

    public String getResearchObjective() { return researchObjective; }
    public void setResearchObjective(String researchObjective) { this.researchObjective = researchObjective; }

    public String getMethodologyReference() { return methodologyReference; }
    public void setMethodologyReference(String methodologyReference) { this.methodologyReference = methodologyReference; }

    public List<ModelVariantSummary> getVariants() { return variants; }
    public void setVariants(List<ModelVariantSummary> variants) { this.variants = variants; }
}

package com.muledetection.algorithm;

import com.muledetection.dto.ModelComparisonDTO;
import com.muledetection.model.AccountFeature;
import org.springframework.stereotype.Service;

import java.util.*;

// We run several versions on the same accounts to see what changes when we change the inputs.
@Service
public class ModelComparisonService {

    private final FeatureFusionService fusionService;
    private final ClusteringEngine clusteringEngine;

    public ModelComparisonService(FeatureFusionService fusionService, ClusteringEngine clusteringEngine) {
        this.fusionService = fusionService;
        this.clusteringEngine = clusteringEngine;
    }

    public ModelComparisonDTO compareModels(List<AccountFeature> features) {
        ModelComparisonDTO dto = new ModelComparisonDTO();

        if (features == null || features.isEmpty()) {
            return dto;
        }

        // Evaluate Model A: Transaction Only
        dto.getVariants().add(evaluateVariant(
                features,
                FeatureFusionService.FeatureSetType.MODEL_A_TRANSACTION_ONLY,
                "MODEL_A",
                "Model A: Transaction Features Only",
                "Evaluates accounts strictly using volumes, frequencies, and transaction counts."
        ));

        // Evaluate Model B: Graph Only
        dto.getVariants().add(evaluateVariant(
                features,
                FeatureFusionService.FeatureSetType.MODEL_B_GRAPH_ONLY,
                "MODEL_B",
                "Model B: Graph Network Features Only",
                "Evaluates accounts based on JGraphT network topological structure (Degree, Betweenness, PageRank)."
        ));

        // Evaluate Model C: Transaction + Graph
        dto.getVariants().add(evaluateVariant(
                features,
                FeatureFusionService.FeatureSetType.MODEL_C_TRANSACTION_AND_GRAPH,
                "MODEL_C",
                "Model C: Transaction + Graph Features (GCF-MLD Baseline)",
                "Combines transactional volumes with graph centrality as demonstrated in GCF-MLD paper."
        ));

        // Evaluate Model D: Full Fused (Transaction + Graph + Temporal/Mule)
        dto.getVariants().add(evaluateVariant(
                features,
                FeatureFusionService.FeatureSetType.MODEL_D_FULL_FUSED,
                "MODEL_D",
                "Model D: Proposed Full Integrated Framework",
                "Integrates Graph Centrality, Transaction Volumes, Holding Time, Pass-Through Ratio, and Rapid Bursts."
        ));

        return dto;
    }

    private ModelComparisonDTO.ModelVariantSummary evaluateVariant(
            List<AccountFeature> features,
            FeatureFusionService.FeatureSetType type,
            String code,
            String name,
            String description) {

        // We ask for three groups in each comparison. The main detection run asks for four and also applies rules.
        // That is why even Model D here can give different counts from the dashboard.
        FeatureFusionService.FusedDataset dataset = fusionService.extractFeatureMatrix(features, type);
        ClusteringEngine.ClusteringResult clustering = clusteringEngine.performKMeansClustering(dataset, 3);

        ModelComparisonDTO.ModelVariantSummary summary =
                new ModelComparisonDTO.ModelVariantSummary(code, name, description, dataset.getFeatureNames());

        summary.setTotalAccountsAnalyzed(features.size());
        summary.setClusteringSummary(clustering.getSummary());

        int highCrit = 0;
        int low = 0;
        int med = 0;
        double sumAnomaly = 0.0;
        double maxAnomaly = 0.0;

        // These are distance scores alone. We have no confirmed outcomes in this loop, so the counts
        // tell us how many accounts stood out, not how often the model got the answer right.
        for (double score : clustering.getAccountAnomalyScores().values()) {
            sumAnomaly += score;
            if (score > maxAnomaly) maxAnomaly = score;

            // This comparison includes exactly 60 in its top bucket. The final risk categories use their own boundaries.
            if (score >= 60.0) {
                highCrit++;
            } else if (score <= 30.0) {
                low++;
            } else {
                med++;
            }
        }

        summary.setHighOrCriticalCount(highCrit);
        summary.setLowRiskCount(low);
        summary.setMediumRiskCount(med);
        summary.setAverageAnomalyScore(features.size() > 0 ? sumAnomaly / features.size() : 0.0);
        summary.setMaxAnomalyScore(maxAnomaly);

        return summary;
    }
}

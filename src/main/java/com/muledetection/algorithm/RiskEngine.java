package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.RiskCategory;
import com.muledetection.model.RiskResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

// Here we bring the rule points and the clustering score together and explain the result for one account.
@Component
public class RiskEngine {

    private final ApplicationConfig config;

    public RiskEngine(ApplicationConfig config) {
        this.config = config;
    }

    public RiskResult computeRisk(AccountFeature feature,
                                  RuleEngine.RuleEvaluationResult ruleResult,
                                  double anomalyScore,
                                  Integer clusterId) {
        String accountId = feature.getAccountId();
        double ruleScore = ruleResult.getRuleScore();
        List<String> indicators = new ArrayList<>(ruleResult.getTriggeredIndicators());

        // Composite Risk Score: 65% Rule-Based Behavioral Evaluation + 35% ML Feature-Space Anomaly Score
        // We give more say to checks we can explain directly. For example, 80 rule points and 40 anomaly
        // points give 52 + 14 = 66. These weights are a design choice, not numbers learned from labeled cases.
        double compositeScore = (0.65 * ruleScore) + (0.35 * anomalyScore);
        compositeScore = Math.max(0.0, Math.min(100.0, compositeScore));

        // Classify Category
        // We pick the category before rounding the displayed score. Very close to a cutoff the rounded
        // number alone may not tell you which side the original score fell on.
        RiskCategory category = RiskCategory.fromScore(compositeScore);

        // Generate explainable, objective decision-support rationale
        String explanation = generateExplanation(accountId, compositeScore, category, feature, indicators);

        return new RiskResult(accountId, Math.round(compositeScore * 10.0) / 10.0,
                category, indicators, explanation, ruleScore, anomalyScore, clusterId);
    }

    private String generateExplanation(String accountId, double score, RiskCategory category,
                                       AccountFeature feature, List<String> indicators) {
        StringBuilder sb = new StringBuilder();

        sb.append(String.format("Account %s evaluated with risk score %.1f/100 (%s). ",
                accountId, score, category.name()));

        if (category == RiskCategory.CRITICAL || category == RiskCategory.HIGH) {
            sb.append("This account exhibits behavioral characteristics consistent with potential money-mule or intermediary routing activity: ");
        } else if (category == RiskCategory.MEDIUM) {
            sb.append("This account demonstrates moderate behavioral anomalies requiring supervisory review: ");
        } else {
            sb.append("Transaction patterns and network centrality remain within standard baseline parameters.");
            return sb.toString();
        }

        // The short explanation highlights patterns in the measurements. Use the triggered indicators
        // to check exactly which rules added points.
        List<String> rationalePoints = new ArrayList<>();

        if (feature.getRapidTransferCount() > 0) {
            rationalePoints.add(String.format("funds are rapidly disbursed (avg holding time: %.1f minutes, %d immediate transfers)",
                    feature.getAvgHoldingTimeMinutes(), feature.getRapidTransferCount()));
        }

        if (feature.getPassThroughRatio() >= config.getHighPassthroughMin()) {
            rationalePoints.add(String.format("high pass-through ratio of %.1f%% indicates low fund retention",
                    feature.getPassThroughRatio() * 100));
        }

        if (feature.getCounterpartyCount() >= config.getHighCounterpartyThreshold()) {
            rationalePoints.add(String.format("elevated counterparty diversity with %d distinct interaction nodes",
                    feature.getCounterpartyCount()));
        }

        if (feature.getBurstCount() > 0) {
            rationalePoints.add(String.format("burst transaction patterns (%d clusters within 1 hour)", feature.getBurstCount()));
        }

        boolean betweennessTriggered = indicators.stream().anyMatch(ind -> ind.toLowerCase().contains("betweenness"));
        if (betweennessTriggered) {
            rationalePoints.add(String.format("high betweenness centrality (%.4f) indicates position as a network bridge",
                    feature.getBetweennessCentrality()));
        }

        if (feature.getHighRiskConnectedCount() > 0) {
            rationalePoints.add(String.format("direct network linkage to %d flagged high-risk account(s)",
                    feature.getHighRiskConnectedCount()));
        }

        if (!rationalePoints.isEmpty()) {
            sb.append(String.join("; ", rationalePoints)).append(".");
        } else if (!indicators.isEmpty()) {
            sb.append(String.join("; ", indicators)).append(".");
        }

        return sb.toString();
    }
}

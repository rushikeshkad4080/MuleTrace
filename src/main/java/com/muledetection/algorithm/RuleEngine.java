package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.AccountFeature;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// We keep a reason alongside each score increase so someone reviewing the account can see what triggered it.
@Component
public class RuleEngine {

    private final ApplicationConfig config;

    public static class RuleEvaluationResult {
        private final double ruleScore;
        private final List<String> triggeredIndicators;

        public RuleEvaluationResult(double ruleScore, List<String> triggeredIndicators) {
            this.ruleScore = ruleScore;
            this.triggeredIndicators = triggeredIndicators;
        }

        public double getRuleScore() { return ruleScore; }
        public List<String> getTriggeredIndicators() { return triggeredIndicators; }
    }

    public RuleEngine(ApplicationConfig config) {
        this.config = config;
    }

    public RuleEvaluationResult evaluate(AccountFeature feature, double maxBetweennessInDataset, double maxPageRankInDataset) {
        List<String> indicators = new ArrayList<>();
        double score = 0.0;

        if (feature == null) {
            return new RuleEvaluationResult(0.0, indicators);
        }

        // A quick turnaround is more meaningful when it repeats. The cap keeps this one pattern from taking over the score.
        // Indicator 1: Rapid Receive-to-Send Behavior
        if (feature.getRapidTransferCount() > 0 || (feature.getAvgHoldingTimeMinutes() > 0 && feature.getAvgHoldingTimeMinutes() <= config.getRapidTransferWindowMinutes())) {
            int rapidCount = feature.getRapidTransferCount();
            double avgHold = feature.getAvgHoldingTimeMinutes();
            indicators.add(String.format("Rapid receive-to-send behavior: %d rapid transfers (avg holding time: %.1f mins)", rapidCount, avgHold));
            score += Math.min(30.0, 15.0 + (rapidCount * 3.0));
        }

        // Check that money actually came in before interpreting the ratio. Sending out roughly what came in
        // can suggest the account is being used mainly to move money along.
        // Indicator 2: High Pass-through Behavior (Outgoing Funds / Incoming Funds near 100%)
        double ptr = feature.getPassThroughRatio();
        if (ptr >= config.getHighPassthroughMin() && ptr <= config.getHighPassthroughMax() && feature.getIncomingAmount().compareTo(BigDecimal.ZERO) > 0) {
            indicators.add(String.format("High pass-through ratio: %.1f%% of incoming funds immediately dispersed", ptr * 100));
            score += 25.0;
        } else if (ptr > config.getHighPassthroughMax() && feature.getIncomingAmount().compareTo(BigDecimal.ZERO) > 0) {
            indicators.add(String.format("Full fund depletion pass-through ratio: %.1f%%", ptr * 100));
            score += 20.0;
        }

        // Many different people sending to one account or one account paying many people can be worth a look.
        // A busy business can do this too, which is why we also consider other clues.
        // Indicator 3: High Counterparty Diversity / Fan-In or Fan-Out Structure
        if (feature.getCounterpartyCount() >= config.getHighCounterpartyThreshold()) {
            indicators.add(String.format("High counterparty count: %d counterparties (fan-in: %d, fan-out: %d)",
                    feature.getCounterpartyCount(), feature.getUniqueSenders(), feature.getUniqueReceivers()));
            score += Math.min(20.0, 10.0 + (feature.getCounterpartyCount() - config.getHighCounterpartyThreshold()) * 2.0);
        }

        // Indicator 4: Transaction Bursts
        if (feature.getBurstCount() > 0) {
            indicators.add(String.format("High-frequency transaction bursts: %d burst periods detected", feature.getBurstCount()));
            score += Math.min(15.0, feature.getBurstCount() * 5.0);
        }

        // A raw centrality value is hard to read on its own. We compare it with the largest value in this upload.
        // A relative score of 0.6 means 60% of that maximum, not the top 60% of accounts.
        // Indicator 5: Network Intermediary / High Betweenness Centrality
        if (maxBetweennessInDataset > 0) {
            double relativeBetweenness = feature.getBetweennessCentrality() / maxBetweennessInDataset;
            if (relativeBetweenness >= 0.6 && feature.getBetweennessCentrality() > 0.001) {
                indicators.add(String.format("High network betweenness centrality: %.4f (relative rank: %.1f%%)",
                        feature.getBetweennessCentrality(), relativeBetweenness * 100));
                score += 15.0;
            }
        }

        // Indicator 6: PageRank / Disproportionate Network Influence
        if (maxPageRankInDataset > 0) {
            double relativePR = feature.getPageRank() / maxPageRankInDataset;
            if (relativePR >= 0.7) {
                indicators.add(String.format("Significant network PageRank score: %.4f", feature.getPageRank()));
                score += 10.0;
            }
        }

        // The first scoring pass gives us the neighbors to check. Only direct links contribute here.
        // Indicator 7: High-Risk Connected Accounts
        if (feature.getHighRiskConnectedCount() > 0) {
            indicators.add(String.format("Network proximity: Connected to %d flagged high-risk account(s)",
                    feature.getHighRiskConnectedCount()));
            score += Math.min(20.0, feature.getHighRiskConnectedCount() * 6.0);
        }

        // Cap rule score at 100
        score = Math.min(100.0, score);

        return new RuleEvaluationResult(score, indicators);
    }
}

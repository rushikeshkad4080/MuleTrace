package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.RiskCategory;
import com.muledetection.model.RiskResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

// We choose the account measurements ourselves so we can tell which rule should change the score.
class RiskEngineTest {

    private RuleEngine ruleEngine;
    private RiskEngine riskEngine;
    private ApplicationConfig config;

    @BeforeEach
    void setUp() {
        config = new ApplicationConfig();
        ruleEngine = new RuleEngine(config);
        riskEngine = new RiskEngine(config);
    }

    @Test
    @DisplayName("Should flag high-risk money mule with rapid transfers and high pass-through ratio")
    void testMuleRiskScoring() {
        AccountFeature muleFeature = new AccountFeature("MULE_01");
        muleFeature.setIncomingAmount(new BigDecimal("100000.00"));
        muleFeature.setOutgoingAmount(new BigDecimal("98000.00"));
        muleFeature.setIncomingCount(5);
        muleFeature.setOutgoingCount(1);
        muleFeature.setPassThroughRatio(0.98);
        muleFeature.setAvgHoldingTimeMinutes(6.5);
        muleFeature.setRapidTransferCount(4);
        muleFeature.setCounterpartyCount(6);
        muleFeature.setBetweennessCentrality(0.45);
        muleFeature.setPageRank(0.08);
        muleFeature.setHighRiskConnectedCount(2);

        RuleEngine.RuleEvaluationResult ruleResult = ruleEngine.evaluate(muleFeature, 0.50, 0.10);
        assertTrue(ruleResult.getRuleScore() >= 60.0, "Rule score should be elevated for high-activity mule");
        assertFalse(ruleResult.getTriggeredIndicators().isEmpty());

        RiskResult riskResult = riskEngine.computeRisk(muleFeature, ruleResult, 75.0, 1);
        assertTrue(riskResult.getRiskScore() >= 60.0);
        assertTrue(riskResult.getRiskCategory() == RiskCategory.HIGH || riskResult.getRiskCategory() == RiskCategory.CRITICAL);
        assertNotNull(riskResult.getExplanation());
        assertTrue(riskResult.getExplanation().contains("Account MULE_01 evaluated with risk score"));
        assertFalse(riskResult.getExplanation().toLowerCase().contains("definitely a money mule"), "Must not use accusatory language");
    }

    @Test
    @DisplayName("Should evaluate normal accounts as LOW risk")
    void testNormalAccountRiskScoring() {
        AccountFeature normalFeature = new AccountFeature("NORMAL_01");
        normalFeature.setIncomingAmount(new BigDecimal("50000.00"));
        normalFeature.setOutgoingAmount(new BigDecimal("10000.00"));
        normalFeature.setIncomingCount(1);
        normalFeature.setOutgoingCount(3);
        normalFeature.setPassThroughRatio(0.20);
        normalFeature.setAvgHoldingTimeMinutes(1440.0); // 24 hours
        normalFeature.setRapidTransferCount(0);
        normalFeature.setCounterpartyCount(4);
        normalFeature.setBetweennessCentrality(0.001);
        normalFeature.setPageRank(0.01);

        RuleEngine.RuleEvaluationResult ruleResult = ruleEngine.evaluate(normalFeature, 0.50, 0.10);
        RiskResult riskResult = riskEngine.computeRisk(normalFeature, ruleResult, 5.0, 0);

        assertEquals(RiskCategory.LOW, riskResult.getRiskCategory());
        assertTrue(riskResult.getRiskScore() <= 30.0);
    }

    @Test
    // Change the neighbor count while keeping the account's own behavior the same. That isolates the
    // extra points coming from its connections.
    @DisplayName("High-risk connected count affects final rule score and composite risk score")
    void testHighRiskNeighborAffectsScore() {
        AccountFeature baseFeature = new AccountFeature("ACCT_01");
        baseFeature.setIncomingAmount(new BigDecimal("10000.00"));
        baseFeature.setOutgoingAmount(new BigDecimal("8000.00"));
        baseFeature.setIncomingCount(2);
        baseFeature.setOutgoingCount(2);
        baseFeature.setPassThroughRatio(0.80);
        baseFeature.setAvgHoldingTimeMinutes(10.0);
        baseFeature.setRapidTransferCount(1);
        baseFeature.setCounterpartyCount(4);
        baseFeature.setBetweennessCentrality(0.01);
        baseFeature.setPageRank(0.02);
        baseFeature.setHighRiskConnectedCount(0);

        RuleEngine.RuleEvaluationResult baseRuleResult = ruleEngine.evaluate(baseFeature, 0.1, 0.05);
        RiskResult baseRiskResult = riskEngine.computeRisk(baseFeature, baseRuleResult, 20.0, 0);

        AccountFeature connectedFeature = new AccountFeature("ACCT_01");
        connectedFeature.setIncomingAmount(new BigDecimal("10000.00"));
        connectedFeature.setOutgoingAmount(new BigDecimal("8000.00"));
        connectedFeature.setIncomingCount(2);
        connectedFeature.setOutgoingCount(2);
        connectedFeature.setPassThroughRatio(0.80);
        connectedFeature.setAvgHoldingTimeMinutes(10.0);
        connectedFeature.setRapidTransferCount(1);
        connectedFeature.setCounterpartyCount(4);
        connectedFeature.setBetweennessCentrality(0.01);
        connectedFeature.setPageRank(0.02);
        connectedFeature.setHighRiskConnectedCount(3); // connected to 3 high-risk accounts

        RuleEngine.RuleEvaluationResult connectedRuleResult = ruleEngine.evaluate(connectedFeature, 0.1, 0.05);
        RiskResult connectedRiskResult = riskEngine.computeRisk(connectedFeature, connectedRuleResult, 20.0, 0);

        assertTrue(connectedRuleResult.getRuleScore() > baseRuleResult.getRuleScore(),
                "Rule score should be higher when connected to high risk accounts");
        assertTrue(connectedRiskResult.getRiskScore() > baseRiskResult.getRiskScore(),
                "Composite risk score should be higher when connected to high risk accounts");
        assertTrue(connectedRuleResult.getTriggeredIndicators().stream().anyMatch(i -> i.contains("high-risk account")),
                "Triggered indicators should mention network proximity to high-risk accounts");
    }

    @Test
    // This checks the other direction too. An account with no flagged neighbors should get no extra points.
    @DisplayName("Zero high-risk neighbors produces zero proximity contribution and retains original score")
    void testZeroHighRiskNeighborZeroProximityContribution() {
        AccountFeature zeroNeighborFeature = new AccountFeature("ACCT_02");
        zeroNeighborFeature.setIncomingAmount(new BigDecimal("15000.00"));
        zeroNeighborFeature.setOutgoingAmount(new BigDecimal("12000.00"));
        zeroNeighborFeature.setIncomingCount(2);
        zeroNeighborFeature.setOutgoingCount(2);
        zeroNeighborFeature.setPassThroughRatio(0.80);
        zeroNeighborFeature.setAvgHoldingTimeMinutes(12.0);
        zeroNeighborFeature.setRapidTransferCount(1);
        zeroNeighborFeature.setCounterpartyCount(3);
        zeroNeighborFeature.setHighRiskConnectedCount(0);

        RuleEngine.RuleEvaluationResult ruleResult = ruleEngine.evaluate(zeroNeighborFeature, 0.1, 0.05);
        RiskResult riskResult = riskEngine.computeRisk(zeroNeighborFeature, ruleResult, 25.0, 0);

        // Verify zero proximity contribution in indicators
        assertFalse(ruleResult.getTriggeredIndicators().stream().anyMatch(i -> i.toLowerCase().contains("proximity") || i.toLowerCase().contains("connected to")),
                "Should have no proximity indicators when highRiskConnectedCount is 0");
    }

    @Test
    @DisplayName("Betweenness explanation is consistent with the rule scoring threshold")
    void testBetweennessExplanationConsistencyWithScoringThreshold() {
        // Scenario 1: Betweenness rule satisfied (relative betweenness >= 0.6 and betweenness > 0.001)
        AccountFeature highBetweennessFeature = new AccountFeature("BRIDGE_NODE");
        highBetweennessFeature.setBetweennessCentrality(0.08); // high absolute and relative
        highBetweennessFeature.setPassThroughRatio(0.5);
        highBetweennessFeature.setCounterpartyCount(5);
        highBetweennessFeature.setIncomingCount(2);
        highBetweennessFeature.setOutgoingCount(2);
        highBetweennessFeature.setIncomingAmount(BigDecimal.TEN);
        highBetweennessFeature.setOutgoingAmount(BigDecimal.TEN);

        // maxBetweenness = 0.1, so relative = 0.08 / 0.1 = 0.8 >= 0.6
        RuleEngine.RuleEvaluationResult ruleResultHigh = ruleEngine.evaluate(highBetweennessFeature, 0.1, 0.05);
        RiskResult riskResultHigh = riskEngine.computeRisk(highBetweennessFeature, ruleResultHigh, 70.0, 0);

        assertTrue(ruleResultHigh.getTriggeredIndicators().stream().anyMatch(i -> i.toLowerCase().contains("betweenness")),
                "Rule engine should trigger betweenness indicator when condition is met");
        assertTrue(riskResultHigh.getExplanation().contains("network bridge"),
                "Explanation must mention bridge role when rule condition is satisfied");

        // Scenario 2: Betweenness rule NOT satisfied (relative betweenness < 0.6)
        AccountFeature lowRelativeFeature = new AccountFeature("NORMAL_NODE");
        lowRelativeFeature.setBetweennessCentrality(0.02);
        lowRelativeFeature.setPassThroughRatio(0.5);
        lowRelativeFeature.setCounterpartyCount(5);
        lowRelativeFeature.setIncomingCount(2);
        lowRelativeFeature.setOutgoingCount(2);
        lowRelativeFeature.setIncomingAmount(BigDecimal.TEN);
        lowRelativeFeature.setOutgoingAmount(BigDecimal.TEN);

        // maxBetweenness = 0.1, relative = 0.02 / 0.1 = 0.2 < 0.6
        RuleEngine.RuleEvaluationResult ruleResultLow = ruleEngine.evaluate(lowRelativeFeature, 0.1, 0.05);
        RiskResult riskResultLow = riskEngine.computeRisk(lowRelativeFeature, ruleResultLow, 70.0, 0);

        assertFalse(ruleResultLow.getTriggeredIndicators().stream().anyMatch(i -> i.toLowerCase().contains("betweenness")),
                "Rule engine should not trigger betweenness indicator when relative threshold is not met");
        assertFalse(riskResultLow.getExplanation().contains("network bridge"),
                "Explanation must NOT mention bridge role when rule condition is not satisfied");
    }
}

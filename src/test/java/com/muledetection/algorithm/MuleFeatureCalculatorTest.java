package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.Transaction;
import com.muledetection.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Known payment times let us work out the delay by hand before checking the calculator.
class MuleFeatureCalculatorTest {

    private MuleFeatureCalculator featureCalculator;
    private ApplicationConfig config;

    @BeforeEach
    void setUp() {
        config = new ApplicationConfig();
        config.setRapidTransferWindowMinutes(15);
        config.setMaxHoldingTimeHours(48);
        featureCalculator = new MuleFeatureCalculator(config);
    }

    @Test
    @DisplayName("Should accurately calculate holding time of exactly 5 minutes for A->B 10:00 and B->C 10:05")
    void testExactHoldingTimeCalculation() {
        // A -> B ₹1000 at 10:00
        Transaction inTx = new Transaction("T1", "A", "B",
                new BigDecimal("1000.00"),
                LocalDateTime.of(2026, 9, 1, 10, 0, 0),
                TransactionType.TRANSFER);

        // B -> C ₹950 at 10:05
        Transaction outTx = new Transaction("T2", "B", "C",
                new BigDecimal("950.00"),
                LocalDateTime.of(2026, 9, 1, 10, 5, 0),
                TransactionType.TRANSFER);

        AccountFeature feature = featureCalculator.calculateFeaturesForAccount(
                "B",
                Collections.singletonList(inTx),
                Collections.singletonList(outTx),
                null
        );

        // Holding time must be 5.0 minutes
        assertEquals(5.0, feature.getAvgHoldingTimeMinutes(), 0.001);
        assertEquals(5.0, feature.getMinHoldingTimeMinutes(), 0.001);
        assertEquals(5.0, feature.getMaxHoldingTimeMinutes(), 0.001);

        // Rapid transfer count must be 1 (5 <= 15 mins)
        assertEquals(1, feature.getRapidTransferCount());

        // Pass-through ratio: 950 / 1000 = 0.95
        assertEquals(0.95, feature.getPassThroughRatio(), 0.001);

        // Counterparty counts
        assertEquals(1, feature.getUniqueSenders());
        assertEquals(1, feature.getUniqueReceivers());
        assertEquals(2, feature.getCounterpartyCount());
    }

    @Test
    @DisplayName("Should handle multiple transactions and compute accurate average holding time")
    void testMultipleHoldingTimes() {
        Transaction in1 = new Transaction("T1", "X1", "MULE", new BigDecimal("5000"), LocalDateTime.of(2026, 9, 1, 9, 0), TransactionType.TRANSFER);
        Transaction out1 = new Transaction("T2", "MULE", "Y1", new BigDecimal("4900"), LocalDateTime.of(2026, 9, 1, 9, 10), TransactionType.TRANSFER); // 10 min

        Transaction in2 = new Transaction("T3", "X2", "MULE", new BigDecimal("5000"), LocalDateTime.of(2026, 9, 1, 11, 0), TransactionType.TRANSFER);
        Transaction out2 = new Transaction("T4", "MULE", "Y2", new BigDecimal("4900"), LocalDateTime.of(2026, 9, 1, 11, 20), TransactionType.TRANSFER); // 20 min

        AccountFeature feature = featureCalculator.calculateFeaturesForAccount(
                "MULE",
                List.of(in1, in2),
                List.of(out1, out2),
                null
        );

        // Avg holding time: (10 + 20) / 2 = 15.0
        assertEquals(15.0, feature.getAvgHoldingTimeMinutes(), 0.01);
        assertEquals(10.0, feature.getMinHoldingTimeMinutes(), 0.01);
        assertEquals(20.0, feature.getMaxHoldingTimeMinutes(), 0.01);
        assertEquals(1, feature.getRapidTransferCount()); // only the 10 min tx <= 15 min threshold
    }

    @Test
    // Using whole minutes would turn a short but real delay into zero. This example catches that mistake.
    @DisplayName("Should preserve decimal-minute precision for sub-minute holding times")
    void testSubMinuteHoldingTimePrecision() {
        // A -> B at 10:00:00
        Transaction inTx = new Transaction("T1", "A", "B",
                new BigDecimal("1000.00"),
                LocalDateTime.of(2026, 9, 1, 10, 0, 0),
                TransactionType.TRANSFER);

        // B -> C at 10:00:45 (45 seconds later = 0.75 minutes)
        Transaction outTx = new Transaction("T2", "B", "C",
                new BigDecimal("950.00"),
                LocalDateTime.of(2026, 9, 1, 10, 0, 45),
                TransactionType.TRANSFER);

        AccountFeature feature = featureCalculator.calculateFeaturesForAccount(
                "B",
                Collections.singletonList(inTx),
                Collections.singletonList(outTx),
                null
        );

        // 45 seconds should equal exactly 0.75 minutes
        assertEquals(0.75, feature.getAvgHoldingTimeMinutes(), 0.0001);
        assertEquals(0.75, feature.getMinHoldingTimeMinutes(), 0.0001);
        assertEquals(0.75, feature.getMaxHoldingTimeMinutes(), 0.0001);
        assertEquals(1, feature.getRapidTransferCount()); // 0.75 <= 15 minutes
    }
}

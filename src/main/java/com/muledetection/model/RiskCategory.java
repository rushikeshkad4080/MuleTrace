package com.muledetection.model;

// This is where a numeric score becomes the label shown to the investigator. Each cutoff belongs
// to the lower band, so exactly 60 is still MEDIUM and exactly 80 is still HIGH.
public enum RiskCategory {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static RiskCategory fromScore(double score) {
        if (score <= 30.0) {
            return LOW;
        } else if (score <= 60.0) {
            return MEDIUM;
        } else if (score <= 80.0) {
            return HIGH;
        } else {
            return CRITICAL;
        }
    }
}

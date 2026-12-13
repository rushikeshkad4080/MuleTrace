package com.muledetection.model;

// We map different spellings of the same type to one value. A blank field defaults to TRANSFER
// and an unfamiliar label becomes OTHER, so the payment can still be considered.
public enum TransactionType {
    TRANSFER,
    DEPOSIT,
    WITHDRAWAL,
    PAYMENT,
    WIRE,
    OTHER;

    public static TransactionType fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return TRANSFER;
        }
        try {
            return TransactionType.valueOf(text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OTHER;
        }
    }
}

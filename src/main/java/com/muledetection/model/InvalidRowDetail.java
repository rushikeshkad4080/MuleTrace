package com.muledetection.model;

import java.io.Serializable;

// Keep the row number, original values and reason together so the uploader knows what to correct.
public class InvalidRowDetail implements Serializable {
    private long rowNumber;
    private String transactionId;
    private String rawData;
    private String reason;

    public InvalidRowDetail() {}

    public InvalidRowDetail(long rowNumber, String transactionId, String rawData, String reason) {
        this.rowNumber = rowNumber;
        this.transactionId = transactionId;
        this.rawData = rawData;
        this.reason = reason;
    }

    public long getRowNumber() { return rowNumber; }
    public void setRowNumber(long rowNumber) { this.rowNumber = rowNumber; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getRawData() { return rawData; }
    public void setRawData(String rawData) { this.rawData = rawData; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}

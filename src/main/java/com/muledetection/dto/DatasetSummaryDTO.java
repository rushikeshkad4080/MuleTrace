package com.muledetection.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

// The dashboard needs one set of totals for the file. Row counts describe payments, while
// risk counts describe accounts. One account can appear in many payments.
public class DatasetSummaryDTO implements Serializable {
    private long totalTransactions;
    private long totalAccounts;
    private BigDecimal totalTransactionValue = BigDecimal.ZERO;
    private BigDecimal avgTransactionValue = BigDecimal.ZERO;
    private LocalDateTime minDate;
    private LocalDateTime maxDate;
    private long validRecords;
    private long invalidRecords;
    private long duplicateRecords;

    private long lowRiskCount;
    private long mediumRiskCount;
    private long highRiskCount;
    private long criticalRiskCount;

    public DatasetSummaryDTO() {}

    public long getTotalTransactions() { return totalTransactions; }
    public void setTotalTransactions(long totalTransactions) { this.totalTransactions = totalTransactions; }

    public long getTotalAccounts() { return totalAccounts; }
    public void setTotalAccounts(long totalAccounts) { this.totalAccounts = totalAccounts; }

    public BigDecimal getTotalTransactionValue() { return totalTransactionValue; }
    public void setTotalTransactionValue(BigDecimal totalTransactionValue) { this.totalTransactionValue = totalTransactionValue; }

    public BigDecimal getAvgTransactionValue() { return avgTransactionValue; }
    public void setAvgTransactionValue(BigDecimal avgTransactionValue) { this.avgTransactionValue = avgTransactionValue; }

    public LocalDateTime getMinDate() { return minDate; }
    public void setMinDate(LocalDateTime minDate) { this.minDate = minDate; }

    public LocalDateTime getMaxDate() { return maxDate; }
    public void setMaxDate(LocalDateTime maxDate) { this.maxDate = maxDate; }

    public long getValidRecords() { return validRecords; }
    public void setValidRecords(long validRecords) { this.validRecords = validRecords; }

    public long getInvalidRecords() { return invalidRecords; }
    public void setInvalidRecords(long invalidRecords) { this.invalidRecords = invalidRecords; }

    public long getDuplicateRecords() { return duplicateRecords; }
    public void setDuplicateRecords(long duplicateRecords) { this.duplicateRecords = duplicateRecords; }

    public long getLowRiskCount() { return lowRiskCount; }
    public void setLowRiskCount(long lowRiskCount) { this.lowRiskCount = lowRiskCount; }

    public long getMediumRiskCount() { return mediumRiskCount; }
    public void setMediumRiskCount(long mediumRiskCount) { this.mediumRiskCount = mediumRiskCount; }

    public long getHighRiskCount() { return highRiskCount; }
    public void setHighRiskCount(long highRiskCount) { this.highRiskCount = highRiskCount; }

    public long getCriticalRiskCount() { return criticalRiskCount; }
    public void setCriticalRiskCount(long criticalRiskCount) { this.criticalRiskCount = criticalRiskCount; }
}

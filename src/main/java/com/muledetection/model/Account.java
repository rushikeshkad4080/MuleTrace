package com.muledetection.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "accounts", indexes = {
    @Index(name = "idx_account_id", columnList = "account_id"),
    @Index(name = "idx_risk_category", columnList = "risk_category")
})
// One account can appear on either side of many payments. This row keeps its totals and current
// risk level together so we do not need a separate record for each role.
public class Account {

    @Id
    @Column(name = "account_id", nullable = false, length = 100)
    private String accountId;

    @Column(name = "risk_score")
    private Double riskScore = 0.0;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", length = 30)
    private RiskCategory riskCategory = RiskCategory.LOW;

    @Column(name = "total_incoming_amount", precision = 18, scale = 2)
    private BigDecimal totalIncomingAmount = BigDecimal.ZERO;

    @Column(name = "total_outgoing_amount", precision = 18, scale = 2)
    private BigDecimal totalOutgoingAmount = BigDecimal.ZERO;

    @Column(name = "incoming_count")
    private Long incomingCount = 0L;

    @Column(name = "outgoing_count")
    private Long outgoingCount = 0L;

    @Column(name = "unique_senders_count")
    private Integer uniqueSendersCount = 0;

    @Column(name = "unique_receivers_count")
    private Integer uniqueReceiversCount = 0;

    @Column(name = "total_transaction_count")
    private Long totalTransactionCount = 0L;

    public Account() {}

    public Account(String accountId) {
        this.accountId = accountId;
    }

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public Double getRiskScore() { return riskScore; }
    public void setRiskScore(Double riskScore) { this.riskScore = riskScore; }

    public RiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }

    public BigDecimal getTotalIncomingAmount() { return totalIncomingAmount; }
    public void setTotalIncomingAmount(BigDecimal totalIncomingAmount) { this.totalIncomingAmount = totalIncomingAmount; }

    public BigDecimal getTotalOutgoingAmount() { return totalOutgoingAmount; }
    public void setTotalOutgoingAmount(BigDecimal totalOutgoingAmount) { this.totalOutgoingAmount = totalOutgoingAmount; }

    public Long getIncomingCount() { return incomingCount; }
    public void setIncomingCount(Long incomingCount) { this.incomingCount = incomingCount; }

    public Long getOutgoingCount() { return outgoingCount; }
    public void setOutgoingCount(Long outgoingCount) { this.outgoingCount = outgoingCount; }

    public Integer getUniqueSendersCount() { return uniqueSendersCount; }
    public void setUniqueSendersCount(Integer uniqueSendersCount) { this.uniqueSendersCount = uniqueSendersCount; }

    public Integer getUniqueReceiversCount() { return uniqueReceiversCount; }
    public void setUniqueReceiversCount(Integer uniqueReceiversCount) { this.uniqueReceiversCount = uniqueReceiversCount; }

    public Long getTotalTransactionCount() { return totalTransactionCount; }
    public void setTotalTransactionCount(Long totalTransactionCount) { this.totalTransactionCount = totalTransactionCount; }
}

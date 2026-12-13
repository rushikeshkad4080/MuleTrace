package com.muledetection.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_tx_id", columnList = "transaction_id"),
    @Index(name = "idx_sender", columnList = "sender_account"),
    @Index(name = "idx_receiver", columnList = "receiver_account"),
    @Index(name = "idx_timestamp", columnList = "timestamp")
})
// This represents one accepted payment. The database gives it an internal key, while transactionId
// keeps the reference from the CSV so a reviewer can find the original entry.
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 100)
    private String transactionId;

    @Column(name = "sender_account", nullable = false, length = 100)
    private String senderAccount;

    @Column(name = "receiver_account", nullable = false, length = 100)
    private String receiverAccount;

    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    // Decimal arithmetic keeps amounts like 0.10 and 0.20 exact when we add them up for reports.
    private BigDecimal amount;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 50)
    private TransactionType transactionType;

    // Optional metadata fields
    @Column(name = "account_type", length = 50)
    private String accountType;

    @Column(name = "branch", length = 100)
    private String branch;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "channel", length = 50)
    private String channel;

    @Column(name = "balance_before", precision = 18, scale = 2)
    private BigDecimal balanceBefore;

    @Column(name = "balance_after", precision = 18, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "currency", length = 10)
    private String currency;

    public Transaction() {}

    public Transaction(String transactionId, String senderAccount, String receiverAccount,
                       BigDecimal amount, LocalDateTime timestamp, TransactionType transactionType) {
        this.transactionId = transactionId;
        this.senderAccount = senderAccount;
        this.receiverAccount = receiverAccount;
        this.amount = amount;
        this.timestamp = timestamp;
        this.transactionType = transactionType;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }

    public String getSenderAccount() { return senderAccount; }
    public void setSenderAccount(String senderAccount) { this.senderAccount = senderAccount; }

    public String getReceiverAccount() { return receiverAccount; }
    public void setReceiverAccount(String receiverAccount) { this.receiverAccount = receiverAccount; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public TransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(TransactionType transactionType) { this.transactionType = transactionType; }

    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }

    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public BigDecimal getBalanceBefore() { return balanceBefore; }
    public void setBalanceBefore(BigDecimal balanceBefore) { this.balanceBefore = balanceBefore; }

    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = balanceAfter; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}

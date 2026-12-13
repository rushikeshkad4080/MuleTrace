package com.muledetection.model;

import java.io.Serializable;
import java.math.BigDecimal;

// One arrow can represent several payments from A to B. We keep the count and total so the reader
// can distinguish one large payment from a series of smaller ones.
public class GraphEdge implements Serializable {
    private String id;
    private String source;
    private String target;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private int transactionCount = 0;
    private String latestTimestamp;

    public GraphEdge() {}

    public GraphEdge(String id, String source, String target, BigDecimal totalAmount, int transactionCount, String latestTimestamp) {
        this.id = id;
        this.source = source;
        this.target = target;
        this.totalAmount = totalAmount;
        this.transactionCount = transactionCount;
        this.latestTimestamp = latestTimestamp;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public int getTransactionCount() { return transactionCount; }
    public void setTransactionCount(int transactionCount) { this.transactionCount = transactionCount; }

    public String getLatestTimestamp() { return latestTimestamp; }
    public void setLatestTimestamp(String latestTimestamp) { this.latestTimestamp = latestTimestamp; }
}

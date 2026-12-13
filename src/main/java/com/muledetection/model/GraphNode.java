package com.muledetection.model;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

// Each dot represents an account. The ID connects it to the arrows and the extra details let us
// show a quick summary when someone selects it.
public class GraphNode implements Serializable {
    private String id;
    private String label;
    private double riskScore;
    private RiskCategory riskCategory;
    private int degree;
    private double betweenness;
    private double pageRank;
    private Map<String, Object> metadata = new HashMap<>();

    public GraphNode() {}

    public GraphNode(String id, double riskScore, RiskCategory riskCategory, int degree, double betweenness, double pageRank) {
        this.id = id;
        this.label = id;
        this.riskScore = riskScore;
        this.riskCategory = riskCategory;
        this.degree = degree;
        this.betweenness = betweenness;
        this.pageRank = pageRank;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }

    public RiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(RiskCategory riskCategory) { this.riskCategory = riskCategory; }

    public int getDegree() { return degree; }
    public void setDegree(int degree) { this.degree = degree; }

    public double getBetweenness() { return betweenness; }
    public void setBetweenness(double betweenness) { this.betweenness = betweenness; }

    public double getPageRank() { return pageRank; }
    public void setPageRank(double pageRank) { this.pageRank = pageRank; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
}

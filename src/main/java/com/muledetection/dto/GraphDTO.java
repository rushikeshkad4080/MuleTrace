package com.muledetection.dto;

import com.muledetection.model.GraphEdge;
import com.muledetection.model.GraphNode;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// Send the accounts and arrows together so the browser can match both ends of each arrow by ID.
public class GraphDTO implements Serializable {
    private String centerAccountId;
    private int totalNodes;
    private int totalEdges;
    private List<GraphNode> nodes = new ArrayList<>();
    private List<GraphEdge> edges = new ArrayList<>();

    public GraphDTO() {}

    public GraphDTO(List<GraphNode> nodes, List<GraphEdge> edges) {
        this.nodes = nodes;
        this.edges = edges;
        this.totalNodes = nodes != null ? nodes.size() : 0;
        this.totalEdges = edges != null ? edges.size() : 0;
    }

    public String getCenterAccountId() { return centerAccountId; }
    public void setCenterAccountId(String centerAccountId) { this.centerAccountId = centerAccountId; }

    public int getTotalNodes() { return totalNodes; }
    public void setTotalNodes(int totalNodes) { this.totalNodes = totalNodes; }

    public int getTotalEdges() { return totalEdges; }
    public void setTotalEdges(int totalEdges) { this.totalEdges = totalEdges; }

    public List<GraphNode> getNodes() { return nodes; }
    public void setNodes(List<GraphNode> nodes) {
        this.nodes = nodes;
        this.totalNodes = nodes != null ? nodes.size() : 0;
    }

    public List<GraphEdge> getEdges() { return edges; }
    public void setEdges(List<GraphEdge> edges) {
        this.edges = edges;
        this.totalEdges = edges != null ? edges.size() : 0;
    }
}

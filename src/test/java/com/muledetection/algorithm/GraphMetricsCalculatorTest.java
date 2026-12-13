package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.Transaction;
import com.muledetection.model.TransactionType;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// We use a small network where we can follow the arrows by hand. That makes a reversed link
// or an unexpected centrality result easier to spot.
class GraphMetricsCalculatorTest {

    private GraphMetricsCalculator calculator;

    @BeforeEach
    void setUp() {
        ApplicationConfig config = new ApplicationConfig();
        config.setPagerankDampingFactor(0.85);
        config.setPagerankMaxIterations(50);
        calculator = new GraphMetricsCalculator(config);
    }

    @Test
    @DisplayName("Should construct directed graph and compute correct degree, betweenness, and PageRank")
    void testGraphConstructionAndCentralities() {
        // Line topology: A -> B -> C
        // B has degree 2, betweenness > 0, PageRank calculated
        Transaction t1 = new Transaction("T1", "A", "B", new BigDecimal("1000"), LocalDateTime.now(), TransactionType.TRANSFER);
        Transaction t2 = new Transaction("T2", "B", "C", new BigDecimal("950"), LocalDateTime.now(), TransactionType.TRANSFER);

        List<Transaction> transactions = Arrays.asList(t1, t2);
        Graph<String, DefaultWeightedEdge> graph = calculator.buildGraph(transactions);

        assertEquals(3, graph.vertexSet().size());
        assertEquals(2, graph.edgeSet().size());

        Map<String, GraphMetricsCalculator.GraphMetricResult> metrics = calculator.calculateAllMetrics(graph);

        // Account B metrics
        GraphMetricsCalculator.GraphMetricResult mb = metrics.get("B");
        assertNotNull(mb);
        assertEquals(1, mb.getInDegree());
        assertEquals(1, mb.getOutDegree());
        assertEquals(2, mb.getDegree());
        assertTrue(mb.getBetweennessCentrality() > 0.0, "Node B is an intermediary, betweenness should be > 0");
        assertTrue(mb.getPageRank() > 0.0);
        assertTrue(mb.getPredecessors().contains("A"));
        assertTrue(mb.getSuccessors().contains("C"));
    }
}

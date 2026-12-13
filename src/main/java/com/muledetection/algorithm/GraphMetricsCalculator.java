package com.muledetection.algorithm;

import com.muledetection.config.ApplicationConfig;
import com.muledetection.model.Transaction;
import org.jgrapht.Graph;
import org.jgrapht.alg.scoring.BetweennessCentrality;
import org.jgrapht.alg.scoring.PageRank;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.jgrapht.graph.DirectedPseudograph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

// Here we build the network we use for the calculations. The screen will show a smaller version later.
@Component
public class GraphMetricsCalculator {

    private static final Logger logger = LoggerFactory.getLogger(GraphMetricsCalculator.class);

    private final ApplicationConfig config;

    public static class GraphMetricResult {
        private final int inDegree;
        private final int outDegree;
        private final int degree;
        private final double betweennessCentrality;
        private final double pageRank;
        private final Set<String> predecessors;
        private final Set<String> successors;

        public GraphMetricResult(int inDegree, int outDegree, int degree,
                              double betweennessCentrality, double pageRank,
                              Set<String> predecessors, Set<String> successors) {
            this.inDegree = inDegree;
            this.outDegree = outDegree;
            this.degree = degree;
            this.betweennessCentrality = betweennessCentrality;
            this.pageRank = pageRank;
            this.predecessors = predecessors;
            this.successors = successors;
        }

        public int getInDegree() { return inDegree; }
        public int getOutDegree() { return outDegree; }
        public int getDegree() { return degree; }
        public double getBetweennessCentrality() { return betweennessCentrality; }
        public double getPageRank() { return pageRank; }
        public Set<String> getPredecessors() { return predecessors; }
        public Set<String> getSuccessors() { return successors; }
        public Set<String> getAllNeighbors() {
            // Someone who both sent and received money should count only once when we check direct neighbors.
            Set<String> all = new HashSet<>(predecessors);
            all.addAll(successors);
            return all;
        }
    }

    public GraphMetricsCalculator(ApplicationConfig config) {
        this.config = config;
    }

    public Graph<String, DefaultWeightedEdge> buildGraph(List<Transaction> transactions) {
        // Direction matters. Three payments from A to B are three separate edges, and none means B paid A back.
        Graph<String, DefaultWeightedEdge> graph = org.jgrapht.graph.builder.GraphTypeBuilder
                .<String, DefaultWeightedEdge>directed()
                .weighted(true)
                .allowingMultipleEdges(true)
                .allowingSelfLoops(true)
                .edgeClass(DefaultWeightedEdge.class)
                .buildGraph();

        if (transactions == null || transactions.isEmpty()) {
            return graph;
        }

        for (Transaction tx : transactions) {
            String sender = tx.getSenderAccount();
            String receiver = tx.getReceiverAccount();

            if (sender == null || receiver == null) continue;

            graph.addVertex(sender);
            graph.addVertex(receiver);

            DefaultWeightedEdge edge = graph.addEdge(sender, receiver);
            if (edge != null && tx.getAmount() != null) {
                // We use the amount as the weight. For shortest paths this acts like a cost, so a route with a
                // smaller total amount can win even if it takes more steps. These paths do not check payment times.
                graph.setEdgeWeight(edge, tx.getAmount().doubleValue());
            }
        }

        return graph;
    }

    public Map<String, GraphMetricResult> calculateAllMetrics(Graph<String, DefaultWeightedEdge> graph) {
        Map<String, GraphMetricResult> results = new HashMap<>();

        if (graph == null || graph.vertexSet().isEmpty()) {
            return results;
        }

        int vertexCount = graph.vertexSet().size();
        logger.info("Computing graph metrics on JGraphT network with {} vertices and {} edges...",
                vertexCount, graph.edgeSet().size());

        // How often does this account sit between other accounts on their shortest paths?
        // This can draw attention to a bridge even when the account has only a few direct contacts.
        // 1. Betweenness Centrality (Normalized)
        BetweennessCentrality<String, DefaultWeightedEdge> bc =
                new BetweennessCentrality<>(graph, true);
        Map<String, Double> bcScores = bc.getScores();

        // PageRank also looks at who sends money here. A link from a well-connected account can carry
        // more weight. Damping limits how much of the score keeps passing along those links.
        // 2. PageRank (with damping factor and max iterations)
        PageRank<String, DefaultWeightedEdge> pr =
                new PageRank<>(graph, config.getPagerankDampingFactor(), config.getPagerankMaxIterations());
        Map<String, Double> prScores = pr.getScores();

        // 3. Aggregate for each vertex
        for (String v : graph.vertexSet()) {
            int inDeg = graph.inDegreeOf(v);
            int outDeg = graph.outDegreeOf(v);
            int totalDeg = inDeg + outDeg;
            double betweenness = bcScores.getOrDefault(v, 0.0);
            double pageRank = prScores.getOrDefault(v, 0.0);

            // Three payments from one sender add three to the incoming degree but only one distinct sender.
            Set<String> incoming = new HashSet<>();
            for (DefaultWeightedEdge inEdge : graph.incomingEdgesOf(v)) {
                incoming.add(graph.getEdgeSource(inEdge));
            }

            Set<String> outgoing = new HashSet<>();
            for (DefaultWeightedEdge outEdge : graph.outgoingEdgesOf(v)) {
                outgoing.add(graph.getEdgeTarget(outEdge));
            }

            results.put(v, new GraphMetricResult(inDeg, outDeg, totalDeg, betweenness, pageRank, incoming, outgoing));
        }

        logger.info("Graph metrics computation completed for {} accounts.", results.size());
        return results;
    }
}

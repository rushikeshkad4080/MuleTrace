package com.muledetection.service;

import com.muledetection.algorithm.GraphMetricsCalculator;
import com.muledetection.config.ApplicationConfig;
import com.muledetection.dto.GraphDTO;
import com.muledetection.model.*;
import com.muledetection.repository.AccountRepository;
import com.muledetection.repository.RiskResultRepository;
import org.jgrapht.Graph;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

// This prepares the network people see. We keep the full graph for calculations even when the view is filtered.
@Service
public class GraphService {

    private static final Logger logger = LoggerFactory.getLogger(GraphService.class);

    private final GraphMetricsCalculator metricsCalculator;
    private final CSVService csvService;
    private final AccountRepository accountRepository;
    private final RiskResultRepository riskResultRepository;
    private final ApplicationConfig config;

    private Graph<String, DefaultWeightedEdge> cachedGraph;
    private Map<String, GraphMetricsCalculator.GraphMetricResult> cachedMetrics;

    public GraphService(GraphMetricsCalculator metricsCalculator, CSVService csvService,
                        AccountRepository accountRepository, RiskResultRepository riskResultRepository,
                        ApplicationConfig config) {
        this.metricsCalculator = metricsCalculator;
        this.csvService = csvService;
        this.accountRepository = accountRepository;
        this.riskResultRepository = riskResultRepository;
        this.config = config;
    }

    // After switching datasets the old edges and the numbers calculated from them must go together.
    synchronized void invalidate() {
        cachedGraph = null;
        cachedMetrics = null;
    }

    public synchronized void buildAndCacheGraph(List<Transaction> transactions) {
        this.cachedGraph = metricsCalculator.buildGraph(transactions);
        this.cachedMetrics = metricsCalculator.calculateAllMetrics(this.cachedGraph);
    }

    public synchronized Map<String, GraphMetricsCalculator.GraphMetricResult> getGraphMetrics() {
        if (cachedMetrics == null) {
            List<Transaction> txs = csvService.getActiveTransactions();
            buildAndCacheGraph(txs);
        }
        return cachedMetrics != null ? cachedMetrics : Collections.emptyMap();
    }

    public GraphDTO getGlobalGraph(Integer maxNodes) {
        List<Transaction> transactions = csvService.getActiveTransactions();

        if (transactions.isEmpty()) {
            return new GraphDTO(Collections.emptyList(), Collections.emptyList());
        }

        Map<String, RiskResult> riskMap = loadRiskMap();
        Map<String, GraphMetricsCalculator.GraphMetricResult> metrics = getGraphMetrics();

        // The small overview and the larger network ask for different limits. We rank by score before
        // cutting the list down so the most urgent accounts stay visible.
        int limit = maxNodes != null && maxNodes > 0 ? maxNodes : config.getMaxRenderedNodes();
        Set<String> selectedNodes = new LinkedHashSet<>();
        metrics.keySet().stream()
                .filter(id -> visible(riskMap.get(id)))
                .sorted(Comparator.<String>comparingDouble(id -> riskMap.get(id).getRiskScore())
                        .reversed().thenComparing(Comparator.naturalOrder()))
                .limit(limit)
                .forEachOrdered(selectedNodes::add);

        return buildGraphDTO(transactions, selectedNodes, riskMap, metrics, null);
    }

    // We hide low-risk and unscored accounts only in this view. Their transactions still count in the analysis.
    private boolean visible(RiskResult result) {
        return result != null && result.getRiskCategory() != null && result.getRiskCategory() != RiskCategory.LOW;
    }

    public GraphDTO getAccountEgoNetwork(String accountId, Integer hops) {
        int maxHops = (hops != null && hops > 0) ? hops : config.getSubgraphHopLimit();
        List<Transaction> transactions = csvService.getActiveTransactions();

        if (transactions.isEmpty()) {
            return new GraphDTO(Collections.emptyList(), Collections.emptyList());
        }

        Map<String, RiskResult> riskMap = loadRiskMap();
        Map<String, GraphMetricsCalculator.GraphMetricResult> metrics = getGraphMetrics();

        if (!visible(riskMap.get(accountId))) {
            return new GraphDTO(Collections.emptyList(), Collections.emptyList());
        }

        // Only traverse accounts included in the investigation view.
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        queue.add(accountId);
        visited.add(accountId);

        int currentHop = 0;
        while (!queue.isEmpty() && currentHop < maxHops) {
            // Remember the current queue length. Neighbors added during this loop belong to the next hop.
            // This way a two-hop search cannot accidentally follow a whole chain.
            int levelSize = queue.size();
            for (int i = 0; i < levelSize; i++) {
                String current = queue.poll();
                GraphMetricsCalculator.GraphMetricResult m = metrics.get(current);
                if (m != null) {
                    for (String neighbor : m.getAllNeighbors()) {
                        if (visible(riskMap.get(neighbor)) && visited.add(neighbor)) {
                            queue.add(neighbor);
                        }
                    }
                }
            }
            currentHop++;
        }

        return buildGraphDTO(transactions, visited, riskMap, metrics, accountId);
    }

    private GraphDTO buildGraphDTO(List<Transaction> transactions, Set<String> targetNodes,
                                   Map<String, RiskResult> riskMap,
                                   Map<String, GraphMetricsCalculator.GraphMetricResult> metrics,
                                   String centerAccountId) {
        List<GraphNode> nodes = new ArrayList<>();
        Map<String, AggregatedEdgeData> edgeAggregation = new HashMap<>();

        for (String accId : targetNodes) {
            RiskResult rr = riskMap.get(accId);
            double riskScore = rr != null ? rr.getRiskScore() : 0.0;
            RiskCategory cat = rr != null ? rr.getRiskCategory() : RiskCategory.LOW;

            GraphMetricsCalculator.GraphMetricResult gm = metrics.get(accId);
            int degree = gm != null ? gm.getDegree() : 0;
            double betweenness = gm != null ? gm.getBetweennessCentrality() : 0.0;
            double pageRank = gm != null ? gm.getPageRank() : 0.0;

            GraphNode node = new GraphNode(accId, riskScore, cat, degree, betweenness, pageRank);
            if (accId.equalsIgnoreCase(centerAccountId)) {
                node.getMetadata().put("isCenter", true);
            }
            nodes.add(node);
        }

        // Filter and aggregate edges where both source and target are in targetNodes
        for (Transaction tx : transactions) {
            String src = tx.getSenderAccount();
            String dst = tx.getReceiverAccount();

            if (targetNodes.contains(src) && targetNodes.contains(dst)) {
                // Draw one arrow for repeated transfers in the same direction. A payment in the reverse direction
                // needs a separate arrow, otherwise we would lose the direction of the money.
                String edgeKey = src + "->" + dst;
                AggregatedEdgeData data = edgeAggregation.computeIfAbsent(edgeKey, k -> new AggregatedEdgeData(src, dst));
                data.count++;
                if (tx.getAmount() != null) {
                    data.total = data.total.add(tx.getAmount());
                }
                if (tx.getTimestamp() != null) {
                    String tsStr = tx.getTimestamp().toString();
                    if (data.latestTimestamp == null || tsStr.compareTo(data.latestTimestamp) > 0) {
                        data.latestTimestamp = tsStr;
                    }
                }
            }
        }

        List<GraphEdge> edges = new ArrayList<>();
        for (AggregatedEdgeData d : edgeAggregation.values()) {
            String edgeId = d.source + "_" + d.target;
            edges.add(new GraphEdge(edgeId, d.source, d.target, d.total, d.count, d.latestTimestamp));
        }

        GraphDTO dto = new GraphDTO(nodes, edges);
        dto.setCenterAccountId(centerAccountId);
        return dto;
    }

    private Map<String, RiskResult> loadRiskMap() {
        Map<String, RiskResult> map = new HashMap<>();
        List<RiskResult> list = riskResultRepository.findAll();
        for (RiskResult r : list) {
            map.put(r.getAccountId(), r);
        }
        return map;
    }

    private static class AggregatedEdgeData {
        String source;
        String target;
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        String latestTimestamp;

        AggregatedEdgeData(String source, String target) {
            this.source = source;
            this.target = target;
        }
    }
}

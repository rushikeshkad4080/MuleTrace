package com.muledetection.service;

import com.muledetection.algorithm.*;
import com.muledetection.config.ApplicationConfig;
import com.muledetection.dto.DatasetSummaryDTO;
import com.muledetection.dto.ModelComparisonDTO;
import com.muledetection.model.*;
import com.muledetection.repository.AccountFeatureRepository;
import com.muledetection.repository.AccountRepository;
import com.muledetection.repository.RiskResultRepository;
import com.muledetection.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

// Start here to follow one analysis from accepted payments to the scores on the dashboard.
@Service
public class DetectionService {

    private static final Logger logger = LoggerFactory.getLogger(DetectionService.class);

    private final CSVService csvService;
    private final GraphService graphService;
    private final MuleFeatureCalculator featureCalculator;
    private final FeatureFusionService fusionService;
    private final ClusteringEngine clusteringEngine;
    private final RuleEngine ruleEngine;
    private final RiskEngine riskEngine;
    private final ModelComparisonService modelComparisonService;
    private final AccountRepository accountRepository;
    private final AccountFeatureRepository accountFeatureRepository;
    private final RiskResultRepository riskResultRepository;
    private final TransactionRepository transactionRepository;
    private final ApplicationConfig config;

    // In-memory cache for ultra-responsive API queries
    private final Map<String, AccountFeature> cachedFeatures = new ConcurrentHashMap<>();
    private final Map<String, RiskResult> cachedResults = new ConcurrentHashMap<>();
    private DatasetSummaryDTO cachedSummary;
    private ModelComparisonDTO cachedComparison;

    public DetectionService(CSVService csvService, GraphService graphService,
                            MuleFeatureCalculator featureCalculator, FeatureFusionService fusionService,
                            ClusteringEngine clusteringEngine, RuleEngine ruleEngine,
                            RiskEngine riskEngine, ModelComparisonService modelComparisonService,
                            AccountRepository accountRepository, AccountFeatureRepository accountFeatureRepository,
                            RiskResultRepository riskResultRepository, TransactionRepository transactionRepository,
                            ApplicationConfig config) {
        this.csvService = csvService;
        this.graphService = graphService;
        this.featureCalculator = featureCalculator;
        this.fusionService = fusionService;
        this.clusteringEngine = clusteringEngine;
        this.ruleEngine = ruleEngine;
        this.riskEngine = riskEngine;
        this.modelComparisonService = modelComparisonService;
        this.accountRepository = accountRepository;
        this.accountFeatureRepository = accountFeatureRepository;
        this.riskResultRepository = riskResultRepository;
        this.transactionRepository = transactionRepository;
        this.config = config;
    }

    @Transactional
    public DatasetSummaryDTO runFullDetectionPipeline() {
        List<Transaction> transactions = csvService.getActiveTransactions();
        if (transactions.isEmpty()) {
            logger.warn("Detection pipeline invoked with 0 active transactions.");
            return new DatasetSummaryDTO();
        }

        logger.info("Executing full Money Mule Detection Pipeline on {} transactions...", transactions.size());

        // We need the whole network first. Hiding low-risk accounts on the screen later should not change
        // which accounts were connected when we calculated their scores.
        // Step 1: Construct JGraphT graph & compute network centralities
        graphService.buildAndCacheGraph(transactions);
        Map<String, GraphMetricsCalculator.GraphMetricResult> graphMetrics = graphService.getGraphMetrics();

        // File each payment under the sender and the receiver so we can find both sides quickly.
        // Add its amount to the dataset total only once, otherwise we would double the money.
        // Step 2: Index incoming and outgoing transactions per account
        Map<String, List<Transaction>> incomingMap = new HashMap<>();
        Map<String, List<Transaction>> outgoingMap = new HashMap<>();
        Set<String> allAccounts = new HashSet<>();

        BigDecimal totalVolume = BigDecimal.ZERO;
        LocalDateTime minDate = null;
        LocalDateTime maxDate = null;

        for (Transaction tx : transactions) {
            String src = tx.getSenderAccount();
            String dst = tx.getReceiverAccount();
            allAccounts.add(src);
            allAccounts.add(dst);

            outgoingMap.computeIfAbsent(src, k -> new ArrayList<>()).add(tx);
            incomingMap.computeIfAbsent(dst, k -> new ArrayList<>()).add(tx);

            if (tx.getAmount() != null) {
                totalVolume = totalVolume.add(tx.getAmount());
            }

            if (tx.getTimestamp() != null) {
                if (minDate == null || tx.getTimestamp().isBefore(minDate)) minDate = tx.getTimestamp();
                if (maxDate == null || tx.getTimestamp().isAfter(maxDate)) maxDate = tx.getTimestamp();
            }
        }

        // We need measurements from every account before we know the largest PageRank and betweenness.
        // Those two values are the reference points the rules will use for everyone.
        // Step 3: Feature Engineering for each account
        List<AccountFeature> calculatedFeatures = new ArrayList<>();
        double maxBetweenness = 0.0;
        double maxPageRank = 0.0;

        for (String accId : allAccounts) {
            List<Transaction> inTxs = incomingMap.getOrDefault(accId, Collections.emptyList());
            List<Transaction> outTxs = outgoingMap.getOrDefault(accId, Collections.emptyList());
            GraphMetricsCalculator.GraphMetricResult gm = graphMetrics.get(accId);

            AccountFeature f = featureCalculator.calculateFeaturesForAccount(accId, inTxs, outTxs, gm);
            calculatedFeatures.add(f);

            if (f.getBetweennessCentrality() > maxBetweenness) maxBetweenness = f.getBetweennessCentrality();
            if (f.getPageRank() > maxPageRank) maxPageRank = f.getPageRank();
        }

        // Use all the feature types for the actual dashboard. We ask for four groups here, but a small
        // upload may need fewer. The comparison page runs its own experiment later.
        // Step 4: Machine Learning Clustering (K-Means & Anomaly Scoring)
        FeatureFusionService.FusedDataset fusedDataset =
                fusionService.extractFeatureMatrix(calculatedFeatures, FeatureFusionService.FeatureSetType.MODEL_D_FULL_FUSED);
        ClusteringEngine.ClusteringResult clusteringResult =
                clusteringEngine.performKMeansClustering(fusedDataset, 4);

        // We cannot decide whether a neighbor looks risky until we have scored it. First score everyone
        // without the neighbor bonus so it makes no difference which account we visit first.
        // Stage 1: Initial Rule Engine + Risk Engine composite scoring
        List<RiskResult> initialRiskResults = new ArrayList<>();
        for (AccountFeature f : calculatedFeatures) {
            String accId = f.getAccountId();
            RuleEngine.RuleEvaluationResult ruleRes = ruleEngine.evaluate(f, maxBetweenness, maxPageRank);
            double anomalyScore = clusteringResult.getAccountAnomalyScores().getOrDefault(accId, 10.0);
            Integer clusterId = clusteringResult.getAccountClusterMap().get(accId);

            RiskResult rr = riskEngine.computeRisk(f, ruleRes, anomalyScore, clusterId);
            initialRiskResults.add(rr);
        }

        // Freeze this list before the second pass. If A raises B's score, that change alone cannot then
        // raise C's score in the same run. This keeps the effect to one direct link.
        // Stage 2: Identify high-risk accounts using configured risk threshold and categories
        double highRiskThreshold = config.getHighRiskThreshold();
        Set<String> highRiskAccountIds = initialRiskResults.stream()
                .filter(r -> r.getRiskScore() >= highRiskThreshold || r.getRiskCategory() == RiskCategory.HIGH || r.getRiskCategory() == RiskCategory.CRITICAL)
                .map(RiskResult::getAccountId)
                .collect(Collectors.toSet());

        // Calculate each account's highRiskConnectedCount
        for (AccountFeature f : calculatedFeatures) {
            GraphMetricsCalculator.GraphMetricResult gm = graphMetrics.get(f.getAccountId());
            if (gm != null) {
                int highRiskNeighbors = 0;
                for (String neighbor : gm.getAllNeighbors()) {
                    if (highRiskAccountIds.contains(neighbor) && !neighbor.equalsIgnoreCase(f.getAccountId())) {
                        highRiskNeighbors++;
                    }
                }
                f.setHighRiskConnectedCount(highRiskNeighbors);
            }
        }

        // Only the neighbor count changed. We can reuse the cluster and distance from the first pass.
        // Recalculate rule scores and final composite risk scores using populated highRiskConnectedCount
        List<RiskResult> finalRiskResults = new ArrayList<>();
        List<Account> accountsToSave = new ArrayList<>();

        for (AccountFeature f : calculatedFeatures) {
            String accId = f.getAccountId();
            RuleEngine.RuleEvaluationResult finalRuleRes = ruleEngine.evaluate(f, maxBetweenness, maxPageRank);
            double anomalyScore = clusteringResult.getAccountAnomalyScores().getOrDefault(accId, 10.0);
            Integer clusterId = clusteringResult.getAccountClusterMap().get(accId);

            RiskResult finalRr = riskEngine.computeRisk(f, finalRuleRes, anomalyScore, clusterId);
            finalRiskResults.add(finalRr);

            Account acc = new Account(accId);
            acc.setRiskScore(finalRr.getRiskScore());
            acc.setRiskCategory(finalRr.getRiskCategory());
            acc.setTotalIncomingAmount(f.getIncomingAmount());
            acc.setTotalOutgoingAmount(f.getOutgoingAmount());
            acc.setIncomingCount(f.getIncomingCount());
            acc.setOutgoingCount(f.getOutgoingCount());
            acc.setUniqueSendersCount(f.getUniqueSenders());
            acc.setUniqueReceiversCount(f.getUniqueReceivers());
            acc.setTotalTransactionCount(f.getTotalTransactions());
            accountsToSave.add(acc);
        }

        // Clear old IDs first. Otherwise an account missing from the new upload could still appear in a search.
        // Step 7: Update Caches with final results
        cachedFeatures.clear();
        for (AccountFeature f : calculatedFeatures) {
            cachedFeatures.put(f.getAccountId(), f);
        }

        cachedResults.clear();
        for (RiskResult r : finalRiskResults) {
            cachedResults.put(r.getAccountId(), r);
        }

        // These tables describe the active dataset. ArchiveService keeps earlier reports separately,
        // so replacing these rows does not erase what the investigator saw on a previous upload.
        // Step 8: Persist final results to DB
        accountRepository.deleteAllInBatch();
        accountRepository.saveAll(accountsToSave);
        accountFeatureRepository.deleteAllInBatch();
        accountFeatureRepository.saveAll(calculatedFeatures);
        riskResultRepository.deleteAllInBatch();
        riskResultRepository.saveAll(finalRiskResults);

        // Step 9: Build Dataset Summary
        DatasetSummaryDTO summary = new DatasetSummaryDTO();
        summary.setTotalTransactions(transactions.size());
        summary.setTotalAccounts(allAccounts.size());
        summary.setTotalTransactionValue(totalVolume);
        if (transactions.size() > 0) {
            summary.setAvgTransactionValue(totalVolume.divide(BigDecimal.valueOf(transactions.size()), 2, RoundingMode.HALF_UP));
        }
        summary.setMinDate(minDate);
        summary.setMaxDate(maxDate);

        ValidationResult valRes = csvService.getLatestValidationResult();
        if (valRes != null) {
            summary.setValidRecords(valRes.getValidRecords());
            summary.setInvalidRecords(valRes.getInvalidRecords());
            summary.setDuplicateRecords(valRes.getDuplicateRecords());
        } else {
            summary.setValidRecords(transactions.size());
        }

        long low = 0, med = 0, high = 0, crit = 0;
        for (RiskResult r : finalRiskResults) {
            switch (r.getRiskCategory()) {
                case LOW -> low++;
                case MEDIUM -> med++;
                case HIGH -> high++;
                case CRITICAL -> crit++;
            }
        }
        summary.setLowRiskCount(low);
        summary.setMediumRiskCount(med);
        summary.setHighRiskCount(high);
        summary.setCriticalRiskCount(crit);

        this.cachedSummary = summary;

        // Step 10: Run Model Comparison
        this.cachedComparison = modelComparisonService.compareModels(calculatedFeatures);

        logger.info("Pipeline completed: {} low, {} medium, {} high, {} critical accounts.",
                low, med, high, crit);
        return summary;
    }

    // On restart or after a failed upload we can read the saved scores back. Running K-Means again
    // could change the group assignments even though the investigator did not ask for a new analysis.
    void restore(DatasetSummaryDTO summary, ModelComparisonDTO models) {
        graphService.invalidate();
        cachedSummary = summary;
        cachedComparison = models;
        cachedFeatures.clear();
        cachedResults.clear();
        if (summary != null) {
            accountFeatureRepository.findAll().forEach(f -> cachedFeatures.put(f.getAccountId(), f));
            riskResultRepository.findAll().forEach(r -> cachedResults.put(r.getAccountId(), r));
        }
    }

    public DatasetSummaryDTO getDatasetSummary() {
        if (cachedSummary == null) {
            if (!csvService.getActiveTransactions().isEmpty()) {
                return runFullDetectionPipeline();
            }
            return new DatasetSummaryDTO();
        }
        return cachedSummary;
    }

    // The filter is a minimum. Asking for HIGH includes CRITICAL, and leaving it blank includes everyone.
    // The archive uses that last option so even low-risk accounts get reports.
    public List<RiskResult> getSuspiciousAccounts(RiskCategory minCategory) {
        if (cachedResults.isEmpty() && !csvService.getActiveTransactions().isEmpty()) {
            runFullDetectionPipeline();
        }

        return cachedResults.values().stream()
                .filter(r -> {
                    if (minCategory == null) return true;
                    if (minCategory == RiskCategory.CRITICAL) return r.getRiskCategory() == RiskCategory.CRITICAL;
                    if (minCategory == RiskCategory.HIGH) return r.getRiskCategory() == RiskCategory.HIGH || r.getRiskCategory() == RiskCategory.CRITICAL;
                    if (minCategory == RiskCategory.MEDIUM) return r.getRiskCategory() != RiskCategory.LOW;
                    return true;
                })
                .sorted((a, b) -> Double.compare(b.getRiskScore(), a.getRiskScore()))
                .collect(Collectors.toList());
    }

    public RiskResult getRiskResultForAccount(String accountId) {
        if (cachedResults.isEmpty() && !csvService.getActiveTransactions().isEmpty()) {
            runFullDetectionPipeline();
        }
        return cachedResults.get(accountId);
    }

    public AccountFeature getFeatureForAccount(String accountId) {
        if (cachedFeatures.isEmpty() && !csvService.getActiveTransactions().isEmpty()) {
            runFullDetectionPipeline();
        }
        return cachedFeatures.get(accountId);
    }

    public ModelComparisonDTO getModelComparison() {
        if (cachedComparison == null && !csvService.getActiveTransactions().isEmpty()) {
            runFullDetectionPipeline();
        }
        return cachedComparison != null ? cachedComparison : new ModelComparisonDTO();
    }
}

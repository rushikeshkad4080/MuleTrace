package com.muledetection.algorithm;

import com.muledetection.model.AccountFeature;
import org.springframework.stereotype.Service;

import java.util.*;

// We turn each account into a row of numbers so the clustering code can compare accounts.
@Service
public class FeatureFusionService {

    // Each choice answers a different question. For example, B asks what we can see from connections alone.
    // D adds timing and transfer patterns to the mix of money and network features used in C.
    public enum FeatureSetType {
        MODEL_A_TRANSACTION_ONLY,
        MODEL_B_GRAPH_ONLY,
        MODEL_C_TRANSACTION_AND_GRAPH,
        MODEL_D_FULL_FUSED
    }

    public static class FusedDataset {
        // Row i belongs to accountIds[i] in both tables. Keeping the IDs alongside the numbers lets us
        // put the scores back on the right accounts without treating an ID as a measurement.
        private final List<String> accountIds;
        private final double[][] rawMatrix;
        private final double[][] normalizedMatrix;
        private final List<String> featureNames;

        public FusedDataset(List<String> accountIds, double[][] rawMatrix, double[][] normalizedMatrix, List<String> featureNames) {
            this.accountIds = accountIds;
            this.rawMatrix = rawMatrix;
            this.normalizedMatrix = normalizedMatrix;
            this.featureNames = featureNames;
        }

        public List<String> getAccountIds() { return accountIds; }
        public double[][] getRawMatrix() { return rawMatrix; }
        public double[][] getNormalizedMatrix() { return normalizedMatrix; }
        public List<String> getFeatureNames() { return featureNames; }
        public int size() { return accountIds.size(); }
    }

    public FusedDataset extractFeatureMatrix(List<AccountFeature> features, FeatureSetType type) {
        if (features == null || features.isEmpty()) {
            return new FusedDataset(Collections.emptyList(), new double[0][0], new double[0][0], Collections.emptyList());
        }

        // These names also appear on the comparison page. Keep them in the same order as the numbers in getVector.
        List<String> featureNames = getFeatureNames(type);
        int numFeatures = featureNames.size();
        int numAccounts = features.size();

        List<String> accountIds = new ArrayList<>(numAccounts);
        double[][] raw = new double[numAccounts][numFeatures];

        for (int i = 0; i < numAccounts; i++) {
            AccountFeature f = features.get(i);
            accountIds.add(f.getAccountId());
            raw[i] = getVector(f, type);
        }

        // An amount might be 50,000 while a ratio might be 0.9. Without scaling, just the units we chose
        // could make the amount dominate the distance between two accounts.
        double[][] normalized = minMaxNormalize(raw);

        return new FusedDataset(accountIds, raw, normalized, featureNames);
    }

    private List<String> getFeatureNames(FeatureSetType type) {
        switch (type) {
            case MODEL_A_TRANSACTION_ONLY:
                return Arrays.asList("incomingAmount", "outgoingAmount", "incomingCount", "outgoingCount",
                        "uniqueSenders", "uniqueReceivers", "counterpartyCount", "incomingOutgoingRatio");
            case MODEL_B_GRAPH_ONLY:
                return Arrays.asList("degree", "inDegree", "outDegree", "betweennessCentrality", "pageRank", "connectedAccountsCount");
            case MODEL_C_TRANSACTION_AND_GRAPH:
                return Arrays.asList("incomingAmount", "outgoingAmount", "incomingCount", "outgoingCount",
                        "uniqueSenders", "uniqueReceivers", "counterpartyCount",
                        "degree", "betweennessCentrality", "pageRank");
            case MODEL_D_FULL_FUSED:
            default:
                return Arrays.asList(
                        "incomingAmount", "outgoingAmount", "incomingCount", "outgoingCount",
                        "uniqueSenders", "uniqueReceivers", "counterpartyCount",
                        "avgHoldingTimeMinutes", "rapidTransferCount", "passThroughRatio", "burstCount",
                        "degree", "betweennessCentrality", "pageRank"
                );
        }
    }

    // We keep money as decimals for the actual totals. Here we need doubles because the clustering library
    // works with a list of measurements for each point.
    private double[] getVector(AccountFeature f, FeatureSetType type) {
        switch (type) {
            case MODEL_A_TRANSACTION_ONLY:
                return new double[] {
                        f.getIncomingAmount().doubleValue(),
                        f.getOutgoingAmount().doubleValue(),
                        f.getIncomingCount(),
                        f.getOutgoingCount(),
                        f.getUniqueSenders(),
                        f.getUniqueReceivers(),
                        f.getCounterpartyCount(),
                        f.getIncomingOutgoingRatio()
                };
            case MODEL_B_GRAPH_ONLY:
                return new double[] {
                        f.getDegree(),
                        f.getInDegree(),
                        f.getOutDegree(),
                        f.getBetweennessCentrality(),
                        f.getPageRank(),
                        f.getConnectedAccountsCount()
                };
            case MODEL_C_TRANSACTION_AND_GRAPH:
                return new double[] {
                        f.getIncomingAmount().doubleValue(),
                        f.getOutgoingAmount().doubleValue(),
                        f.getIncomingCount(),
                        f.getOutgoingCount(),
                        f.getUniqueSenders(),
                        f.getUniqueReceivers(),
                        f.getCounterpartyCount(),
                        f.getDegree(),
                        f.getBetweennessCentrality(),
                        f.getPageRank()
                };
            case MODEL_D_FULL_FUSED:
            default:
                return new double[] {
                        f.getIncomingAmount().doubleValue(),
                        f.getOutgoingAmount().doubleValue(),
                        f.getIncomingCount(),
                        f.getOutgoingCount(),
                        f.getUniqueSenders(),
                        f.getUniqueReceivers(),
                        f.getCounterpartyCount(),
                        f.getAvgHoldingTimeMinutes(),
                        f.getRapidTransferCount(),
                        f.getPassThroughRatio(),
                        f.getBurstCount(),
                        f.getDegree(),
                        f.getBetweennessCentrality(),
                        f.getPageRank()
                };
        }
    }

    public double[][] minMaxNormalize(double[][] matrix) {
        if (matrix.length == 0 || matrix[0].length == 0) {
            return matrix;
        }

        int rows = matrix.length;
        int cols = matrix[0].length;
        double[][] norm = new double[rows][cols];

        // Work down one column at a time. Compare amounts with other amounts and counts with other counts.
        // The smallest value becomes 0 and the largest becomes 1 for this upload.
        for (int c = 0; c < cols; c++) {
            double min = Double.MAX_VALUE;
            double max = -Double.MAX_VALUE;

            for (int r = 0; r < rows; r++) {
                double val = matrix[r][c];
                if (val < min) min = val;
                if (val > max) max = val;
            }

            double range = max - min;
            for (int r = 0; r < rows; r++) {
                // If everyone has practically the same value, this column tells us nothing about who is different.
                // Giving everyone zero also avoids dividing by zero or amplifying tiny rounding differences.
                if (range > 1e-9) {
                    norm[r][c] = (matrix[r][c] - min) / range;
                } else {
                    norm[r][c] = 0.0;
                }
            }
        }

        return norm;
    }
}

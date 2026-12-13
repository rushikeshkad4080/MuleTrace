package com.muledetection.algorithm;

import org.apache.commons.math3.ml.clustering.CentroidCluster;
import org.apache.commons.math3.ml.clustering.Clusterable;
import org.apache.commons.math3.ml.clustering.KMeansPlusPlusClusterer;
import org.apache.commons.math3.ml.distance.EuclideanDistance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

// We group accounts that behave alike and ask how far each account sits from the middle of its own group.
@Component
public class ClusteringEngine {

    private static final Logger logger = LoggerFactory.getLogger(ClusteringEngine.class);

    // The library needs coordinates. We also carry the account ID so we can tell whose point came back.
    public static class AccountClusterPoint implements Clusterable {
        private final String accountId;
        private final double[] point;

        public AccountClusterPoint(String accountId, double[] point) {
            this.accountId = accountId;
            this.point = point;
        }

        public String getAccountId() { return accountId; }

        @Override
        public double[] getPoint() { return point; }
    }

    public static class ClusteringResult {
        private final String algorithmName;
        private final int k;
        // Group numbers are just labels. Being in group 3 says nothing about being riskier than group 1.
        private final Map<String, Integer> accountClusterMap = new HashMap<>();
        private final Map<String, Double> accountAnomalyScores = new HashMap<>();
        private final Map<Integer, Integer> clusterSizes = new HashMap<>();
        private final String summary;

        public ClusteringResult(String algorithmName, int k, String summary) {
            this.algorithmName = algorithmName;
            this.k = k;
            this.summary = summary;
        }

        public String getAlgorithmName() { return algorithmName; }
        public int getK() { return k; }
        public Map<String, Integer> getAccountClusterMap() { return accountClusterMap; }
        public Map<String, Double> getAccountAnomalyScores() { return accountAnomalyScores; }
        public Map<Integer, Integer> getClusterSizes() { return clusterSizes; }
        public String getSummary() { return summary; }
    }

    public ClusteringResult performKMeansClustering(FeatureFusionService.FusedDataset dataset, int requestedK) {
        if (dataset == null || dataset.size() == 0) {
            return new ClusteringResult("K-Means", 0, "No data available for clustering.");
        }

        int numAccounts = dataset.size();
        // With one group per account, every point could sit right on its own center and look ordinary.
        // We limit the number of groups for small uploads. Individual groups can still end up with one member.
        int k = Math.min(requestedK, Math.max(1, numAccounts / 2));
        if (numAccounts <= 2) {
            k = 1;
        }

        List<AccountClusterPoint> points = new ArrayList<>(numAccounts);
        double[][] normMatrix = dataset.getNormalizedMatrix();
        List<String> accountIds = dataset.getAccountIds();

        for (int i = 0; i < numAccounts; i++) {
            points.add(new AccountClusterPoint(accountIds.get(i), normMatrix[i]));
        }

        try {
            // K-Means++ picks starting centers with a preference for points that are far apart.
            // The starting choices involve chance, so two runs can differ. We allow up to 100 rounds.
            KMeansPlusPlusClusterer<AccountClusterPoint> clusterer =
                    new KMeansPlusPlusClusterer<>(k, 100, new EuclideanDistance());

            List<CentroidCluster<AccountClusterPoint>> clusters = clusterer.cluster(points);
            ClusteringResult result = new ClusteringResult("K-Means++", clusters.size(),
                    String.format("Partitioned %d accounts into %d clusters based on fused feature space.", numAccounts, clusters.size()));

            EuclideanDistance distance = new EuclideanDistance();
            double maxDistance = 0.0;
            Map<String, Double> rawDistances = new HashMap<>();

            for (int clusterId = 0; clusterId < clusters.size(); clusterId++) {
                CentroidCluster<AccountClusterPoint> cluster = clusters.get(clusterId);
                double[] center = cluster.getCenter().getPoint();
                result.getClusterSizes().put(clusterId, cluster.getPoints().size());

                for (AccountClusterPoint p : cluster.getPoints()) {
                    result.getAccountClusterMap().put(p.getAccountId(), clusterId);
                    // Picture two groups, one making small payments and one moving larger amounts.
                    // We compare each account with its own group so the larger amounts alone need not make it unusual.
                    double dist = distance.compute(p.getPoint(), center);
                    rawDistances.put(p.getAccountId(), dist);
                    if (dist > maxDistance) {
                        maxDistance = dist;
                    }
                }
            }

            // We use the largest distance across all groups as the yardstick. A score of 100 means the farthest
            // point in this run. It says nothing about the percentage chance of fraud. If everyone is at the
            // center of their group, there is no distance to scale and everyone gets zero.
            // Normalize anomaly scores to 0-100 based on distance from cluster centroid
            for (Map.Entry<String, Double> entry : rawDistances.entrySet()) {
                double normalizedDist = (maxDistance > 1e-6) ? (entry.getValue() / maxDistance) * 100.0 : 0.0;
                result.getAccountAnomalyScores().put(entry.getKey(), normalizedDist);
            }

            return result;
        } catch (Exception e) {
            logger.warn("K-Means clustering fell back to heuristic distance due to: {}", e.getMessage());
            return fallbackAnomalyScoring(dataset, "K-Means (Fallback)");
        }
    }

    /**
     * Agglomerative Hierarchical Clustering implementation for academic baseline.
     */
    // This is another way to group the same rows. The live scoring and comparison paths currently call K-Means.
    // Trying every pair again after each merge makes this approach expensive for large uploads.
    public ClusteringResult performHierarchicalClustering(FeatureFusionService.FusedDataset dataset, int targetClusters) {
        if (dataset == null || dataset.size() == 0) {
            return new ClusteringResult("Hierarchical Clustering", 0, "No data available.");
        }

        int numAccounts = dataset.size();
        int k = Math.min(targetClusters, numAccounts);
        if (numAccounts <= 2) {
            k = 1;
        }

        List<String> accountIds = dataset.getAccountIds();
        double[][] normMatrix = dataset.getNormalizedMatrix();
        EuclideanDistance distanceMetric = new EuclideanDistance();

        // Initial state: each point is its own cluster
        List<List<Integer>> activeClusters = new ArrayList<>();
        for (int i = 0; i < numAccounts; i++) {
            List<Integer> single = new ArrayList<>();
            single.add(i);
            activeClusters.add(single);
        }

        // Merge closest clusters until k clusters remain
        while (activeClusters.size() > k) {
            int bestI = 0, bestJ = 1;
            double minAvgDist = Double.MAX_VALUE;

            for (int i = 0; i < activeClusters.size(); i++) {
                // We already checked the reverse pairs, and comparing a group with itself would always favor a zero distance.
                for (int j = i + 1; j < activeClusters.size(); j++) {
                    double dist = computeAverageLinkageDistance(activeClusters.get(i), activeClusters.get(j), normMatrix, distanceMetric);
                    if (dist < minAvgDist) {
                        minAvgDist = dist;
                        bestI = i;
                        bestJ = j;
                    }
                }
            }

            // Merge cluster bestJ into bestI and remove bestJ
            activeClusters.get(bestI).addAll(activeClusters.get(bestJ));
            activeClusters.remove(bestJ);
        }

        ClusteringResult result = new ClusteringResult("Hierarchical (Average Linkage)", activeClusters.size(),
                String.format("Agglomerated %d accounts into %d hierarchical clusters.", numAccounts, activeClusters.size()));

        for (int clusterId = 0; clusterId < activeClusters.size(); clusterId++) {
            List<Integer> members = activeClusters.get(clusterId);
            result.getClusterSizes().put(clusterId, members.size());

            // Compute cluster centroid
            // Average each measurement separately. The resulting center can describe a typical member
            // even if no real account has exactly those values.
            double[] centroid = new double[normMatrix[0].length];
            for (int memberIdx : members) {
                for (int d = 0; d < centroid.length; d++) {
                    centroid[d] += normMatrix[memberIdx][d];
                }
            }
            for (int d = 0; d < centroid.length; d++) {
                centroid[d] /= members.size();
            }

            for (int memberIdx : members) {
                String accId = accountIds.get(memberIdx);
                result.getAccountClusterMap().put(accId, clusterId);
                double d = distanceMetric.compute(normMatrix[memberIdx], centroid);
                // This alternative uses a fixed multiplier. Unlike the K-Means calculation above, it can go over 100.
                result.getAccountAnomalyScores().put(accId, d * 50.0); // Calibrate scale
            }
        }

        return result;
    }

    // Compare every member of one group with every member of the other. Taking the average keeps a single
    // close pair from deciding the whole merge and lets us compare groups of different sizes.
    private double computeAverageLinkageDistance(List<Integer> c1, List<Integer> c2, double[][] data, EuclideanDistance distance) {
        double total = 0.0;
        for (int idx1 : c1) {
            for (int idx2 : c2) {
                total += distance.compute(data[idx1], data[idx2]);
            }
        }
        return total / (c1.size() * c2.size());
    }

    // If clustering fails, we still want the rules to run. The 10 here is a fixed backup value for everyone.
    // It tells us nothing about how unusual any particular account was.
    private ClusteringResult fallbackAnomalyScoring(FeatureFusionService.FusedDataset dataset, String name) {
        ClusteringResult result = new ClusteringResult(name, 1, "Single cluster fallback.");
        for (String acc : dataset.getAccountIds()) {
            result.getAccountClusterMap().put(acc, 0);
            result.getAccountAnomalyScores().put(acc, 10.0);
        }
        result.getClusterSizes().put(0, dataset.size());
        return result;
    }
}

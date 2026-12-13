# System Architecture & Technical Specification

## 1. Architectural Overview

The Money Mule Detection & Transaction Network Analysis System is designed as a modular, monolithic Spring Boot service with high internal cohesion and loose coupling between its data ingestion, graph modeling, detection algorithms, and presentation layers.

```
                    +------------------------------------+
                    |        Input CSV Transaction       |
                    +-----------------+------------------+
                                      |
                                      v
                    +------------------------------------+
                    |  Module 1: Ingestion & Validation  |
                    |  - DataValidationService           |
                    |  - CSVService                      |
                    +-----------------+------------------+
                                      |
                                      v
                    +-----------------+------------------+
                    |  Module 3: JGraphT Graph Engine    |
                    |  - DirectedPseudograph<V, E>       |
                    |  - BetweennessCentrality           |
                    |  - PageRank (Damping: 0.85)        |
                    +-----------------+------------------+
                                      |
                                      v
                    +-----------------+------------------+
                    |  Module 2: Feature & Risk Engine   |
                    |  - MuleFeatureCalculator           |
                    |  - FeatureFusionService            |
                    |  - RuleEngine                      |
                    |  - ClusteringEngine (K-Means++)    |
                    |  - RiskEngine (0 - 100 Score)      |
                    +-----------------+------------------+
                                      |
                                      v
                    +-----------------+------------------+
                    |  Module 4: REST API & Cytoscape    |
                    |  - Controllers & DTOs              |
                    |  - Cytoscape.js Network Graph      |
                    |  - Investigation Dossier (HTML/PDF)|
                    +------------------------------------+
```

---

## 2. Mathematical Formulations & Algorithms

### 2.1 Holding Time Association Method
Associates an incoming transaction $T_{in} = (A_{src}, A_{node}, V_{in}, t_{in})$ with subsequent outgoing transaction $T_{out} = (A_{node}, A_{dst}, V_{out}, t_{out})$:
$$\Delta t = t_{out} - t_{in}, \quad \text{where } t_{out} > t_{in} \text{ and } \Delta t \le \tau_{max}$$
Holding time metrics:
$$\overline{\Delta t} = \frac{1}{N} \sum_{i=1}^N \Delta t_i, \quad \Delta t_{min} = \min_i \Delta t_i, \quad \Delta t_{max} = \max_i \Delta t_i$$
Rapid transfer condition:
$$\text{RapidTransferCount} = \sum_{i=1}^N \mathbf{1}_{[\Delta t_i \le 15\text{ mins}]}$$

### 2.2 Pass-Through Ratio
Quantifies the fraction of incoming funds disbursed:
$$\text{PassThroughRatio} = \frac{\sum V_{out}}{\sum V_{in}}$$
Mule behavior is highlighted when $\text{PassThroughRatio} \in [0.85, 1.15]$, indicating low capital retention.

### 2.3 Graph Centrality (JGraphT)
- **Betweenness Centrality**:
  $$C_B(v) = \sum_{s \neq v \neq t} \frac{\sigma_{st}(v)}{\sigma_{st}}$$
  Measures the frequency with which node $v$ lies on the shortest transaction path between other counterparties.
- **PageRank Centrality**:
  $$PR(v) = \frac{1-d}{N} + d \sum_{u \in M(v)} \frac{PR(u)}{L(u)}$$
  Where $d = 0.85$ is the damping factor and $M(v)$ represents incoming nodes.

### 2.4 Composite Risk Scoring
The final risk score combines rule-based heuristic indicators with feature-space anomaly distances:
$$\text{RiskScore} = 0.65 \cdot \text{RuleScore} + 0.35 \cdot \text{AnomalyScore}$$
Bounded strictly in $[0, 100]$ and categorized:
- $[0, 30]$: **LOW**
- $[31, 60]$: **MEDIUM**
- $[61, 80]$: **HIGH**
- $[81, 100]$: **CRITICAL**

---

## 3. Database Schema

The system supports both in-memory H2 and PostgreSQL persistence:

1. `transactions`:
   - `id` (BIGINT, Primary Key)
   - `transaction_id` (VARCHAR(100), Index)
   - `sender_account` (VARCHAR(100), Index)
   - `receiver_account` (VARCHAR(100), Index)
   - `amount` (NUMERIC(18,2))
   - `timestamp` (TIMESTAMP, Index)
   - `transaction_type` (VARCHAR(50))
   - *Optional*: `account_type`, `branch`, `location`, `channel`, `balance_before`, `balance_after`, `currency`.

2. `accounts`:
   - `account_id` (VARCHAR(100), Primary Key)
   - `risk_score` (DOUBLE PRECISION)
   - `risk_category` (VARCHAR(30))
   - `total_incoming_amount`, `total_outgoing_amount`, `incoming_count`, `outgoing_count`, `unique_senders_count`, `unique_receivers_count`.

3. `account_features`:
   - `account_id` (VARCHAR(100), Primary Key)
   - All engineered transaction, temporal, mule, and graph features.

4. `risk_results`:
   - `account_id` (VARCHAR(100), Primary Key)
   - `risk_score`, `risk_category`, `rule_score`, `anomaly_score`, `cluster_id`, `explanation`, `analysis_timestamp`.

5. `risk_indicators`:
   - `account_id` (VARCHAR(100), Foreign Key)
   - `indicator` (VARCHAR(500))

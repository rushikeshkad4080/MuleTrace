# Money Mule Detection & Transaction Network Analysis System

A comprehensive, production-grade decision-support and academic research platform developed as a final-year engineering project. The system detects accounts exhibiting behaviors consistent with potential money-muling and illicit financial routing through integrated graph network topology, temporal holding-time analysis, flow dynamics, rule heuristics, and machine learning anomaly detection.

---

## 1. Absolute Technology Mandate: 100% Java Backend

The core computational engine is written entirely in **Java**:
- **Backend Framework**: Spring Boot 3.3.4 (Java 17 LTS)
- **Graph Engine & Network Centrality**: JGraphT 1.5.2 (Directed Graph, Degree, Betweenness Centrality, PageRank)
- **Machine Learning & Mathematical Vectorization**: Apache Commons Math 3 (K-Means++ and Agglomerative Hierarchical Clustering, Euclidean Distance Anomaly Scoring)
- **CSV Parsing & Validation**: Apache Commons CSV & Custom Strict Validation Engine
- **Persistence Layer**: Spring Data JPA / Hibernate with embedded H2 for zero-configuration standalone evaluation and PostgreSQL driver for production persistence.
- **Frontend Visualization**: Modern Investigator Dashboard with **Cytoscape.js** for interactive transaction network graph exploration.

*No Python or Node.js server is used in the core system.*

---

## 2. Research Methodology & Theoretical Foundation

The system adapts and extends concepts from:
> **"GCF-MLD: Integrated Approach for Money Laundering Detection Using Machine Learning and Graph Network Analysis"**

While the original paper focused on general money laundering detection using Degree Centrality, Betweenness Centrality, PageRank, and unsupervised clustering, this system **extends the methodology specifically for money-mule detection** by engineering novel temporal, flow-rate, and fund-retention metrics:

1. **Holding Time Matching**: Chronologically associates incoming funds with subsequent outgoing transactions to calculate exact fund retention intervals (average, minimum, and maximum holding times).
2. **Pass-Through Ratio Analysis**: Computes the ratio of outgoing funds to incoming funds ($\frac{\text{Outgoing}}{\text{Incoming}}$), identifying accounts acting as liquidity conduits (near 100% draining).
3. **Rapid Transfer Bursts**: Detects rapid receive-and-disperse behavior within configurable timeframes ($\le 15$ minutes).
4. **Graph Centrality Fusion**: Computes Betweenness Centrality (identifying intermediary network bridges) and PageRank (measuring disproportionate structural influence).
5. **Feature Fusion Vector**: Integrates transactional, temporal, mule-behavioral, and graph-structural attributes into normalized multi-dimensional vectors.
6. **Empirical Model Comparison**: Built-in comparison module evaluating Model A (Transaction-only), Model B (Graph-only), Model C (Transaction + Graph), and Model D (Full Integrated Framework).

---

## 3. Four-Module Architecture

The system is strictly partitioned into four major modules:

```
                          [ CSV File ]
                               │
                               ▼
     ┌────────────────────────────────────────────────────────┐
     │ MODULE 1: Data Ingestion & Preprocessing               │
     │ - Multipart CSV upload & schema validation             │
     │ - Malformed row, negative amount & duplicate detection │
     │ - Domain entity mapping (Transaction, Account)         │
     └─────────────────────────┬──────────────────────────────┘
                               │
                               ▼
     ┌────────────────────────────────────────────────────────┐
     │ MODULE 3: Graph Analysis & Network Modeling (JGraphT)  │
     │ - Directed transaction graph construction              │
     │ - In-Degree, Out-Degree, Betweenness, PageRank         │
     │ - Subgraph / Ego-Network extraction                    │
     └─────────────────────────┬──────────────────────────────┘
                               │
                               ▼
     ┌────────────────────────────────────────────────────────┐
     │ MODULE 2: Money Mule Detection & Risk Analysis         │
     │ - Feature engineering (Volumes, Ratios, Holding Times) │
     │ - Feature Fusion into unified normalized vectors       │
     │ - Configurable Rule Engine heuristics                  │
     │ - Java ML Clustering Engine (K-Means & Hierarchical)   │
     │ - Calibrated 0–100 Risk Scoring & Explainability       │
     └─────────────────────────┬──────────────────────────────┘
                               │
                               ▼
     ┌────────────────────────────────────────────────────────┐
     │ MODULE 4: Investigator Dashboard & Reporting           │
     │ - Executive Dashboard (KPIs, Risk Distribution)        │
     │ - Suspicious Accounts Directory (Filter, Sort, Search) │
     │ - Account Investigation View with Rationale Dossier    │
     │ - Interactive Cytoscape.js Network Canvas              │
     │ - Empirical Research Model Comparison View             │
     │ - Printable / Save-as-PDF Investigation Reports        │
     └────────────────────────────────────────────────────────┘
```

---

## 4. Input CSV Format

The system expects standard transaction CSV files. Required columns:
```csv
transaction_id,sender_account,receiver_account,amount,timestamp,transaction_type
```

### Example:
```csv
T001,A1001,A2001,50000.00,2026-09-01 10:15:23,TRANSFER
T002,A3001,A1001,75000.00,2026-09-01 10:17:02,TRANSFER
T003,A1001,A4001,72000.00,2026-09-01 10:19:11,TRANSFER
```

*Optional fields supported*: `account_type`, `branch`, `location`, `channel`, `balance_before`, `balance_after`, `currency`.

---

## 5. Decision-Support & Ethical Boundary

The system operates strictly as an **investigative decision-support and research prototype**:
- It does **not** make legal determinations or accuse individuals of criminal activity.
- It uses objective decision-support terminology: *Potential Money Mule*, *Potential Money-Mule Behavior*, *High-Risk Account*, *Requires Investigation*.
- It does not freeze bank accounts or execute banking operations.

---

## 6. Setup & Execution Instructions

### Prerequisites:
- Java JDK 17 or higher
- Apache Maven 3.8+

### Step 1: Clone or Navigate to Directory
```bash
cd MoneyMulingDetection
```

### Step 2: Build and Run Automated Tests
```bash
mvn clean test
```

### Step 3: Launch Spring Boot Application
```bash
mvn spring-boot:run
```

### Step 4: Open Investigator Dashboard
Open your web browser and navigate to:
```
http://localhost:8080
```

The default file-backed H2 database starts empty. Launch from the project directory each time so the application uses the same database at `data/muletrace.mv.db`. Each accepted CSV replaces the active transactions and saves a separate report set. Restarting restores the latest dataset. An invalid upload does not replace it.

Enter an optional dataset name before selecting or dropping a CSV. History lists each successful upload separately. Search by name, original filename, date (YYYY-MM-DD) or exact ID such as #12. Use Rename to update the display name and View reports to inspect that upload without changing the active dataset. Search by account ID and open a saved report to print or save as PDF. Download analysis JSON includes the summary, validation details and model comparison. Earlier uploads retain reports and transaction audit entries, not the original CSV file. Running detection manually updates the active results without creating another upload.

The local database contains sensitive transaction details and rejected rows. It is not encrypted by default. Restrict file access, stop the application before copying the database for backup, and plan disk space for retained reports. The test suite uses an isolated in-memory database.

---

## 7. REST API Reference

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/dataset/upload` | Upload and validate new CSV dataset |
| `GET` | `/api/dataset/validation-report` | Retrieve invalid rows and schema validation audit |
| `GET` | `/api/dataset/summary` | Retrieve dataset statistics and risk distribution |
| `POST` | `/api/analysis/run` | Execute end-to-end detection and clustering pipeline |
| `GET` | `/api/analysis/model-comparison` | Retrieve empirical metrics across Models A, B, C, D |
| `GET` | `/api/accounts/suspicious` | List suspicious accounts filtered by risk category |
| `GET` | `/api/accounts/{accountId}` | Detailed account investigation profile |
| `GET` | `/api/accounts/{accountId}/transactions` | Account transaction history log |
| `GET` | `/api/accounts/{accountId}/features` | Full extracted numeric feature set |
| `GET` | `/api/graph` | Global transaction graph for Cytoscape.js |
| `GET` | `/api/graph/account/{accountId}` | 1-hop or 2-hop ego-network subgraph |
| `GET` | `/api/reports/{accountId}` | JSON dossier report data |
| `GET` | `/api/reports/{accountId}/html` | Printable / PDF-ready HTML investigation dossier |

---

## 8. Database Configuration

By default, the application runs with an **embedded H2 database** for zero-friction setup.
To run with **PostgreSQL**:
1. Ensure PostgreSQL is running on `localhost:5432` with a database named `mule_detection_db`.
2. Set PGPASSWORD privately. PGUSER defaults to postgres. Then launch with the postgres profile:
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

## MuleTrace access

Sign-in requires an approved mailbox and a configured sender. There is no
shared investigator password or console login. With no configuration, the
public page loads but access to the workspace stays closed. Restart after
changing the approved list or credentials.

### Option A - Gmail SMTP

Use a dedicated Google account with 2-Step Verification and create an app
password at https://myaccount.google.com/apppasswords if eligible.
Use the app password without spaces. Never use your Google account password.
In VS Code, stop any previous MuleTrace server. In Run and Debug choose
**MuleTrace - Gmail sign-in**, then press F5. Enter your approved sign-in
addresses, sender Gmail address and the sender's app password when prompted.
The launch file contains placeholders only. This configuration applies to
that launch, not to a separate Maven terminal or a deployed service.

If /auth/code returns HTTP 503, the approval list or mail configuration
is incomplete. Check the startup warnings for the missing setting names.
A 202 means the request was accepted for processing, not proof of delivery. See [Railway deployment](RAILWAY.md) for the hosted setup.

Alternative for PowerShell (replace the addresses with yours):

    $env:MULETRACE_APPROVED_EMAILS = 'first@example.com,second@example.com'
    $env:GMAIL_ADDRESS = 'sender@gmail.com'
    $env:GMAIL_APP_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Gmail app password' -AsSecureString)).Password
    mvn spring-boot:run

The sender also needs to be listed if they want to sign in. The default
SMTP connection uses smtp.gmail.com on port 587 with required STARTTLS.
PowerShell variables last for that terminal session. Keep secrets out of Git.

### Option B - Resend over HTTPS

For Render Free and Railway Free, Trial or Hobby use HTTPS delivery.
Set these variables on the application service and redeploy:

- MULETRACE_APPROVED_EMAILS = first@example.com,second@example.com
- MULETRACE_MAIL_FROM = login@your-verified-domain.example
- RESEND_API_KEY = your sending API key stored as a secret
- SERVER_SERVLET_SESSION_COOKIE_SECURE = true (HTTPS deployments only)

Use a sender on your verified domain. Gmail recipients can still receive
these messages. RESEND_API_KEY takes precedence over SMTP. The server reads
PORT if the host supplies it. See https://resend.com/docs/dashboard/domains/introduction.

### Sign in

Open /workspace.html and request a code. A matching address receives an
eight-digit code for this browser. Check spam and enter the latest code
within five minutes. Five incorrect submissions invalidate it. Each address
can receive at most one request per minute and six per rolling hour.
A resend replaces the previous code. Unapproved addresses receive "Unauthorized email address". Throttled requests receive a separate message. A request accepted
by the app does not guarantee inbox delivery. For delivery failures check
the server log and the mail provider dashboard. Do not enable mail debug logs.

Use one app instance. Pending codes, limits and sessions are held in memory
and reset on restart. Inactive sessions expire after 30 minutes. Every
approved investigator can view and replace the same dataset and read all
history. Use only trusted addresses. For sensitive production data, add
access controls and stronger authentication and review database protection.

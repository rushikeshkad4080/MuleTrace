// Money Mule Detection & Transaction Network Analysis System
// Analytical Workstation Client Controller - Final-Year Engineering Project

document.addEventListener('DOMContentLoaded', () => {
    const byId = id => document.getElementById(id);
    const status = byId('topbar-status');
    const logout = document.querySelector('form[action="/logout"]');
    // Get the token once for this page. We use the browser's own fetch here because our helper below
    // needs this same token when it sends a change to the server.
    const csrf = window.fetch('/csrf').then(r => r.json()).then(data => {
        logout.elements._csrf.value = data.token;
        logout.querySelector('button').disabled = false;
        return data;
    });
    // All POST requests from this page pass through here so uploads, renames and reruns get the same
    // session checks. If the session has expired, send the user back to sign in.
    async function fetch(url, options = {}) {
        if (options.method === 'POST') {
            const token = await csrf;
            options.headers = {[token.headerName]: token.token};
        }
        const res = await window.fetch(url, options);
        if (res.status === 401 || res.status === 403) location.replace('/login.html');
        return res;
    }
    // A CSV value might contain quotes or angle brackets. When we build a table with HTML strings,
    // we want those characters to show up in the cell without becoming part of the markup.
    function escapeText(value) {
        const span = document.createElement('span');
        span.textContent = value;
        return span.innerHTML.replaceAll('"', '&quot;');
    }
    byId('menu').onclick = () => document.body.classList.toggle('toggled');
    document.querySelectorAll('.nav-link').forEach(a => a.href = '#' + a.dataset.view);
    byId('mini').onclick = () => switchView('network');
    byId('graph-risk').onchange = filterNodes;
    // The server has already chosen which accounts can appear. This dropdown only hides or shows
    // nodes in the current picture. It never changes the risk scores.
    function filterNodes() {
        if (!cyInstance) return;
        const risk = byId('graph-risk').value;
        const nodes = cyInstance.nodes();
        for (const option of byId('graph-risk').options) {
            const count = option.value ? nodes.filter(n => n.data('riskCategory') === option.value).length : nodes.length;
            option.textContent = (option.value || 'Medium and above') + ' (' + count + ')';
        }
        cyInstance.batch(() => nodes.forEach(n => n.style('display', !risk || n.data('riskCategory') === risk ? 'element' : 'none')));
        // Fit the camera to what is still visible. An empty filter needs a message, not a zoom calculation.
        const visible = nodes.filter(':visible');
        byId('graph-count').textContent = visible.length ? 'Showing ' + visible.length + ' of ' + nodes.length + ' accounts' : 'No accounts in this risk category. Select Medium and above to reset.';
        if (!nodes.length) byId('graph-count').textContent = 'No matching accounts. The network shows medium, high and critical risk only.';
        if (visible.length) cyInstance.fit(visible, 32);
    }
    let miniGraph;
    // We only need a few example rows and a count for each active date here. The server does the
    // counting so the browser does not have to load the full payment history.
    async function loadInsights() {
        const {daily, preview} = await (await fetch('/api/dataset/overview')).json();
        byId('preview-panel').hidden = !preview.length;
        byId('preview').replaceChildren();
        for (const tx of preview) {
            const row = byId('preview').insertRow();
            for (const key of ['transactionId','senderAccount','receiverAccount','amount','timestamp'])
                row.insertCell().textContent = tx[key];
        }
        const dates = Object.keys(daily);
        const max = Object.values(daily).reduce((a,b) => Math.max(a,b),1);
        byId('range').textContent = dates[0] + ' to ' + dates.at(-1) + ' / Peak ' + max;
        byId('daily').replaceChildren(...dates.map(day => {
            const bar = document.createElement('div');
            bar.style.height = (daily[day] / max * 100) + '%';
            bar.title = day + ' / ' + daily[day];
            return bar;
        }));
        // Keep the dashboard preview small. The main network can show more accounts when opened.
        const graph = await (await fetch('/api/graph?maxNodes=24')).json();
        const nodes = graph.nodes.map(n => ({data:{id:n.id,color:getNodeColor(n.riskCategory)}}));
        const edges = graph.edges.map(e => ({data:e}));
        if (miniGraph) miniGraph.destroy();
        byId('mini').replaceChildren();
        if (!nodes.length) {
            miniGraph = null;
            byId('mini').textContent = 'No medium, high or critical risk accounts.';
            return;
        }
        miniGraph = cytoscape({container:byId('mini'),elements:nodes.concat(edges),layout:{name:'circle',padding:12}, userZoomingEnabled:false,userPanningEnabled:false,
            style:[{selector:'node',style:{'background-color':'data(color)'}},{selector:'edge',style:{width:2,'line-color':'#8299a9'}}]});
    }
    window.addEventListener('pageshow', e => { if (e.persisted) location.reload(); });
    let cyInstance = null;
    let currentSelectedAccountId = null;
    let allSuspiciousAccounts = [];
    let currentSortColumn = 'riskScore';
    let currentSortAsc = false;
    let currentPage = 1;
    let pageSize = 15;

    // --- Navigation & View Switching ---
    const navLinks = document.querySelectorAll('.nav-link');
    const viewSections = document.querySelectorAll('.view-section');
    const pageTitle = document.getElementById('page-title');

    let hasDataset = false;
    // All the screens share one page. Changing the active section keeps the menu, title and visible data
    // together. History can still be opened when there is no current dataset.
    function switchView(viewName) {
        if (!hasDataset && viewName !== 'history') viewName = 'upload';
        document.body.classList.toggle('viewing-history', viewName === 'history');
        document.querySelector('.content-body').scrollTop = 0;
        navLinks.forEach(link => {
            if (link.getAttribute('data-view') === viewName) {
                link.classList.add('active');
            } else {
                link.classList.remove('active');
            }
        });

        viewSections.forEach(section => {
            if (section.id === `view-${viewName}`) {
                section.classList.add('active');
            } else {
                section.classList.remove('active');
            }
        });

        switch (viewName) {
            case 'dashboard':
                pageTitle.textContent = 'Overview';
                loadDashboardData();
                break;
            case 'upload':
                pageTitle.textContent = 'Dataset management';
                loadValidationStatus();
                break;
            case 'suspicious':
                pageTitle.textContent = 'Suspicious accounts';
                loadSuspiciousAccounts();
                break;
            case 'investigation':
                pageTitle.textContent = 'Account investigation';
                if (currentSelectedAccountId) {
                    loadAccountInvestigation(currentSelectedAccountId);
                }
                break;
            case 'network':
                pageTitle.textContent = 'Transaction network';
                setTimeout(() => {
                    // A hidden graph may have measured its container as zero pixels wide. Once the tab is visible
                    // we can either create it or resize the existing picture.
                    if (!cyInstance) {
                        loadGlobalGraph();
                    } else {
                        cyInstance.resize();
                    }
                }, 80);
                break;
            case 'models':
                pageTitle.textContent = 'Model comparison';
                loadModelComparison();
                break;
            case 'history':
                pageTitle.textContent = 'History';
                loadHistory();
                break;
            case 'reports':
                pageTitle.textContent = 'Reports';
                loadReportsView();
                break;
        }
    }

    navLinks.forEach(link => {
        link.addEventListener('click', (e) => {
            e.preventDefault();
            const view = link.getAttribute('data-view');
            if (view) switchView(view);
            if (innerWidth <= 800) document.body.classList.remove('toggled');
        });
    });

    // --- Dashboard Data Loading ---
    // The saved summary tells us whether to show the dashboard or ask for a first upload.
    // Seeing no high-risk accounts is different from having no data at all.
    async function loadDashboardData() {
        try {
            const res = await fetch('/api/dataset/summary');
            if (!res.ok) return;
            const data = await res.json();

            hasDataset = data.totalTransactions > 0;
            navLinks.forEach(a => a.setAttribute('aria-disabled', String(!hasDataset && !['upload','history'].includes(a.dataset.view))));
            document.getElementById('btn-run-analysis').disabled = !hasDataset;
            if (!hasDataset) {
                status.textContent = 'No dataset';
                switchView('upload');
                return;
            }

            status.textContent = data.totalAccounts + ' accounts / ' + (data.highRiskCount + data.criticalRiskCount) + ' high or critical';
            loadInsights().catch(console.error);
            // Dataset Summary Metrics
            document.getElementById('kpi-total-tx').textContent = Number(data.totalTransactions || 0).toLocaleString();
            document.getElementById('kpi-total-acc').textContent = Number(data.totalAccounts || 0).toLocaleString();
            document.getElementById('kpi-total-volume').textContent = '₹' + Number(data.totalTransactionValue || 0).toLocaleString(undefined, {minimumFractionDigits: 2});
            document.getElementById('kpi-avg-volume').textContent = 'Avg Tx: ₹' + Number(data.avgTransactionValue || 0).toLocaleString(undefined, {minimumFractionDigits: 2});
            document.getElementById('kpi-valid-records').textContent = Number(data.validRecords || 0).toLocaleString();
            document.getElementById('kpi-invalid-records').textContent = Number(data.invalidRecords || 0).toLocaleString();

            if (data.minDate && data.maxDate) {
                const d1 = data.minDate.replace('T', ' ').substring(0, 16);
                const d2 = data.maxDate.replace('T', ' ').substring(0, 16);
                document.getElementById('kpi-date-range').textContent = `Coverage: ${d1} to ${d2}`;
            }

            // Risk Distribution
            document.getElementById('stat-critical').textContent = Number(data.criticalRiskCount || 0).toLocaleString();
            document.getElementById('stat-high').textContent = Number(data.highRiskCount || 0).toLocaleString();
            document.getElementById('stat-medium').textContent = Number(data.mediumRiskCount || 0).toLocaleString();
            document.getElementById('stat-low').textContent = Number(data.lowRiskCount || 0).toLocaleString();

            // Priority Accounts Table & Dominant Indicators
            loadDashboardPriorityTable();
        } catch (err) {
            status.textContent = 'Dataset unavailable. Reload to retry.';
            console.error('Error loading dashboard summary:', err);
        }
    }

    // Keep the overview focused on the cases needing attention first. The account directory
    // also lets the investigator look up the other risk levels.
    async function loadDashboardPriorityTable() {
        try {
            const res = await fetch('/api/accounts/suspicious?minCategory=HIGH');
            if (!res.ok) return;
            const accounts = await res.json();
            const tbody = document.querySelector('#table-dashboard-priority tbody');
            tbody.innerHTML = '';

            const topList = accounts.slice(0, 5);
            if (topList.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; color: var(--text-muted); padding: 14px;">No high or critical risk accounts detected in the current dataset.</td></tr>';
            } else {
                topList.forEach((acc, idx) => {
                    const tr = document.createElement('tr');
                    const indSummary = acc.indicators && acc.indicators.length > 0 ? acc.indicators[0] : 'Elevated anomaly score';
                    tr.innerHTML = `
                        <td><strong>#${idx + 1}</strong></td>
                        <td><code>${escapeText(acc.accountId)}</code></td>
                        <td class="num"><strong style="color:${getRiskColor(acc.riskCategory)};">${acc.riskScore.toFixed(1)}</strong></td>
                        <td><span class="badge badge-${acc.riskCategory}">${acc.riskCategory}</span></td>
                        <td class="num">${(acc.passThroughRatio * 100).toFixed(1)}%</td>
                        <td class="num">${acc.avgHoldingTimeMinutes.toFixed(1)}m</td>
                        <td class="num">${acc.betweennessCentrality.toFixed(4)}</td>
                        <td style="font-size:0.75rem; color:var(--text-secondary); max-width:240px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${indSummary}</td>
                        <td>
                            <button class="btn btn-primary btn-sm btn-dash-inv" data-id="${escapeText(acc.accountId)}">Investigate</button>
                        </td>
                    `;
                    tbody.appendChild(tr);
                });

                document.querySelectorAll('.btn-dash-inv').forEach(btn => {
                    btn.addEventListener('click', () => {
                        currentSelectedAccountId = btn.getAttribute('data-id');
                        switchView('investigation');
                    });
                });
            }

            // Compute Dominant Indicators Breakdown
            loadDominantIndicators();

        } catch (err) {
            console.error('Error loading priority accounts:', err);
        }
    }

    // Two explanations can mention the same rule with different amounts or times. Grouping the
    // wording into topics lets us count the common reasons across accounts.
    async function loadDominantIndicators() {
        try {
            const res = await fetch('/api/accounts/suspicious');
            if (!res.ok) return;
            const accounts = await res.json();
            const indicatorCounts = {};

            accounts.forEach(acc => {
                if (acc.indicators && Array.isArray(acc.indicators)) {
                    acc.indicators.forEach(ind => {
                        let ruleKey = 'Behavioral Anomaly';
                        if (ind.toLowerCase().includes('pass-through')) ruleKey = 'High Pass-Through Ratio (≥80%)';
                        else if (ind.toLowerCase().includes('rapid')) ruleKey = 'Rapid Outbound Transfers (≤15m)';
                        else if (ind.toLowerCase().includes('counterparty')) ruleKey = 'High Counterparty Fan-In/Fan-Out';
                        else if (ind.toLowerCase().includes('burst')) ruleKey = 'High-Frequency Transaction Bursts';
                        else if (ind.toLowerCase().includes('betweenness')) ruleKey = 'Topological Bridge Centrality';
                        else if (ind.toLowerCase().includes('pagerank')) ruleKey = 'Significant PageRank Influence';
                        else if (ind.toLowerCase().includes('proximity') || ind.toLowerCase().includes('connected to')) ruleKey = 'Network Proximity to Flagged Mules';

                        indicatorCounts[ruleKey] = (indicatorCounts[ruleKey] || 0) + 1;
                    });
                }
            });

            const tbody = document.querySelector('#table-dominant-indicators tbody');
            tbody.innerHTML = '';

            const sortedKeys = Object.keys(indicatorCounts).sort((a, b) => indicatorCounts[b] - indicatorCounts[a]);
            if (sortedKeys.length === 0) {
                tbody.innerHTML = '<tr><td colspan="2" style="text-align:center; color: var(--text-muted); padding: 12px;">Standard baseline activity.</td></tr>';
                return;
            }

            sortedKeys.forEach(rule => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td style="font-size: 0.78rem; font-weight: 500;">${rule}</td>
                    <td class="num"><strong>${indicatorCounts[rule]}</strong> accounts</td>
                `;
                tbody.appendChild(tr);
            });
        } catch (err) {
            console.error('Error computing dominant indicators:', err);
        }
    }

    document.getElementById('btn-view-all-suspicious').addEventListener('click', () => {
        switchView('suspicious');
    });

    // --- Suspicious Accounts Directory (Sorting, Filtering, Pagination) ---
    async function loadSuspiciousAccounts() {
        try {
            const res = await fetch('/api/accounts/suspicious');
            if (!res.ok) return;
            allSuspiciousAccounts = await res.json();
            renderSuspiciousTable();
        } catch (err) {
            console.error('Error loading suspicious accounts:', err);
        }
    }

    // Filter and sort the whole list before taking one page. Otherwise searching from page two
    // could miss a matching account on page one.
    function renderSuspiciousTable() {
        const filterCategory = document.getElementById('filter-risk-category').value;
        const searchQuery = document.getElementById('search-account').value.trim().toLowerCase();

        let filtered = allSuspiciousAccounts.filter(acc => {
            if (filterCategory) {
                if (filterCategory === 'CRITICAL' && acc.riskCategory !== 'CRITICAL') return false;
                if (filterCategory === 'HIGH' && (acc.riskCategory !== 'HIGH' && acc.riskCategory !== 'CRITICAL')) return false;
                if (filterCategory === 'MEDIUM' && acc.riskCategory === 'LOW') return false;
            }
            if (searchQuery && !acc.accountId.toLowerCase().includes(searchQuery)) {
                return false;
            }
            return true;
        });

        // Apply Sorting
        filtered.sort((a, b) => {
            let valA = a[currentSortColumn];
            let valB = b[currentSortColumn];

            if (currentSortColumn === 'rank') {
                valA = allSuspiciousAccounts.indexOf(a);
                valB = allSuspiciousAccounts.indexOf(b);
            }

            // Text and numbers sort differently. As text, 100 would come before 20.
            if (typeof valA === 'string') {
                return currentSortAsc ? valA.localeCompare(valB) : valB.localeCompare(valA);
            }
            return currentSortAsc ? (valA - valB) : (valB - valA);
        });

        const totalFiltered = filtered.length;
        document.getElementById('suspicious-count-meta').textContent = `Showing ${totalFiltered} flagged accounts`;

        // Pagination calculations
        const totalPages = Math.max(1, Math.ceil(totalFiltered / pageSize));
        // A narrower search can remove the page we were on. Move back to the last available page.
        if (currentPage > totalPages) currentPage = totalPages;
        const startIndex = (currentPage - 1) * pageSize;
        const endIndex = Math.min(startIndex + pageSize, totalFiltered);
        const pagedData = filtered.slice(startIndex, endIndex);

        const tbody = document.querySelector('#table-suspicious tbody');
        tbody.innerHTML = '';

        if (pagedData.length === 0) {
            tbody.innerHTML = '<tr><td colspan="11" style="text-align:center; color: var(--text-muted); padding: 20px;">No accounts match the specified criteria.</td></tr>';
        } else {
            pagedData.forEach((acc, i) => {
                const rankNumber = startIndex + i + 1;
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td><strong>#${rankNumber}</strong></td>
                    <td><code>${escapeText(acc.accountId)}</code></td>
                    <td class="num"><strong style="color:${getRiskColor(acc.riskCategory)};">${acc.riskScore.toFixed(1)}</strong></td>
                    <td><span class="badge badge-${acc.riskCategory}">${acc.riskCategory}</span></td>
                    <td class="num">₹${Number(acc.incomingAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</td>
                    <td class="num">₹${Number(acc.outgoingAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2})}</td>
                    <td class="num">${acc.rapidTransferCount}</td>
                    <td class="num">${(acc.passThroughRatio * 100).toFixed(1)}%</td>
                    <td class="num">${acc.betweennessCentrality.toFixed(4)}</td>
                    <td class="num">${acc.pageRank.toFixed(4)}</td>
                    <td style="white-space: nowrap;">
                        <button class="btn btn-primary btn-sm btn-table-inv" data-id="${escapeText(acc.accountId)}">Investigate</button>
                        <button class="btn btn-secondary btn-sm btn-table-net" data-id="${escapeText(acc.accountId)}">Ego Network</button>
                    </td>
                `;
                tbody.appendChild(tr);
            });

            document.querySelectorAll('.btn-table-inv').forEach(btn => {
                btn.addEventListener('click', () => {
                    currentSelectedAccountId = btn.getAttribute('data-id');
                    switchView('investigation');
                });
            });

            document.querySelectorAll('.btn-table-net').forEach(btn => {
                btn.addEventListener('click', () => {
                    const accId = btn.getAttribute('data-id');
                    switchView('network');
                    focusAccountNetwork(accId);
                });
            });
        }

        // Update Pagination Controls
        document.getElementById('pagination-info').textContent = totalFiltered > 0
            ? `Showing ${startIndex + 1}–${endIndex} of ${totalFiltered} accounts`
            : 'Showing 0–0 of 0 accounts';
        document.getElementById('btn-prev-page').disabled = currentPage <= 1;
        document.getElementById('btn-next-page').disabled = currentPage >= totalPages;
    }

    document.getElementById('search-account').addEventListener('input', () => {
        currentPage = 1;
        renderSuspiciousTable();
    });

    document.getElementById('filter-risk-category').addEventListener('change', () => {
        currentPage = 1;
        renderSuspiciousTable();
    });

    document.getElementById('page-size-select').addEventListener('change', (e) => {
        pageSize = parseInt(e.target.value, 10);
        currentPage = 1;
        renderSuspiciousTable();
    });

    document.getElementById('btn-prev-page').addEventListener('click', () => {
        if (currentPage > 1) {
            currentPage--;
            renderSuspiciousTable();
        }
    });

    document.getElementById('btn-next-page').addEventListener('click', () => {
        currentPage++;
        renderSuspiciousTable();
    });

    // Column Sorting Listeners
    document.querySelectorAll('#table-suspicious th.sortable').forEach(th => {
        th.addEventListener('click', () => {
            const col = th.getAttribute('data-sort');
            if (currentSortColumn === col) {
                currentSortAsc = !currentSortAsc;
            } else {
                currentSortColumn = col;
                currentSortAsc = false;
            }
            renderSuspiciousTable();
        });
    });

    // --- Account Investigation Profile ---
    // The same view opens from the directory, network or a linked account. Using the ID here
    // gives us the same details whichever route the investigator took.
    async function loadAccountInvestigation(accountId) {
        if (!accountId) return;
        try {
            const res = await fetch(`/api/accounts/${encodeURIComponent(accountId)}`);
            if (!res.ok) return;
            const data = await res.json();

            document.getElementById('inv-account-id').textContent = data.accountId;
            const badge = document.getElementById('inv-badge');
            badge.className = `badge badge-${data.riskCategory}`;
            badge.textContent = `${data.riskCategory} RISK`;

            const scoreElem = document.getElementById('inv-score');
            scoreElem.textContent = data.riskScore.toFixed(1);
            scoreElem.style.color = getRiskColor(data.riskCategory);

            document.getElementById('inv-score-breakdown').textContent =
                `Rule Score: ${data.ruleScore.toFixed(1)} | ML Anomaly Score: ${data.anomalyScore.toFixed(1)}`;

            document.getElementById('inv-explanation').textContent = data.explanation;

            // Triggered Behavioral Indicators
            const indContainer = document.getElementById('inv-indicators-container');
            indContainer.innerHTML = '';
            if (data.indicators && data.indicators.length > 0) {
                data.indicators.forEach(ind => {
                    const div = document.createElement('div');
                    div.className = 'indicator-item';
                    div.innerHTML = `
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="flex-shrink:0; margin-top:2px;">
                            <circle cx="12" cy="12" r="10"/><line x1="12" x2="12" y1="8" y2="12"/><line x1="12" x2="12.01" y1="16" y2="16"/>
                        </svg>
                        <span>${escapeText(ind)}</span>
                    `;
                    indContainer.appendChild(div);
                });
            } else {
                indContainer.innerHTML = '<div style="font-size:0.76rem; color:var(--text-muted);">No suspicious behavioral indicators triggered.</div>';
            }

            // Transaction Behavior Metrics
            document.getElementById('inv-in-amount').textContent = '₹' + Number(data.incomingAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2});
            document.getElementById('inv-out-amount').textContent = '₹' + Number(data.outgoingAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2});
            document.getElementById('inv-in-count').textContent = data.incomingCount || 0;
            document.getElementById('inv-out-count').textContent = data.outgoingCount || 0;
            document.getElementById('inv-pass-through').textContent = `${(data.passThroughRatio * 100).toFixed(1)}%`;
            document.getElementById('inv-avg-hold').textContent = `${data.avgHoldingTimeMinutes.toFixed(1)} min`;
            document.getElementById('inv-rapid-count').textContent = data.rapidTransferCount;
            document.getElementById('inv-bursts').textContent = data.burstCount;

            // Graph Centrality Metrics (JGraphT)
            document.getElementById('inv-degree').textContent = data.degree;
            document.getElementById('inv-in-out-degree').textContent = `${data.inDegree} / ${data.outDegree}`;
            document.getElementById('inv-betweenness').textContent = data.betweennessCentrality.toFixed(5);
            document.getElementById('inv-pagerank').textContent = data.pageRank.toFixed(5);
            document.getElementById('inv-counterparties').textContent = data.counterpartyCount;
            document.getElementById('inv-high-risk-links').textContent = data.highRiskConnectedCount;

            // Connected High-Risk Counterparties Table
            const hrTbody = document.querySelector('#table-inv-high-risk tbody');
            hrTbody.innerHTML = '';
            if (data.highRiskConnections && data.highRiskConnections.length > 0) {
                data.highRiskConnections.forEach(c => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><code>${escapeText(c.accountId)}</code></td>
                        <td><span class="badge badge-${c.riskCategory}">${c.riskCategory}</span></td>
                        <td class="num">${c.riskScore.toFixed(1)}</td>
                        <td>${c.direction}</td>
                        <td class="num">₹${Number(c.totalTransferred).toLocaleString(undefined, {minimumFractionDigits: 2})}</td>
                        <td><button class="btn btn-secondary btn-sm btn-sub-inv" data-id="${escapeText(c.accountId)}">Inspect</button></td>
                    `;
                    hrTbody.appendChild(tr);
                });
                document.querySelectorAll('.btn-sub-inv').forEach(b => {
                    b.addEventListener('click', () => {
                        currentSelectedAccountId = b.getAttribute('data-id');
                        loadAccountInvestigation(currentSelectedAccountId);
                    });
                });
            } else {
                hrTbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:12px;">No linked counterparties flagged as high-risk.</td></tr>';
            }

            // Transaction History Table
            loadAccountTransactions(accountId);

        } catch (err) {
            console.error('Error loading investigation profile:', err);
        }
    }

    // Request the timeline separately so the directory does not have to carry every account's payments.
    async function loadAccountTransactions(accountId) {
        try {
            const res = await fetch(`/api/accounts/${encodeURIComponent(accountId)}/transactions`);
            if (!res.ok) return;
            const txs = await res.json();
            const tbody = document.querySelector('#table-inv-txs tbody');
            tbody.innerHTML = '';

            document.getElementById('inv-tx-count-meta').textContent = `${txs.length} transactions audited`;

            if (txs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:var(--text-muted); padding:12px;">No transaction records found.</td></tr>';
                return;
            }

            txs.forEach(tx => {
                const tr = document.createElement('tr');
                const isSender = tx.senderAccount.toLowerCase() === accountId.toLowerCase();
                tr.innerHTML = `
                    <td><code>${escapeText(tx.transactionId)}</code></td>
                    <td style="${isSender ? 'font-weight:700; color:var(--accent-blue);' : ''}">${escapeText(tx.senderAccount)}</td>
                    <td style="${!isSender ? 'font-weight:700; color:var(--accent-blue);' : ''}">${escapeText(tx.receiverAccount)}</td>
                    <td class="num"><strong>₹${Number(tx.amount).toLocaleString(undefined, {minimumFractionDigits: 2})}</strong></td>
                    <td style="font-size:0.75rem; color:var(--text-secondary);">${tx.timestamp.replace('T', ' ')}</td>
                    <td><span style="font-size:0.72rem; background:#f8f8f5; padding:2px 6px; border-radius:3px; border:1px solid var(--border-subtle);">${tx.transactionType}</span></td>
                `;
                tbody.appendChild(tr);
            });
        } catch (err) {
            console.error('Error loading account transactions:', err);
        }
    }

    document.getElementById('btn-inv-network').addEventListener('click', () => {
        if (currentSelectedAccountId) {
            switchView('network');
            focusAccountNetwork(currentSelectedAccountId);
        }
    });

    document.getElementById('btn-inv-print').addEventListener('click', () => {
        if (currentSelectedAccountId) {
            window.open(`/api/reports/${encodeURIComponent(currentSelectedAccountId)}/html`, '_blank');
        }
    });

    // --- Interactive Graph Visualization (Cytoscape.js Workstation) ---
    // The server ranks eligible accounts first. We cap the view at 120 to keep the canvas readable.
    // The analysis itself uses the full network.
    async function loadGlobalGraph() {
        try {
            const res = await fetch('/api/graph?maxNodes=120');
            if (!res.ok) return;
            const graphData = await res.json();
            renderCytoscape(graphData);
        } catch (err) {
            console.error('Error loading global graph:', err);
        }
    }

    // Two hops means we can see direct contacts and their contacts. This request starts at the chosen
    // account, so we are not limited to the nodes already drawn in the overview.
    async function focusAccountNetwork(accountId) {
        try {
            document.getElementById('graph-focus-input').value = accountId;
            const res = await fetch(`/api/graph/account/${encodeURIComponent(accountId)}?hops=2`);
            if (!res.ok) return;
            const graphData = await res.json();
            renderCytoscape(graphData);
        } catch (err) {
            console.error('Error loading ego network:', err);
        }
    }

    // Cytoscape connects each arrow to the nodes named by its source and target. Keep those IDs
    // unchanged even if the text we display beside a node changes.
    function renderCytoscape(graphData) {
        const container = document.getElementById('cy');
        if (!container) return;

        const elements = [];

        (graphData.nodes || []).forEach(n => {
            elements.push({
                data: {
                    id: n.id,
                    label: n.label,
                    riskScore: n.riskScore,
                    riskCategory: n.riskCategory,
                    degree: n.degree,
                    betweenness: n.betweenness,
                    pageRank: n.pageRank,
                    isCenter: n.metadata && n.metadata.isCenter
                }
            });
        });

        (graphData.edges || []).forEach(e => {
            elements.push({
                data: {
                    id: e.id,
                    source: e.source,
                    target: e.target,
                    totalAmount: e.totalAmount,
                    count: e.transactionCount
                }
            });
        });

        if (cyInstance) {
            // Discard the previous canvas and its event handlers before drawing a different network.
            cyInstance.destroy();
        }

        byId('graph-inspector').style.display = 'none';
        byId('graph-edge-inspector').style.display = 'none';
        cyInstance = cytoscape({
            container: container,
            elements: elements,
            style: [
                {
                    selector: 'node',
                    style: {
                        'label': 'data(label)',
                        'color': '#0b1c2c',
                        'font-size': '9px',
                        'font-family': '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
                        'text-valign': 'bottom',
                        'text-margin-y': 4,
                        'background-color': (ele) => getNodeColor(ele.data('riskCategory'), ele.data('isCenter')),
                        'width': (ele) => Math.max(18, Math.min(42, 16 + ele.data('degree') * 2)),
                        'height': (ele) => Math.max(18, Math.min(42, 16 + ele.data('degree') * 2)),
                        'border-width': (ele) => ele.data('isCenter') ? 4 : 1,
                        'border-color': (ele) => ele.data('isCenter') ? '#0b1c2c' : '#91a4af'
                    }
                },
                {
                    selector: 'edge',
                    style: {
                        'width': 2,
                        'line-color': '#91a4af',
                        'target-arrow-color': '#506171',
                        'target-arrow-shape': 'triangle',
                        'arrow-scale': 0.85,
                        'curve-style': 'bezier',
                        'opacity': 0.75
                    }
                },
                {
                    selector: 'node:selected',
                    style: {
                        'border-width': 3,
                        'border-color': '#183c56'
                    }
                },
                {
                    selector: 'edge:selected',
                    style: {
                        'line-color': '#183c56',
                        'target-arrow-color': '#183c56',
                        'width': 3,
                        'opacity': 1.0
                    }
                }
            ],
            layout: {
                name: document.getElementById('graph-layout-select').value,
                animate: false
            }
        });

        byId('graph-risk').value = '';
        // Click Node Inspector
        filterNodes();
        cyInstance.on('tap', 'node', (evt) => {
            const node = evt.target;
            const data = node.data();
            showNodeInspector(data);
            document.getElementById('graph-edge-inspector').style.display = 'none';
        });

        // Click Edge Inspector
        cyInstance.on('tap', 'edge', (evt) => {
            const edge = evt.target;
            const data = edge.data();
            showEdgeInspector(data);
            document.getElementById('graph-inspector').style.display = 'none';
        });
    }

    function getNodeColor(category, isCenter) {
        if (isCenter) return "#183c56";

        switch (category) {
            case 'CRITICAL': return '#b83d3d';
            case 'HIGH': return '#c76c35';
            case 'MEDIUM': return '#c49a36';
            case 'LOW':
            default: return '#43865c';
        }
    }

    function showNodeInspector(nodeData) {
        const overlay = document.getElementById('graph-inspector');
        overlay.style.display = 'block';
        document.getElementById('overlay-node-id').textContent = nodeData.id;
        const badge = document.getElementById('overlay-badge');
        badge.className = `badge badge-${nodeData.riskCategory}`;
        badge.textContent = nodeData.riskCategory;

        document.getElementById('overlay-score').textContent = Number(nodeData.riskScore || 0).toFixed(1);
        document.getElementById('overlay-degree').textContent = nodeData.degree;
        document.getElementById('overlay-betweenness').textContent = Number(nodeData.betweenness || 0).toFixed(5);
        document.getElementById('overlay-pagerank').textContent = Number(nodeData.pageRank || 0).toFixed(5);

        const btn = document.getElementById('btn-overlay-investigate');
        btn.onclick = () => {
            currentSelectedAccountId = nodeData.id;
            switchView('investigation');
        };
    }

    function showEdgeInspector(edgeData) {
        const overlay = document.getElementById('graph-edge-inspector');
        overlay.style.display = 'block';
        document.getElementById('edge-source').textContent = edgeData.source;
        document.getElementById('edge-target').textContent = edgeData.target;
        document.getElementById('edge-amount').textContent = '₹' + Number(edgeData.totalAmount || 0).toLocaleString(undefined, {minimumFractionDigits: 2});
        document.getElementById('edge-count').textContent = edgeData.count || 1;
    }

    document.getElementById('btn-graph-focus').addEventListener('click', () => {
        const val = document.getElementById('graph-focus-input').value.trim();
        if (val) focusAccountNetwork(val);
    });

    document.getElementById('btn-graph-reset').addEventListener('click', () => {
        document.getElementById('graph-focus-input').value = '';
        loadGlobalGraph();
    });

    document.getElementById('graph-layout-select').addEventListener('change', (e) => {
        if (cyInstance) {
            const layout = cyInstance.layout({ name: e.target.value, animate: true, animationDuration: 400 });
            layout.run();
        }
    });

    document.getElementById('btn-graph-fit').addEventListener('click', () => {
        if (cyInstance) cyInstance.fit(null, 25);
    });

    // --- Model Comparison View ---
    // Read the four results calculated by Java. Highlighting Model D identifies the proposed model
    // and does not mean it won an accuracy test.
    async function loadModelComparison() {
        try {
            const res = await fetch('/api/analysis/model-comparison');
            if (!res.ok) return;
            const data = await res.json();
            const tbody = document.getElementById('model-variants-tbody');
            tbody.innerHTML = '';

            (data.variants || []).forEach(variant => {
                const tr = document.createElement('tr');
                const isFull = variant.modelCode === 'MODEL_D';
                if (isFull) tr.className = 'highlight-model';

                const featuresList = (variant.featuresUsed || []).join(', ');
                const labelText = isFull ? 'Proposed Full Framework' : variant.name;

                tr.innerHTML = `
                    <td>
                        <strong>${variant.modelCode}</strong>
                        <div style="font-size:0.76rem; color:var(--text-secondary); margin-top:2px;">${labelText}</div>
                        ${isFull ? '<span class="academic-badge">Proposed Full Framework</span>' : ''}
                    </td>
                    <td style="font-size:0.75rem; color:var(--text-secondary); line-height:1.45;">
                        <strong>Features (${variant.featuresUsed.length}):</strong><br/>
                        ${featuresList}
                    </td>
                    <td style="font-size:0.76rem;">${variant.clusteringSummary || 'K-Means++ & Hierarchical'}</td>
                    <td class="num"><strong style="color:var(--risk-critical);">${variant.highOrCriticalCount}</strong> accounts</td>
                    <td class="num">${variant.averageAnomalyScore.toFixed(1)} / 100</td>
                `;
                tbody.appendChild(tr);
            });
        } catch (err) {
            console.error('Error loading model comparison:', err);
        }
    }

    // --- Reporting View ---
    let uploads = [], archived = [], historyPage = 0;
    const run = byId('history-run');
    const query = byId('history-query');
    const historyStatus = byId('history-status');
    const download = byId('history-download');
    const search = byId('dataset-search');
    const sort = byId('dataset-sort');
    const detail = byId('past-reports');
    const rename = byId('rename-dialog');
    const nameField = byId('rename-name');
    const count = byId('dataset-count');
    let datasetPage = 0;
    const perPage = 8;

    byId('open-history').onclick = () => switchView('history');
    // Start with upload summaries. We only ask for the list of accounts when a user picks a dataset.
    async function loadHistory() {
        count.textContent = 'Loading datasets...';
        detail.hidden = true;
        run.value = '';
        try {
            const response = await fetch('/api/history');
            if (!response.ok) throw new Error();
            uploads = await response.json();
            renderDatasets();
        } catch {
            uploads = [];
            renderDatasets();
            count.textContent = 'Could not load history. Reopen History to retry.';
        }
    }

    // An exact ID search keeps #1 separate from #10. Names and filenames can be partial matches
    // because people often remember only one word from an upload.
    function renderDatasets() {
        const term = search.value.trim().toLowerCase();
        const matches = uploads.filter(u => {
            const date = new Date(u.savedAt);
            // Build the search date using the viewer's local calendar. Converting to UTC first could move
            // a late-night upload to a different day from the one shown in the table.
            const localDate = [date.getFullYear(), String(date.getMonth()+1).padStart(2,'0'),
                String(date.getDate()).padStart(2,'0')].join('-');
            if (/^#\d+$/.test(term)) return term === '#' + u.id;
            return [u.name, u.filename, '#' + u.id, date.toLocaleDateString(), localDate]
                .some(value => value.toLowerCase().includes(term));
        });
        if (sort.value === 'name') matches.sort((a,b) => a.name.localeCompare(b.name));
        if (sort.value === 'size') matches.sort((a,b) => b.summary.totalTransactions - a.summary.totalTransactions);
        if (sort.value === 'asc') matches.reverse();
        const pages = Math.ceil(matches.length / perPage);
        datasetPage = Math.max(0, Math.min(datasetPage, pages - 1));
        const start = datasetPage * perPage;
        count.textContent = matches.length + ' of ' + uploads.length + ' uploads';
        byId('dataset-page').textContent = pages ? 'Page ' + (datasetPage + 1) + ' of ' + pages : '';
        byId('dataset-prev').disabled = datasetPage === 0;
        byId('dataset-next').disabled = datasetPage + 1 >= pages;
        const rows = byId('dataset-rows');
        rows.replaceChildren();
        if (!matches.length) {
            const cell = rows.insertRow().insertCell();
            cell.colSpan = 6;
            cell.textContent = uploads.length ? 'No matching datasets. Try another name or date.' :
                'No saved analyses yet. Upload a CSV in Dataset management to get started.';
        }
        for (const u of matches.slice(start, start + perPage)) {
            const row = rows.insertRow();
            const title = row.insertCell();
            const name = document.createElement('strong');
            name.textContent = u.name;
            const meta = document.createElement('div');
            meta.textContent = '#' + u.id + ' / ' + u.filename;
            title.append(name, meta);
            row.insertCell().textContent = new Date(u.savedAt).toLocaleString();
            for (const n of [u.summary.totalTransactions, u.summary.totalAccounts,
                u.summary.highRiskCount + u.summary.criticalRiskCount]) row.insertCell().textContent = n.toLocaleString();
            const actions = row.insertCell();
            const open = document.createElement('button');
            open.className = 'btn btn-primary btn-sm';
            open.textContent = 'View reports';
            open.onclick = () => {
                run.value = u.id;
                detail.hidden = false;
                byId('selected-name').textContent = u.name + ' / #' + u.id;
                selectUpload();
                byId('selected-name').focus({preventScroll:true});
                detail.scrollIntoView({block:'start'});
            };
            const edit = document.createElement('button');
            edit.className = 'btn btn-secondary btn-sm';
            edit.textContent = 'Rename';
            edit.onclick = () => {
                // We keep the upload ID while editing the label. Two files can share both a name and a filename.
                rename.dataset.id = u.id;
                nameField.value = u.name;
                byId('rename-file').textContent = '#' + u.id + ' / ' + u.filename;
                byId('rename-error').textContent = '';
                rename.showModal();
                nameField.select();
            };
            actions.append(open, edit);
            const headers = rows.closest('table').tHead.rows[0].cells;
            for (let i = 1; i <= 4; i++) row.cells[i].dataset.title = headers[i].textContent;
        }
    }

    // Hide the old report panel when the search or page changes so it cannot be mistaken for a new result.
    function changePage(page) {
        datasetPage = page;
        run.value = '';
        detail.hidden = true;
        renderDatasets();
    }
    search.oninput = sort.onchange = () => changePage(0);
    byId('dataset-prev').onclick = () => changePage(datasetPage - 1);
    byId('dataset-next').onclick = () => changePage(datasetPage + 1);
    byId('rename-cancel').onclick = () => rename.close();
    byId('rename-form').onsubmit = async event => {
        event.preventDefault();
        const name = nameField.value.trim();
        const id = rename.dataset.id;
        if (!name || name.length > 100) {
            byId('rename-error').textContent = 'Enter a name of 1 to 100 characters.';
            return;
        }
        byId('rename-save').disabled = true;
        try {
            const response = await fetch('/api/history/' + id + '/name',
                {method:'POST', body:new URLSearchParams({name})});
            if (!response.ok) throw new Error();
            uploads.find(u => String(u.id) === id).name = name;
            rename.close();
            if (search.value) search.value = '#' + id;
            changePage(search.value ? 0 : datasetPage);
            count.textContent = 'Saved as ' + name;
        } catch {
            byId('rename-error').textContent = 'Could not save this name. Please retry.';
        } finally {
            byId('rename-save').disabled = false;
        }
    };

    // Reading an old report must leave the current dataset alone. Use only the history endpoints here.
    async function selectUpload() {
        const upload = uploads.find(u => String(u.id) === run.value);
        query.value = '';
        historyPage = 0;
        archived = [];
        renderHistory();
        download.hidden = true;
        byId('history-summary').textContent = '';
        if (!upload) {
            historyStatus.textContent = 'No saved uploads.';
            return;
        }
        historyStatus.textContent = 'Loading reports...';
        const base = '/api/history/' + upload.id;
        try {
            const response = await fetch(base + '/accounts');
            if (!response.ok) throw new Error();
            const rows = await response.json();
            // If the user switched datasets while this request was in flight, ignore the older response.
            if (String(upload.id) !== run.value) return;
            archived = rows;
            const info = upload.summary;
            byId('history-summary').textContent = info.totalTransactions + ' transactions / ' +
                info.totalAccounts + ' accounts / ' + info.invalidRecords + ' invalid rows / ' +
                (info.criticalRiskCount + info.highRiskCount) + ' high or critical';
            download.href = base + '/analysis';
            download.download = upload.name.replace(/[^a-z0-9_-]+/gi,'-').slice(0,70) + '-' + upload.id + '.json';
            download.hidden = false;
            historyStatus.textContent = uploads.length + ' saved uploads';
            renderHistory();
        } catch {
            historyStatus.textContent = 'Unable to load reports. Reopen History to retry.';
        }
    }

    // These are account reports within one upload. Their search and page number are separate from
    // the list of datasets above.
    function renderHistory() {
        const matches = archived.filter(r => r.account.toLowerCase().includes(query.value.trim().toLowerCase()));
        const start = historyPage * 8;
        const list = byId('history-list');
        list.replaceChildren();
        for (const r of matches.slice(start, start + 8)) {
            const row = list.insertRow();
            row.insertCell().textContent = r.account;
            row.insertCell().textContent = r.category;
            row.insertCell().textContent = r.score.toFixed(1);
            const a = document.createElement('a');
            a.href = '/api/history/' + run.value + '/report?account=' + encodeURIComponent(r.account);
            a.target = '_blank';
            a.rel = 'noopener';
            a.textContent = 'Open report';
            row.insertCell().append(a);
        }
        byId('history-prev').disabled = !historyPage;
        byId('history-next').disabled = start + 8 >= matches.length;
        byId('history-count').textContent = matches.length ?
            (start + 1) + ' - ' + Math.min(start + 8, matches.length) + ' of ' + matches.length : 'No matching accounts';
    }
    query.oninput = () => { historyPage = 0; renderHistory(); };
    byId('history-prev').onclick = () => { historyPage--; renderHistory(); };
    byId('history-next').onclick = () => { historyPage++; renderHistory(); };

    // This screen describes the active analysis. History shows what was saved at upload time.
    async function loadReportsView() {
        try {
            const res = await fetch('/api/dataset/summary');
            if (!res.ok) return;
            const data = await res.json();

            document.getElementById('rep-total-tx').textContent = Number(data.totalTransactions || 0).toLocaleString();
            document.getElementById('rep-total-acc').textContent = Number(data.totalAccounts || 0).toLocaleString();
            document.getElementById('rep-total-vol').textContent = '₹' + Number(data.totalTransactionValue || 0).toLocaleString(undefined, {minimumFractionDigits: 2});

            document.getElementById('rep-count-critical').textContent = Number(data.criticalRiskCount || 0).toLocaleString();
            document.getElementById('rep-count-high').textContent = Number(data.highRiskCount || 0).toLocaleString();
            document.getElementById('rep-count-medium').textContent = Number(data.mediumRiskCount || 0).toLocaleString();
            document.getElementById('rep-count-low').textContent = Number(data.lowRiskCount || 0).toLocaleString();

            // Populate account selector
            const suspRes = await fetch('/api/accounts/suspicious');
            if (suspRes.ok) {
                const accounts = await suspRes.json();
                const select = document.getElementById('rep-account-select');
                select.innerHTML = '<option value="">Select Account for Dossier Export...</option>';
                accounts.forEach(acc => {
                    const opt = document.createElement('option');
                    opt.value = acc.accountId;
                    opt.textContent = `${acc.accountId} (Score: ${acc.riskScore.toFixed(1)} | ${acc.riskCategory})`;
                    select.appendChild(opt);
                });
            }
        } catch (err) {
            console.error('Error loading reports view:', err);
        }
    }

    document.getElementById('btn-rep-generate-dossier').addEventListener('click', () => {
        const accId = document.getElementById('rep-account-select').value;
        if (accId) {
            window.open(`/api/reports/${encodeURIComponent(accId)}/html`, '_blank');
        } else {
            alert('Please select an account from the dropdown list to generate its dossier.');
        }
    });

    // --- CSV Ingestion & Validation Handling ---
    const dropzone = document.getElementById('csv-dropzone');
    const fileInput = document.getElementById('csv-file-input');

    // Let the drop zone handle the file instead of letting the browser open the CSV as a new page.
    dropzone.addEventListener('dragover', (e) => {
        e.preventDefault();
        dropzone.style.borderColor = 'var(--accent-blue)';
    });

    dropzone.addEventListener('dragleave', () => {
        dropzone.style.borderColor = 'var(--border-default)';
    });

    dropzone.addEventListener('drop', (e) => {
        e.preventDefault();
        dropzone.style.borderColor = 'var(--border-default)';
        if (e.dataTransfer.files.length > 0) {
            uploadFile(e.dataTransfer.files[0]);
        }
    });

    fileInput.addEventListener('change', (e) => {
        if (e.target.files.length > 0) {
            uploadFile(e.target.files[0]);
        }
    });

    // Both the file picker and drag and drop come here. Disable the input while we wait so one
    // upload does not accidentally create two history entries.
    async function uploadFile(file) {
        if (fileInput.disabled) return;
        fileInput.disabled = true;
        byId('progress').textContent = 'Validating and analyzing ' + file.name + ' ...';
        // Send the optional name alongside the file. The server keeps the original filename as well.
        const formData = new FormData();
        formData.append('file', file);
        formData.append('name', byId('dataset-name').value.trim());

        try {
            const res = await fetch('/api/dataset/upload', {
                method: 'POST',
                body: formData
            });
            const data = await res.json();
            if (res.ok) {
                // Reset cached graphs and account views for the new dataset.
                window.location.reload();
            } else {
                byId('progress').textContent = data.message || data.error || 'Dataset rejected.';
            }
        } catch (err) {
            byId('progress').textContent = 'Upload request failed. ' + err.message;
        } finally {
            // Reset the picker so choosing the same file again after fixing it still triggers a change event.
            fileInput.value = '';
            fileInput.disabled = false;
        }
    }

    async function loadValidationStatus() {
        try {
            const res = await fetch('/api/dataset/validation-report');
            if (res.ok && res.status !== 204) {
                const data = await res.json();
                renderValidationReport(data);
            }
        } catch (err) {
            console.error('Error loading validation report:', err);
        }
    }

    // Show the reasons from the server that actually checked the file. Rechecking in JavaScript
    // could give a different answer about which rows were accepted.
    function renderValidationReport(data) {
        const panel = document.getElementById('validation-panel');
        panel.style.display = 'block';

        document.getElementById('val-filename').textContent = `Audited: ${data.filename || 'dataset.csv'}`;
        document.getElementById('val-total').textContent = Number(data.totalRecords || 0).toLocaleString();
        document.getElementById('val-valid').textContent = Number(data.validRecords || 0).toLocaleString();
        document.getElementById('val-invalid').textContent = Number(data.invalidRecords || 0).toLocaleString();
        document.getElementById('val-duplicate').textContent = Number(data.duplicateRecords || 0).toLocaleString();

        const tbody = document.getElementById('table-invalid-records-body');
        tbody.innerHTML = '';

        if (!data.invalidRowDetails || data.invalidRowDetails.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" style="text-align:center; color: var(--risk-low-text); padding: 14px;">No invalid rows found. Dataset is 100% compliant with validation constraints.</td></tr>';
        } else {
            data.invalidRowDetails.forEach(row => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>${row.rowNumber}</td>
                    <td><code>${escapeText(row.transactionId)}</code></td>
                    <td style="color:var(--risk-critical-text); font-weight:600;">${escapeText(row.reason)}</td>
                    <td style="font-size:0.74rem; font-family:var(--font-mono); color:var(--text-muted); max-width:320px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${escapeText(row.rawData)}</td>
                `;
                tbody.appendChild(tr);
            });
        }
    }

    // --- Run Detection Pipeline Button ---
    // A manual rerun uses the current transactions. It does not send a new CSV or create a history entry.
    document.getElementById('btn-run-analysis').addEventListener('click', async () => {
        const btn = document.getElementById('btn-run-analysis');
        try {
            btn.textContent = 'Computing Pipeline...';
            btn.disabled = true;

            const res = await fetch('/api/analysis/run', { method: 'POST' });
            if (res.ok) {
                await loadDashboardData();
                alert('Detection Pipeline Execution Complete!\nRule scoring, graph centralities, and anomaly clustering have been successfully updated.');
            }
        } catch (err) {
            alert('Analysis execution failed: ' + err.message);
        } finally {
            btn.innerHTML = '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg> Run Detection Pipeline';
            btn.disabled = false;
        }
    });

    function getRiskColor(cat) {
        switch (cat) {
            case 'CRITICAL': return 'var(--risk-critical)';
            case 'HIGH': return 'var(--risk-high)';
            case 'MEDIUM': return 'var(--risk-medium)';
            case 'LOW':
            default: return 'var(--risk-low)';
        }
    }

    // Initial Dashboard Bootstrap
    loadDashboardData();
});

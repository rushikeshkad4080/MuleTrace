package com.muledetection.service;

import com.muledetection.dto.AccountInvestigationDTO;
import com.muledetection.model.Transaction;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// We use the same report layout for the live investigation and the copy saved when a CSV is uploaded.
@Service
public class ReportService {

    private final AccountService accountService;

    public ReportService(AccountService accountService) {
        this.accountService = accountService;
    }

    public AccountInvestigationDTO getReportData(String accountId) {
        return accountService.getInvestigationProfile(accountId);
    }

    public String generateHtmlReport(String accountId) {
        return generateHtmlReport(accountId, accountService.getAccountTransactions(accountId));
    }

    // The caller supplies the account's rows. Use those same rows for the linked-account totals and the audit table.
    String generateHtmlReport(String accountId, List<Transaction> txs) {
        AccountInvestigationDTO p = accountService.getInvestigationProfile(accountId, txs);
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html><head><meta charset='utf-8'/>");
        // An account ID comes from the CSV. Escape it before placing it in HTML so characters like < and >
        // appear as text instead of changing the page.
        html.append("<title>Investigation Report - ").append(org.springframework.web.util.HtmlUtils.htmlEscape(accountId)).append("</title>");
        html.append("<style>");
        html.append("body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; color: #1e293b; background: #fff; padding: 40px; }");
        html.append(".header { border-bottom: 2px solid #183c56; padding-bottom: 20px; margin-bottom: 24px; }");
        html.append(".badge { display: inline-block; padding: 4px 12px; border-radius: 9999px; font-weight: bold; font-size: 0.85rem; }");
        html.append(".badge-CRITICAL { background: #fee2e2; color: #b91c1c; }");
        html.append(".badge-HIGH { background: #ffedd5; color: #c2410c; }");
        html.append(".badge-MEDIUM { background: #fef3c7; color: #b45309; }");
        html.append(".badge-LOW { background: #dcfce7; color: #15803d; }");
        html.append(".grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 20px; margin-bottom: 24px; }");
        html.append(".card { border: 1px solid #e2e8f0; border-radius: 8px; padding: 18px; background: #f8fafc; }");
        html.append("h1 { font: 400 32px Georgia, serif; margin: 0 0 8px 0; color: #0b1c2c; }");
        html.append("h2 { font: 400 22px Georgia, serif; border-bottom: 2px solid #e9c995; padding-bottom: 6px; margin-top: 0; }");
        html.append("table { width: 100%; border-collapse: collapse; margin-top: 12px; font-size: 0.9rem; }");
        html.append("th, td { border: 1px solid #cbd5e1; padding: 8px 12px; text-align: left; }");
        html.append("th { background: #f1f5f9; }");
        html.append(".indicator { background: #fff; border-left: 3px solid #ef4444; padding: 6px 12px; margin-bottom: 6px; border-radius: 4px; }");
        html.append("@media print { body { padding: 0; } .no-print { display: none; } }");
        html.append("</style></head><body>");

        // Action buttons (Print / Close)
        html.append("<div class='no-print' style='margin-bottom: 20px;'>");
        html.append("<button onclick='window.print()' style='padding: 8px 16px; background: #183c56; color: white; border: none; border-radius: 6px; cursor: pointer; font-weight: 600;'>Print / Save as PDF</button>");
        html.append("</div>");

        // Report Header
        html.append("<div class='header'>");
        html.append("<div style='font-size: 0.85rem; text-transform: uppercase; color: #64748b; font-weight: 600;'>Financial Crime Intelligence - Decision Support System</div>");
        html.append("<h1>Potential Money Mule Investigation Dossier</h1>");
        html.append("<div>Generated at: ").append(LocalDateTime.now().format(dtf)).append(" | Case Subject: <strong>").append(org.springframework.web.util.HtmlUtils.htmlEscape(accountId)).append("</strong></div>");
        html.append("</div>");

        // Risk Overview Card
        html.append("<div class='card' style='margin-bottom: 24px; background: #ffffff; border-left: 5px solid #183c56;'>");
        html.append("<h2>Risk Assessment Summary</h2>");
        html.append("<p>Risk Score: <strong style='font-size: 1.3rem;'>").append(p.getRiskScore()).append(" / 100</strong> &nbsp;");
        html.append("<span class='badge badge-").append(p.getRiskCategory().name()).append("'>").append(p.getRiskCategory().name()).append(" RISK</span></p>");
        html.append("<p><strong>Behavioral Rationale:</strong> ").append(org.springframework.web.util.HtmlUtils.htmlEscape(p.getExplanation())).append("</p>");
        html.append("<div style='margin-top: 10px;'><strong>Detected Behavioral Indicators:</strong></div>");
        for (String ind : p.getIndicators()) {
            html.append("<div class='indicator'>").append(org.springframework.web.util.HtmlUtils.htmlEscape(ind)).append("</div>");
        }
        html.append("</div>");

        // Metrics Grid
        html.append("<div class='grid'>");

        // Card 1: Transaction Flow & Temporal Dynamics
        html.append("<div class='card'>");
        html.append("<h2>Transaction Flow & Temporal Dynamics</h2>");
        html.append("<p>Total Incoming: <strong>₹").append(p.getIncomingAmount()).append("</strong> (").append(p.getIncomingCount()).append(" txs)</p>");
        html.append("<p>Total Outgoing: <strong>₹").append(p.getOutgoingAmount()).append("</strong> (").append(p.getOutgoingCount()).append(" txs)</p>");
        html.append("<p>Pass-Through Ratio: <strong>").append(String.format("%.1f%%", p.getPassThroughRatio() * 100)).append("</strong></p>");
        html.append("<p>Average Holding Time: <strong>").append(String.format("%.1f minutes", p.getAvgHoldingTimeMinutes())).append("</strong></p>");
        html.append("<p>Rapid Transfers (&le;15 mins): <strong>").append(p.getRapidTransferCount()).append("</strong></p>");
        html.append("<p>Burst Periods: <strong>").append(p.getBurstCount()).append("</strong></p>");
        html.append("</div>");

        // Card 2: Graph Network Analytics (JGraphT)
        html.append("<div class='card'>");
        html.append("<h2>Graph Centrality Metrics (JGraphT)</h2>");
        html.append("<p>Total Degree: <strong>").append(p.getDegree()).append("</strong> (In: ").append(p.getInDegree()).append(", Out: ").append(p.getOutDegree()).append(")</p>");
        html.append("<p>Betweenness Centrality: <strong>").append(String.format("%.5f", p.getBetweennessCentrality())).append("</strong></p>");
        html.append("<p>PageRank Score: <strong>").append(String.format("%.5f", p.getPageRank())).append("</strong></p>");
        html.append("<p>Connected Accounts: <strong>").append(p.getConnectedAccountsCount()).append("</strong></p>");
        html.append("<p>High-Risk Linked Nodes: <strong><span style='color: #b91c1c;'>").append(p.getHighRiskConnectedCount()).append("</span></strong></p>");
        html.append("</div>");

        html.append("</div>"); // end grid

        // Connected Accounts Section
        html.append("<div class='card' style='margin-bottom: 24px;'>");
        html.append("<h2>Linked High-Risk Counterparties</h2>");
        if (p.getHighRiskConnections().isEmpty()) {
            html.append("<p style='color: #64748b;'>No high-risk or critical connected accounts identified.</p>");
        } else {
            html.append("<table><thead><tr><th>Counterparty Account</th><th>Risk Category</th><th>Risk Score</th><th>Direction</th><th>Total Transferred</th></tr></thead><tbody>");
            for (AccountInvestigationDTO.ConnectedAccountInfo c : p.getHighRiskConnections()) {
                html.append("<tr>");
                html.append("<td><strong>").append(org.springframework.web.util.HtmlUtils.htmlEscape(c.getAccountId())).append("</strong></td>");
                html.append("<td><span class='badge badge-").append(c.getRiskCategory().name()).append("'>").append(c.getRiskCategory().name()).append("</span></td>");
                html.append("<td>").append(c.getRiskScore()).append("</td>");
                html.append("<td>").append(c.getDirection()).append("</td>");
                html.append("<td>₹").append(c.getTotalTransferred()).append("</td>");
                html.append("</tr>");
            }
            html.append("</tbody></table>");
        }
        html.append("</div>");

        // The totals are easier to check when the reader can see the individual payments behind them.
        // Transactions Audit Log
        html.append("<div class='card'>");
        html.append("<h2>Transaction Audit Log (").append(txs.size()).append(" records)</h2>");
        html.append("<table><thead><tr><th>Tx ID</th><th>Sender</th><th>Receiver</th><th>Amount</th><th>Timestamp</th><th>Type</th></tr></thead><tbody>");
        for (Transaction tx : txs) {
            html.append("<tr>");
            html.append("<td>").append(org.springframework.web.util.HtmlUtils.htmlEscape(tx.getTransactionId())).append("</td>");
            html.append("<td").append(tx.getSenderAccount().equalsIgnoreCase(accountId) ? " style='font-weight:bold; color:#183c56;'" : "").append(">").append(org.springframework.web.util.HtmlUtils.htmlEscape(tx.getSenderAccount())).append("</td>");
            html.append("<td").append(tx.getReceiverAccount().equalsIgnoreCase(accountId) ? " style='font-weight:bold; color:#183c56;'" : "").append(">").append(org.springframework.web.util.HtmlUtils.htmlEscape(tx.getReceiverAccount())).append("</td>");
            html.append("<td>₹").append(tx.getAmount()).append("</td>");
            html.append("<td>").append(tx.getTimestamp().format(dtf)).append("</td>");
            html.append("<td>").append(tx.getTransactionType()).append("</td>");
            html.append("</tr>");
        }
        html.append("</tbody></table>");
        html.append("</div>");

        // Footer disclaimer adhering to decision support rules
        html.append("<div style='margin-top: 30px; font-size: 0.8rem; color: #94a3b8; border-top: 1px solid #e2e8f0; padding-top: 12px;'>");
        html.append("LEGAL & REGULATORY NOTICE: This dossier is produced by an academic decision-support prototype. Indicators represent potential behavioral anomalies consistent with money-muling patterns and do not constitute legal determination of culpability.");
        html.append("</div>");

        html.append("</body></html>");
        return html.toString();
    }
}

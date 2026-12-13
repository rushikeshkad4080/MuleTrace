package com.muledetection.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.muledetection.dto.DatasetSummaryDTO;
import com.muledetection.dto.ModelComparisonDTO;
import com.muledetection.exception.ResourceNotFoundException;
import com.muledetection.exception.InvalidCSVException;
import com.muledetection.model.Transaction;
import com.muledetection.model.ValidationResult;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.OffsetDateTime;
import java.util.*;

// We give every successful upload its own history entry. This lets us revisit an old report while
// someone is working with a newer dataset, even when both files had the same name.
@Service
public class ArchiveService implements ApplicationRunner {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final CSVService csv;
    private final DetectionService detection;
    private final ReportService reports;
    private final TransactionTemplate transaction;

    public ArchiveService(JdbcTemplate db, ObjectMapper json, CSVService csv, DetectionService detection,
                          ReportService reports, TransactionTemplate transaction) {
        this.db = db;
        this.json = json;
        this.csv = csv;
        this.detection = detection;
        this.reports = reports;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        restoreLatest();
    }

    // The most recent successful upload is the one the active tables belong to. Restore its validation
    // counts and model results too, so the screen does not mix numbers from different uploads.
    private void restoreLatest() {
        var latest = db.query("select validation_json, summary_json, models_json from upload_history order by id desc limit 1",
                (rs, i) -> List.of(rs.getString(1), rs.getString(2), rs.getString(3)));
        if (latest.isEmpty()) {
            csv.resetActiveData(null);
            detection.restore(null, null);
            return;
        }
        var data = latest.get(0);
        csv.resetActiveData(decode(data.get(0), ValidationResult.class));
        detection.restore(decode(data.get(1), DatasetSummaryDTO.class), decode(data.get(2), ModelComparisonDTO.class));
    }

    private String checkedName(String input) {
        String name = input.strip();
        if (name.isBlank() || name.length() > 100 || name.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidCSVException("Use a dataset name of 1 to 100 characters on one line.");
        }
        return name;
    }

    // Only the display name changes. The original filename stays on record and the ID still finds the same reports.
    public void rename(long id, String name) {
        if (db.update("update upload_history set display_name = ? where id = ?", checkedName(name), id) == 0) {
            throw new ResourceNotFoundException("Upload not found");
        }
    }

    public synchronized ValidationResult ingest(MultipartFile file, String name) {
        String displayName = name == null || name.isBlank() ? null : checkedName(name);
        // Publish the active dataset and its historical reports in a single commit.
        try {
            return transaction.execute(status -> {
                var validation = csv.processAndIngestCSV(file);
                var summary = detection.runFullDetectionPipeline();
                // We need the ID the database just assigned. Guessing it from the filename or row count could
                // attach these reports to another upload.
                var key = new GeneratedKeyHolder();
                db.update(connection -> {
                    var ps = connection.prepareStatement("""
                            insert into upload_history(filename, summary_json, validation_json, models_json, display_name)
                            values (?, ?, ?, ?, ?)
                            """, new String[]{"id"});
                    ps.setString(1, validation.getFilename());
                    ps.setString(2, encode(summary));
                    ps.setString(3, encode(validation));
                    ps.setString(4, encode(detection.getModelComparison()));
                    ps.setString(5, displayName);
                    return ps;
                }, key);
                saveReports(Objects.requireNonNull(key.getKey()).longValue());
                return validation;
            });
        // The database rolls back failed writes, but Java lists and maps do not roll themselves back.
        // Reload the last saved state before passing the error back to the caller.
        } catch (RuntimeException error) {
            restoreLatest();
            throw error;
        }
    }

    private void saveReports(long id) {
        // An account report needs both money in and money out. Group the rows once so building every report
        // does not mean reading the entire CSV again for every account.
        Map<String, List<Transaction>> index = new HashMap<>();
        for (var tx : csv.getActiveTransactions()) {
            index.computeIfAbsent(tx.getSenderAccount(), k -> new ArrayList<>()).add(tx);
            index.computeIfAbsent(tx.getReceiverAccount(), k -> new ArrayList<>()).add(tx);
        }
        // Write up to 50 reports at a time to cut down on database calls. We save the finished HTML
        // so a future change to the scoring code will not rewrite an earlier investigation.
        db.batchUpdate("""
                insert into archived_reports(upload_id, account_id, category, score, report_html)
                values (?, ?, ?, ?, ?)
                """, detection.getSuspiciousAccounts(null), 50, (ps, risk) -> {
            String account = risk.getAccountId();
            var rows = index.get(account);
            rows.sort(Comparator.comparing(Transaction::getTimestamp));
            ps.setLong(1, id);
            ps.setString(2, account);
            ps.setString(3, risk.getRiskCategory().name());
            ps.setDouble(4, risk.getRiskScore());
            ps.setString(5, reports.generateHtmlReport(account, rows));
        });
    }

    public record Upload(long id, String filename, String name, OffsetDateTime savedAt, JsonNode summary) {}
    public record Report(String account, String category, double score) {}

    // The history list only needs names, dates and totals. Wait until someone opens a report to read its HTML.
    public List<Upload> uploads() {
        return db.query("select id, filename, coalesce(display_name, filename), saved_at, summary_json from upload_history order by id desc",
                (rs, i) -> new Upload(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class),
                        decode(rs.getString(5), JsonNode.class)));
    }

    public List<Report> accounts(long id) {
        return db.query("""
                select account_id, category, score from archived_reports
                where upload_id = ? order by score desc, account_id
                """, (rs, i) -> new Report(rs.getString(1), rs.getString(2), rs.getDouble(3)), id);
    }

    public JsonNode analysis(long id) {
        return db.query("select summary_json, validation_json, models_json, coalesce(display_name, filename), saved_at from upload_history where id = ?",
                (rs, i) -> json.createObjectNode()
                        .put("uploadId", id).put("name", rs.getString(4)).put("savedAt", rs.getObject(5, OffsetDateTime.class).toString())
                        .putPOJO("summary", decode(rs.getString(1), JsonNode.class))
                        .putPOJO("validation", decode(rs.getString(2), JsonNode.class))
                        .putPOJO("models", decode(rs.getString(3), JsonNode.class)), id)
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Upload not found"));
    }

    // The same account can appear in several uploads. Both the upload ID and the account ID matter here.
    public String html(long id, String account) {
        return db.query("select report_html from archived_reports where upload_id = ? and account_id = ?",
                (rs, i) -> rs.getString(1), id, account).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Report not found"));
    }

    private String encode(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot archive report", e);
        }
    }

    private <T> T decode(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot read archived report", e);
        }
    }
}

package com.muledetection.controller;

import com.muledetection.model.ValidationResult;
import com.muledetection.service.CSVService;
import com.muledetection.service.ArchiveService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

// We hand the whole upload to ArchiveService so the new active dataset and its saved reports go together.
@RestController
@RequestMapping("/api/dataset")
public class UploadController {

    private final CSVService csvService;
    private final ArchiveService archive;

    public UploadController(CSVService csvService, ArchiveService archive) {
        this.csvService = csvService;
        this.archive = archive;
    }

    @PostMapping("/upload")
    public ResponseEntity<ValidationResult> uploadCSV(@RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String name) {
        return ResponseEntity.ok(archive.ingest(file, name));
    }

    @GetMapping("/overview")
    public java.util.Map<String, Object> overview() {
        var rows = csvService.getActiveTransactions();
        // Group payments by calendar date so the browser can draw the chart without downloading every row.
        // Dates with no activity have no entry in this map.
        var daily = rows.stream().collect(java.util.stream.Collectors.groupingBy(
                tx -> tx.getTimestamp().toLocalDate(), java.util.TreeMap::new,
                java.util.stream.Collectors.counting()));
        // Eight rows give the uploader a quick check of the columns. The daily totals above use all accepted rows.
        return java.util.Map.of("daily", daily, "preview", rows.stream().limit(8).toList());
    }

    @GetMapping("/validation-report")
    public ResponseEntity<ValidationResult> getValidationReport() {
        ValidationResult result = csvService.getLatestValidationResult();
        // Before the first upload there is no report to display. A 204 response lets the page leave that panel empty.
        if (result == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(result);
    }
}

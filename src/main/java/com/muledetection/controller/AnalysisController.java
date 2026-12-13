package com.muledetection.controller;

import com.muledetection.dto.DatasetSummaryDTO;
import com.muledetection.dto.ModelComparisonDTO;
import com.muledetection.service.DetectionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// Opening the dashboard reads the current numbers. The separate Run action explicitly asks us to
// calculate them again and does not create another CSV upload in History.
@RestController
@RequestMapping("/api")
public class AnalysisController {

    private final DetectionService detectionService;

    public AnalysisController(DetectionService detectionService) {
        this.detectionService = detectionService;
    }

    @PostMapping("/analysis/run")
    public ResponseEntity<DatasetSummaryDTO> runAnalysis() {
        DatasetSummaryDTO summary = detectionService.runFullDetectionPipeline();
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/dataset/summary")
    public ResponseEntity<DatasetSummaryDTO> getSummary() {
        DatasetSummaryDTO summary = detectionService.getDatasetSummary();
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/analysis/model-comparison")
    public ResponseEntity<ModelComparisonDTO> getModelComparison() {
        ModelComparisonDTO comparison = detectionService.getModelComparison();
        return ResponseEntity.ok(comparison);
    }
}

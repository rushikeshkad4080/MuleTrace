package com.muledetection.controller;

import com.muledetection.dto.AccountInvestigationDTO;
import com.muledetection.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// The workspace can read the account details as data. The printable view needs a complete HTML page
// so it can open in its own tab and still work with the browser's Print command.
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountInvestigationDTO> getReportData(@PathVariable String accountId) {
        AccountInvestigationDTO report = reportService.getReportData(accountId);
        return ResponseEntity.ok(report);
    }

    @GetMapping(value = "/{accountId}/html", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> getHtmlReport(@PathVariable String accountId) {
        String html = reportService.generateHtmlReport(accountId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
                .body(html);
    }
}

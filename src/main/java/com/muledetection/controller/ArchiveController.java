package com.muledetection.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.muledetection.service.ArchiveService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

// History uses the upload ID in each URL so two files with the same name can still be opened separately.
@RestController
@RequestMapping("/api/history")
public class ArchiveController {
    private final ArchiveService archive;

    public ArchiveController(ArchiveService archive) {
        this.archive = archive;
    }

    @GetMapping
    public List<ArchiveService.Upload> uploads() {
        return archive.uploads();
    }

    @PostMapping("/{id}/name")
    public void rename(@PathVariable long id, @RequestParam String name) {
        archive.rename(id, name);
    }

    // List the accounts first. A saved report can contain many payments, so only send it when requested.
    @GetMapping("/{id}/accounts")
    public List<ArchiveService.Report> accounts(@PathVariable long id) {
        return archive.accounts(id);
    }

    // This download keeps the summary, rejected rows and model comparison together for the chosen upload.
    @GetMapping("/{id}/analysis")
    public JsonNode analysis(@PathVariable long id) {
        return archive.analysis(id);
    }

    @GetMapping(value = "/{id}/report", produces = "text/html;charset=UTF-8")
    public String report(@PathVariable long id, @RequestParam String account) {
        return archive.html(id, account);
    }
}

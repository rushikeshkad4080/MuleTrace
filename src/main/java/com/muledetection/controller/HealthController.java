package com.muledetection.controller;

import com.muledetection.service.EmailCodeProvider;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.dao.DataAccessException;

@RestController
public class HealthController {
    private final ApplicationAvailability availability;
    private final JdbcTemplate db;
    private final EmailCodeProvider codes;

    public HealthController(ApplicationAvailability availability, JdbcTemplate db, EmailCodeProvider codes) {
        this.availability = availability;
        this.db = db;
        this.codes = codes;
    }

    // Railway should wait for the previous analysis to load before directing traffic here.
    // Check configuration without sending mail or exposing credentials or upload details.
    @GetMapping("/healthz")
    public ResponseEntity<Void> readiness() {
        if (!codes.configured() || availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC)
            return ResponseEntity.status(503).build();
        try {
            db.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok().build();
        } catch (DataAccessException failure) {
            return ResponseEntity.status(503).build();
        }
    }
}

package com.muledetection.controller;

import com.muledetection.service.EmailCodeProvider;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class EmailLoginController {
    private final EmailCodeProvider codes;

    public EmailLoginController(EmailCodeProvider codes) {
        this.codes = codes;
    }

    // Count requests for unknown addresses too. Keep the number of source entries bounded.
    private record Window(long start, int count) {}
    private final Map<String, Window> sources = new LinkedHashMap<>();

    private synchronized boolean allow(String source) {
        long now = System.nanoTime();
        Window window = sources.get(source);
        if (window == null || now - window.start() >= 60_000_000_000L) {
            if (window == null && sources.size() >= 4096) sources.remove(sources.keySet().iterator().next());
            window = new Window(now, 0);
        }
        if (window.count() >= 15) return false;
        sources.put(source, new Window(window.start(), window.count() + 1));
        return true;
    }

    @PostMapping("/auth/code")
    public ResponseEntity<String> request(@RequestParam String email, HttpSession session, HttpServletRequest request) {
        if (!allow(request.getRemoteAddr())) return ResponseEntity.status(429).body("Too many requests");
        return switch (codes.request(email, session.getId())) {
            case UNAUTHORIZED -> ResponseEntity.status(422).body("Unauthorized email address");
            case LIMITED -> ResponseEntity.status(429).body("Too many requests");
            case UNAVAILABLE -> ResponseEntity.status(503).build();
            case DELIVERY_FAILED -> ResponseEntity.status(502).build();
            case ACCEPTED -> ResponseEntity.accepted().build();
        };
    }
}

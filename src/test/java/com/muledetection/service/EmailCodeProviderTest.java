package com.muledetection.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import java.time.ZoneId;

class EmailCodeProviderTest {
    private static final String EMAIL = "reviewer@example.com";
    private Instant now = Instant.EPOCH;
    private final List<String> messages = new ArrayList<>();
    private EmailCodeProvider provider;
    private boolean failDelivery;

    @BeforeEach
    void ready() {
        // Move the test clock forward instead of making the suite wait five real minutes.
        Clock clock = new Clock() {
            public Instant instant() { return now; }
            public ZoneId getZone() { return ZoneId.of("UTC"); }
            public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        };
        var mail = new SignInMail(null, null, "sender@example.com", "", "test", "test") {
            @Override
            public void send(String recipient, String code) throws java.io.IOException {
                assertEquals(EMAIL, recipient);
                messages.add(code);
                if (failDelivery) throw new java.io.IOException();
            }
        };
        provider = new EmailCodeProvider(EMAIL, mail, Runnable::run, clock);
    }

    private void login(String session, String code) {
        var token = UsernamePasswordAuthenticationToken.unauthenticated(EMAIL, code);
        var details = new WebAuthenticationDetails("127.0.0.1", session);
        token.setDetails(details);
        assertTrue(provider.authenticate(token).isAuthenticated());
    }

    @Test
    void onlyApprovedAddressesReceiveCodesAndOnlyOneBrowserCanUseThem() throws Exception {
        provider.request("unknown@example.com", "a");
        assertTrue(messages.isEmpty());
        provider.request(" Reviewer@Example.com ", "a");
        String code = messages.get(0);
        assertTrue(code.matches("[0-9]{8}"));
        assertThrows(BadCredentialsException.class, () -> login("b", code));
        login("a", code);
        assertThrows(BadCredentialsException.class, () -> login("a", code));
    }

    @Test
    void expiresAtFiveMinutes() {
        assertEquals(EmailCodeProvider.Outcome.ACCEPTED, provider.request(EMAIL, "a"));
        now = now.plusSeconds(300);
        assertThrows(BadCredentialsException.class, () -> login("a", messages.get(0)));
    }

    @Test
    void fiveFailedAttemptsInvalidateTheCode() {
        provider.request(EMAIL, "a");
        for (int i = 0; i < 5; i++) {
            assertThrows(BadCredentialsException.class, () -> login("a", "bad"));
        }
        assertThrows(BadCredentialsException.class, () -> login("a", messages.get(0)));
    }

    @Test
    void cooldownReplacementAndRollingLimit() {
        for (int i = 0; i < 7; i++) {
            provider.request(EMAIL, "session" + i);
            provider.request(EMAIL, "other");
            now = now.plusSeconds(60);
        }
        assertEquals(6, messages.size());
        assertThrows(BadCredentialsException.class, () -> login("session0", messages.get(0)));
        login("session5", messages.get(5));
        now = Instant.EPOCH.plusSeconds(3600);
        provider.request(EMAIL, "new");
        assertEquals(7, messages.size());
    }

    @Test
    void failedMailCannotLeaveAnActiveCode() throws Exception {
        failDelivery = true;
        assertEquals(EmailCodeProvider.Outcome.DELIVERY_FAILED, provider.request(EMAIL, "a"));
        assertThrows(BadCredentialsException.class, () -> login("a", messages.get(0)));
    }
}

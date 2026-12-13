package com.muledetection.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

// Spring uses this provider instead of the default generated password.
// Only approved mailboxes can have entries, so the maps stay bounded by the approval list.
@Component
public class EmailCodeProvider implements AuthenticationProvider {
    private static final Logger log = LoggerFactory.getLogger(EmailCodeProvider.class);
    private final Set<String> approved;
    private final TaskExecutor executor;
    private final SignInMail mail;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final byte[] secret = new byte[32];
    private final Map<String, Challenge> pending = new HashMap<>();
    private final Map<String, Deque<Instant>> requests = new HashMap<>();

    private static class Challenge {
        final String session;
        final byte[] digest;
        final Instant expiry;
        int attempts = 5;

        Challenge(String session, byte[] digest, Instant expiry) {
            this.session = session;
            this.digest = digest;
            this.expiry = expiry;
        }
    }

    public EmailCodeProvider(@Value("${app.login.emails}") String emails, SignInMail mail,
                             @Qualifier("loginMailExecutor") TaskExecutor executor, Clock clock) {
        this.approved = Arrays.stream(emails.split(",")).map(EmailCodeProvider::normalize)
                .filter(s -> s.matches("[a-z0-9._%+-]+@[a-z0-9.-]+[.][a-z]{2,}"))
                .collect(Collectors.toUnmodifiableSet());
        this.mail = mail;
        this.executor = executor;
        this.clock = clock;
        random.nextBytes(secret);
        if (approved.isEmpty()) log.warn("Set MULETRACE_APPROVED_EMAILS to at least one valid email address.");
        if (!configured()) log.warn("Email sign-in disabled. Correct the missing settings above and restart.");
        else log.info("Email sign-in configured. Delivery will be attempted on request.");
    }

    public boolean configured() {
        return !approved.isEmpty() && mail.configured();
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    // The stored value alone cannot be used as the code. The private key changes on restart.
    private byte[] digest(String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal((email + ":" + code).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public enum Outcome { ACCEPTED, UNAUTHORIZED, LIMITED, UNAVAILABLE, DELIVERY_FAILED }

    public Outcome request(String input, String session) {
        String email = normalize(input);
        Challenge challenge;
        FutureTask<Void> delivery;
        synchronized (this) {
            if (approved.isEmpty()) return Outcome.UNAVAILABLE;
            if (!approved.contains(email)) return Outcome.UNAUTHORIZED;
            if (!mail.configured()) return Outcome.UNAVAILABLE;
            Instant now = clock.instant();
            var recent = requests.computeIfAbsent(email, ignored -> new ArrayDeque<>());
            recent.removeIf(time -> !time.plusSeconds(3600).isAfter(now));
            if (recent.size() >= 6 || (!recent.isEmpty() && recent.getLast().plusSeconds(60).isAfter(now))) return Outcome.LIMITED;

            String code = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
            challenge = new Challenge(session, digest(email, code), now.plusSeconds(300));
            recent.add(now);
            pending.put(email, challenge);
            delivery = new FutureTask<>(() -> {
                mail.send(email, code);
                return null;
            });
        }

        // Wait for the provider outside the lock so other people can still sign in.
        try {
            executor.execute(delivery);
            delivery.get(20, TimeUnit.SECONDS);
            return Outcome.ACCEPTED;
        } catch (RejectedExecutionException busy) {
            log.warn("Sign-in delivery queue is full");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (TimeoutException timeout) {
            log.warn("Sign-in delivery timed out");
        } catch (ExecutionException failure) {
            // Raw exception messages can include private addresses or credentials.
            log.warn("Sign-in delivery failed ({})", failure.getCause().getClass().getSimpleName());
        }
        delivery.cancel(true);
        synchronized (this) {
            pending.remove(email, challenge);
        }
        return Outcome.DELIVERY_FAILED;
    }

    // Checking and consuming happen under one lock. Two simultaneous requests cannot use the same code.
    @Override
    public synchronized Authentication authenticate(Authentication input) {
        String email = normalize(input.getName());
        Challenge challenge = pending.get(email);
        if (challenge != null && !clock.instant().isBefore(challenge.expiry)) {
            pending.remove(email);
            challenge = null;
        }
        if (challenge != null && input.getDetails() instanceof WebAuthenticationDetails details
                && challenge.session.equals(details.getSessionId())) {
            String code = String.valueOf(input.getCredentials());
            if (code.matches("[0-9]{8}") && MessageDigest.isEqual(challenge.digest, digest(email, code))) {
                pending.remove(email);
                return UsernamePasswordAuthenticationToken.authenticated(email, null,
                        List.of(new SimpleGrantedAuthority("ROLE_INVESTIGATOR")));
            }
            if (--challenge.attempts == 0) pending.remove(email);
        }
        throw new BadCredentialsException("Invalid or expired sign-in code");
    }

    @Override
    public boolean supports(Class<?> type) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type);
    }
}

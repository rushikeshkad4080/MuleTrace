package com.muledetection.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class SignInMail {
    private static final Logger log = LoggerFactory.getLogger(SignInMail.class);
    private final JavaMailSender smtp;
    private final ObjectMapper mapper;
    private final String from;
    private final String apiKey;
    private final boolean configured;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public SignInMail(JavaMailSender smtp, ObjectMapper mapper,
                      @Value("${app.login.from}") String from,
                      @Value("${app.login.resend-key}") String apiKey,
                      @Value("${spring.mail.username}") String username,
                      @Value("${spring.mail.password}") String password) {
        this.smtp = smtp;
        this.mapper = mapper;
        this.from = from.strip();
        this.apiKey = apiKey.strip();
        // Report the setting names only. Never write addresses or credentials to the logs.
        if (this.apiKey.isBlank()) {
            if (username.isBlank()) log.warn("SMTP sign-in requires GMAIL_ADDRESS (or spring.mail.username).");
            if (password.isBlank()) log.warn("SMTP sign-in requires GMAIL_APP_PASSWORD (or spring.mail.password).");
        }
        if (this.from.isBlank() && (!this.apiKey.isBlank() || !username.isBlank())) {
            log.warn("Set MULETRACE_MAIL_FROM to a valid sender address.");
        }
        this.configured = !this.from.isBlank() && (!this.apiKey.isBlank()
                || (!username.isBlank() && !password.isBlank()));
    }

    public boolean configured() {
        return configured;
    }

    public void send(String recipient, String code) throws IOException, InterruptedException {
        String subject = "Your MuleTrace sign-in code";
        String body = "Your one-time MuleTrace code is " + code
                + ".\n\nEnter it in the browser that requested it within 5 minutes. "
                + "Never share this code. If you did not request it, ignore this email.";

        // Some hosting plans block SMTP, so they can use Resend over HTTPS instead.
        if (!apiKey.isBlank()) {
            var payload = Map.of("from", from, "to", List.of(recipient), "subject", subject, "text", body);
            var request = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload))).build();
            HttpResponse<Void> response;
            try {
                response = client.send(request, HttpResponse.BodyHandlers.discarding());
            } catch (IOException failure) {
                log.warn("Resend connection failed. Check outbound HTTPS connectivity to api.resend.com.");
                throw failure;
            }
            int status = response.statusCode();
            if (status < 200 || status >= 300) {
                // Only log our own hints. Provider error text may include a private email address.
                String hint = switch (status) {
                    case 401 -> "Check RESEND_API_KEY.";
                    case 403 -> "Check API key permissions and sender domain verification. The resend.dev test sender can only email the Resend account owner.";
                    case 400, 422 -> "Check MULETRACE_MAIL_FROM and recipient format in Resend Logs.";
                    case 429 -> "Check sending limits and quota in Resend.";
                    default -> "Check Resend API Logs and service status.";
                };
                log.warn("Resend rejected sign-in email (HTTP {}). {}", status, hint);
                throw new IOException("Mail provider rejected request");
            }
            log.info("Resend accepted sign-in email. Check Resend Emails for delivery status.");
            return;
        }
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        smtp.send(message);
    }
}

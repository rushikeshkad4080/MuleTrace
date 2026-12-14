package com.muledetection.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class SignInMail {
    private static final Logger log = LoggerFactory.getLogger(SignInMail.class);
    private final JavaMailSender smtp;
    private final String from;
    private final boolean configured;

    public SignInMail(JavaMailSender smtp, @Value("${spring.mail.username}") String username,
                      @Value("${spring.mail.password}") String password) {
        this.smtp = smtp;
        // Use the Gmail account entered at launch for both signing in to Gmail and sending the code.
        this.from = username.strip();
        this.configured = !from.isBlank() && !password.isBlank();
        if (from.isBlank()) log.warn("Set GMAIL_ADDRESS to the sender's Gmail address.");
        if (password.isBlank()) log.warn("Set GMAIL_APP_PASSWORD for the sender.");
    }

    public boolean configured() {
        return configured;
    }

    public void send(String recipient, String code) throws IOException {
        String subject = "Your MuleTrace sign-in code";
        String body = "Your one-time MuleTrace code is " + code
                + ".\n\nEnter it in the browser that requested it within 5 minutes. "
                + "Never share this code. If you did not request it, ignore this email.";

        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        smtp.send(message);
    }
}

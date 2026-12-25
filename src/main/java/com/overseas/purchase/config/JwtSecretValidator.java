package com.overseas.purchase.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Refuses unsafe JWT signing keys before the application starts serving traffic. */
@Component
public class JwtSecretValidator {

    private static final String PREVIOUS_REPOSITORY_DEFAULT =
            "overseas-purchase-system-secret-key-2024-please-change-me-64bytes-long-123456";

    private final String secret;

    public JwtSecretValidator(@Value("${jwt.secret:}") String secret) {
        this.secret = secret;
    }

    @PostConstruct
    public void validateAtStartup() {
        validate();
    }

    public void validate() {
        String candidate = secret == null ? "" : secret;
        String normalized = candidate.toLowerCase(Locale.ROOT);
        if (candidate.isEmpty()
                || !candidate.equals(candidate.trim())
                || candidate.getBytes(StandardCharsets.UTF_8).length < 64
                || PREVIOUS_REPOSITORY_DEFAULT.equals(candidate)
                || normalized.contains("change_me")
                || normalized.contains("please-change-me")) {
            throw new IllegalStateException("JWT_SECRET must be a non-placeholder random value of at least 64 UTF-8 bytes");
        }
    }
}

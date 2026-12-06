package com.example.todolist.service;

import com.example.todolist.model.TrustedBrowser;
import com.example.todolist.repository.TrustedBrowserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class TrustedBrowserService {
    public static final String COOKIE_NAME = "taigtodo_trusted_browser";
    private static final Duration TRUST_DURATION = Duration.ofDays(2);
    private static final String COOKIE_PATH = "/api/auth";

    private final TrustedBrowserRepository repository;
    private final boolean secureCookie;
    private final SecureRandom secureRandom = new SecureRandom();

    public TrustedBrowserService(
            TrustedBrowserRepository repository,
            @Value("${app.auth.trusted-browser-cookie-secure:false}") boolean secureCookie) {
        this.repository = repository;
        this.secureCookie = secureCookie;
    }

    public boolean isTrusted(String rawToken, String username, String tenantId) {
        if (rawToken == null || rawToken.isBlank()) {
            return false;
        }
        return repository.findByTokenHashAndUsernameAndTenantId(hash(rawToken), username, tenantId)
                .map(browser -> browser.getExpiresAt() != null && browser.getExpiresAt().isAfter(Instant.now()))
                .orElse(false);
    }

    public String createTrustedBrowserToken(String username, String tenantId) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        Instant now = Instant.now();
        TrustedBrowser browser = new TrustedBrowser();
        browser.setUsername(username);
        browser.setTenantId(tenantId);
        browser.setTokenHash(hash(rawToken));
        browser.setCreatedAt(now);
        browser.setExpiresAt(now.plus(TRUST_DURATION));
        repository.save(browser);

        return rawToken;
    }

    public ResponseCookie createCookie(String rawToken) {
        return cookie(rawToken).maxAge(TRUST_DURATION).build();
    }

    public ResponseCookie expireCookie() {
        return cookie("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder cookie(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path(COOKIE_PATH);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}

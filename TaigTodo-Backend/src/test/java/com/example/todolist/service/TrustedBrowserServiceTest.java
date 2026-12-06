package com.example.todolist.service;

import com.example.todolist.model.TrustedBrowser;
import com.example.todolist.repository.TrustedBrowserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrustedBrowserServiceTest {
    @Mock private TrustedBrowserRepository repository;

    private TrustedBrowserService service;

    @BeforeEach
    void setUp() {
        service = new TrustedBrowserService(repository, true);
    }

    @Test
    void storesOnlyAHashAndExpiresTheTrustedBrowserAfterTwoDays() throws Exception {
        when(repository.save(any(TrustedBrowser.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Instant beforeIssue = Instant.now();

        String rawToken = service.createTrustedBrowserToken("member", "tenant");

        Instant afterIssue = Instant.now();
        ArgumentCaptor<TrustedBrowser> browserCaptor = ArgumentCaptor.forClass(TrustedBrowser.class);
        verify(repository).save(browserCaptor.capture());
        TrustedBrowser browser = browserCaptor.getValue();
        String expectedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8)));

        assertNotEquals(rawToken, browser.getTokenHash());
        assertEquals(expectedHash, browser.getTokenHash());
        assertEquals("member", browser.getUsername());
        assertEquals("tenant", browser.getTenantId());
        assertFalse(browser.getExpiresAt().isBefore(beforeIssue.plus(Duration.ofDays(2))));
        assertFalse(browser.getExpiresAt().isAfter(afterIssue.plus(Duration.ofDays(2))));
    }

    @Test
    void trustsOnlyAnUnexpiredTokenForTheMatchingUserAndTenant() {
        String rawToken = "opaque-browser-token";
        TrustedBrowser browser = new TrustedBrowser();
        browser.setExpiresAt(Instant.now().plus(Duration.ofHours(1)));
        when(repository.findByTokenHashAndUsernameAndTenantId(
                anyString(), eq("member"), eq("tenant"))).thenReturn(Optional.of(browser));

        assertTrue(service.isTrusted(rawToken, "member", "tenant"));

        browser.setExpiresAt(Instant.now().minusSeconds(1));
        assertFalse(service.isTrusted(rawToken, "member", "tenant"));
        assertFalse(service.isTrusted(" ", "member", "tenant"));
        verify(repository, times(2)).findByTokenHashAndUsernameAndTenantId(
                anyString(), eq("member"), eq("tenant"));
    }

    @Test
    void createsHttpOnlySecureCookieWithTwoDayLifetime() {
        var cookie = service.createCookie("opaque-token");

        assertEquals(TrustedBrowserService.COOKIE_NAME, cookie.getName());
        assertEquals("/api/auth", cookie.getPath());
        assertEquals(Duration.ofDays(2), cookie.getMaxAge());
        assertTrue(cookie.isHttpOnly());
        assertTrue(cookie.isSecure());
        assertEquals("Lax", cookie.getSameSite());
        assertTrue(service.expireCookie().getMaxAge().isZero());
    }
}

package com.example.todolist.config;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FrontendOriginResolverTest {
    @Test
    void usesAnAllowedOriginHeader() {
        FrontendOriginResolver resolver = resolver();
        HttpServletRequest request = request("https://app.example.test", null);

        assertEquals("https://app.example.test", resolver.resolve(request));
    }

    @Test
    void derivesOriginFromAnAllowedRefererAndDropsItsPath() {
        FrontendOriginResolver resolver = resolver();
        HttpServletRequest request = request(
                null, "https://app.example.test/account/recovery?source=login");

        assertEquals("https://app.example.test", resolver.resolve(request));
    }

    @Test
    void rejectsAnUntrustedOriginInsteadOfUsingTheFallback() {
        FrontendOriginResolver resolver = resolver();
        HttpServletRequest request = request("https://attacker.example", null);

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(request));
    }

    @Test
    void usesConfiguredFrontendWhenNoBrowserOriginIsAvailable() {
        FrontendOriginResolver resolver = resolver();
        assertEquals("https://default.example.test", resolver.resolve(request(null, null)));
    }

    @Test
    void requiresTheFallbackOriginToBePartOfCorsAllowlist() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of("https://app.example.test"));

        assertThrows(IllegalStateException.class,
                () -> new FrontendOriginResolver(properties, "https://default.example.test"));
    }

    private HttpServletRequest request(String origin, String referer) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Origin")).thenReturn(origin);
        when(request.getHeader("Referer")).thenReturn(referer);
        return request;
    }

    private CorsProperties corsProperties() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of("https://app.example.test", "https://default.example.test"));
        return properties;
    }

    private FrontendOriginResolver resolver() {
        return new FrontendOriginResolver(corsProperties(), "https://default.example.test");
    }
}

package com.example.todolist.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.HashSet;
import java.util.Set;

@Component
public class FrontendOriginResolver {
    private final Set<String> allowedOrigins;
    private final String defaultOrigin;

    public FrontendOriginResolver(
            CorsProperties corsProperties,
            @Value("${app.frontend-url}") String defaultFrontendUrl) {
        this.allowedOrigins = new HashSet<>(SecurityConfig.allowedOrigins(corsProperties));
        this.defaultOrigin = SecurityConfig.normalizeOrigin(defaultFrontendUrl);
        if (!allowedOrigins.contains(defaultOrigin)) {
            throw new IllegalStateException(
                    "APP_FRONTEND_URL must also be included in the configured CORS origins.");
        }
    }

    public String resolve(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            String trustedOrigin = normalizeCandidate(origin, false);
            if (!allowedOrigins.contains(trustedOrigin)) {
                throw new IllegalArgumentException("The request origin is not an allowed TaigTodo frontend.");
            }
            return trustedOrigin;
        }

        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            String trustedOrigin = normalizeCandidate(referer, true);
            if (allowedOrigins.contains(trustedOrigin)) return trustedOrigin;
            throw new IllegalArgumentException("The request referrer is not an allowed TaigTodo frontend.");
        }

        return defaultOrigin;
    }

    private String normalizeCandidate(String value, boolean allowPath) {
        URI uri;
        try {
            uri = URI.create(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("The request frontend URL is invalid.", ex);
        }
        if (uri.getScheme() == null || uri.getHost() == null || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null && !allowPath
                || uri.getRawFragment() != null && !allowPath) {
            throw new IllegalArgumentException("The request frontend URL is invalid.");
        }
        String origin = uri.getScheme() + "://" + uri.getRawAuthority();
        try {
            return SecurityConfig.normalizeOrigin(origin);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("The request frontend URL is invalid.", ex);
        }
    }
}

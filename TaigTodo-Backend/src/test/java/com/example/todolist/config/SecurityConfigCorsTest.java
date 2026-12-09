package com.example.todolist.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityConfigCorsTest {

    @Test
    void bindsAllCorsSettingsFromConfiguration() {
        CorsProperties properties = new Binder(new MapConfigurationPropertySource(Map.of(
                "app.cors.allowed-origins", "https://web.example.test,https://admin.example.test",
                "app.cors.local-origins", "http://localhost:4200,http://127.0.0.1:4200",
                "app.cors.local-allowed", "true",
                "app.cors.allowed-methods", "GET,POST,OPTIONS",
                "app.cors.allowed-headers", "Authorization,Content-Type",
                "app.cors.exposed-headers", "Authorization,X-Request-Id",
                "app.cors.allow-credentials", "false",
                "app.cors.max-age-seconds", "120"
        ))).bind("app.cors", CorsProperties.class).get();

        assertEquals(List.of("https://web.example.test", "https://admin.example.test"),
                properties.getAllowedOrigins());
        assertEquals(List.of("http://localhost:4200", "http://127.0.0.1:4200"),
                properties.getLocalOrigins());
        assertTrue(properties.isLocalAllowed());
        assertEquals(List.of("GET", "POST", "OPTIONS"), properties.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type"), properties.getAllowedHeaders());
        assertEquals(List.of("Authorization", "X-Request-Id"), properties.getExposedHeaders());
        assertFalse(properties.isAllowCredentials());
        assertEquals(120L, properties.getMaxAgeSeconds());
    }

    @Test
    void everyProfileLoadsItsOwnEnvironmentFileAndDefinesCors() throws IOException {
        PropertySource<?> shared = loadYaml("application.yml");
        assertNull(shared.getProperty("spring.config.import"));
        assertNull(shared.getProperty("app.cors.allowed-origins"));

        Map<String, String> localApprovalDefaults = Map.of(
                "dev", "${APP_LOCAL_ALLOWED:true}",
                "test", "${APP_LOCAL_ALLOWED:true}",
                "uat", "${APP_LOCAL_ACCESS_APPROVED:false}",
                "prod", "${APP_LOCAL_ACCESS_APPROVED:false}");
        for (Map.Entry<String, String> profile : localApprovalDefaults.entrySet()) {
            String profileName = profile.getKey();
            PropertySource<?> properties = loadYaml("application-" + profileName + ".yml");
            String expectedAllowedOrigins = profileName.equals("uat") || profileName.equals("prod")
                    ? "${APP_CORS_ALLOWED_ORIGINS:${APP_FRONTEND_URL:}}"
                    : "${APP_CORS_ALLOWED_ORIGINS:}";

            assertEquals("optional:file:.env." + profileName + "[.properties]",
                    properties.getProperty("spring.config.import"), profileName);
            assertEquals(expectedAllowedOrigins, properties.getProperty("app.cors.allowed-origins"), profileName);
            assertEquals(profile.getValue(), properties.getProperty("app.cors.local-allowed"), profileName);
            assertEquals("${APP_CORS_LOCAL_ORIGINS:http://localhost:4200,http://127.0.0.1:4200}",
                    properties.getProperty("app.cors.local-origins"), profileName);
            assertEquals("${APP_CORS_ALLOWED_METHODS:GET,POST,PUT,PATCH,DELETE,OPTIONS}",
                    properties.getProperty("app.cors.allowed-methods"), profileName);
            assertEquals("${APP_CORS_ALLOWED_HEADERS:Authorization,Content-Type,Accept,Origin,X-Requested-With}",
                    properties.getProperty("app.cors.allowed-headers"), profileName);
            assertEquals("${APP_CORS_EXPOSED_HEADERS:Authorization}",
                    properties.getProperty("app.cors.exposed-headers"), profileName);
            assertEquals("${APP_CORS_ALLOW_CREDENTIALS:true}",
                    properties.getProperty("app.cors.allow-credentials"), profileName);
            assertEquals("${APP_CORS_MAX_AGE_SECONDS:3600}",
                    properties.getProperty("app.cors.max-age-seconds"), profileName);
        }
    }

    @Test
    void allowsConfiguredFrontendOriginAndIgnoresItsPath() {
        String frontendOrigin = "https://frontend.example.test";
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of(frontendOrigin + "/"));

        CorsConfigurationSource source = new SecurityConfig()
                .corsConfigurationSource(properties);
        CorsConfiguration configuration = source.getCorsConfiguration(
                new MockHttpServletRequest("OPTIONS", "/api/auth/login"));

        assertEquals(frontendOrigin, configuration.checkOrigin(frontendOrigin));
    }

    @Test
    void appliesConfiguredMethodsHeadersCredentialsAndMaxAge() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of("https://frontend.example.test"));
        properties.setAllowedMethods(List.of("GET", "OPTIONS"));
        properties.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        properties.setExposedHeaders(List.of("X-Request-Id"));
        properties.setAllowCredentials(false);
        properties.setMaxAgeSeconds(120);

        CorsConfiguration configuration = new SecurityConfig()
                .corsConfigurationSource(properties)
                .getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/resource"));

        assertEquals(List.of("GET", "OPTIONS"), configuration.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type"), configuration.getAllowedHeaders());
        assertEquals(List.of("X-Request-Id"), configuration.getExposedHeaders());
        assertFalse(configuration.getAllowCredentials());
        assertEquals(120L, configuration.getMaxAge());
    }

    @Test
    void localOriginsAreOnlyAddedWhenExplicitlyAllowed() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of("https://frontend.example.test", "http://localhost:4200"));
        properties.setLocalOrigins(List.of("http://localhost:4200", "http://127.0.0.1:4200"));

        CorsConfigurationSource source = new SecurityConfig()
                .corsConfigurationSource(properties);
        CorsConfiguration configuration = source.getCorsConfiguration(
                new MockHttpServletRequest("OPTIONS", "/api/auth/login"));

        assertEquals("https://frontend.example.test", configuration.checkOrigin("https://frontend.example.test"));
        assertNull(configuration.checkOrigin("http://localhost:4200"));

        properties.setLocalAllowed(true);
        configuration = new SecurityConfig()
                .corsConfigurationSource(properties)
                .getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/auth/login"));

        assertEquals("http://localhost:4200", configuration.checkOrigin("http://localhost:4200"));
        assertNull(configuration.checkOrigin("http://localhost:4201"));
    }

    @Test
    void rejectsWildcardOrigins() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of("*"));

        assertThrows(IllegalArgumentException.class,
                () -> new SecurityConfig().corsConfigurationSource(properties));
    }

    @Test
    void rejectsCorsConfigurationWithNoOrigins() {
        assertThrows(IllegalStateException.class,
                () -> new SecurityConfig().corsConfigurationSource(new CorsProperties()));
    }

    private PropertySource<?> loadYaml(String fileName) throws IOException {
        return new YamlPropertySourceLoader()
                .load(fileName, new ClassPathResource(fileName))
                .get(0);
    }
}

package com.example.todolist.config;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@Profile("prod")
@ConditionalOnProperty(name = "app.production.validation", havingValue = "true")
public class ProductionConfigurationValidator {
    private final Environment environment;

    public ProductionConfigurationValidator(Environment environment) {
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validate() {
        require("APP_FRONTEND_URL", "app.frontend-url");
        String frontendUrl = environment.getProperty("app.frontend-url");
        if (!StringUtils.hasText(frontendUrl)
                || frontendUrl.startsWith("http://localhost")
                || frontendUrl.startsWith("http://127.0.0.1")) {
            throw new IllegalStateException(
                    "APP_FRONTEND_URL must be a public HTTPS/frontend URL in production");
        }
        require("DB_URL", "spring.datasource.url");
        require("JWT_SECRET", "jwt.secret");
        require("SMTP_HOST", "spring.mail.host");
        require("SMTP_USER", "spring.mail.username");
        require("SMTP_PASSWORD", "spring.mail.password");
        require("SMTP_FROM", "app.mail-from");
    }

    private void require(String environmentName, String propertyName) {
        String value = environment.getProperty(propertyName);
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(
                    "Missing mandatory production configuration: " + environmentName);
        }
    }
}

package com.example.todolist.config;

import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Conditional;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import javax.sql.DataSource;

@Configuration
@Conditional(RelationalDatabaseCondition.class)
@EnableJpaAuditing
@EnableJpaRepositories(basePackages = "com.example.todolist.repository")
public class JpaPersistenceConfiguration {
    @Bean
    public DataSource dataSource(
            org.springframework.core.env.Environment environment) {
        String databaseType = environment.getRequiredProperty("app.database.type");
        String url = environment.getProperty("spring.datasource.url", "");
        if (url.isBlank()) {
            throw new IllegalStateException("DB_URL is required for PostgreSQL and MySQL.");
        }

        String username = environment.getProperty("spring.datasource.username", "");
        String password = environment.getProperty("spring.datasource.password", "");
        if (environment.getProperty("app.database.auto-create", Boolean.class, true)) {
            RelationalDatabaseBootstrapper.ensureDatabaseExists(databaseType, url, username, password);
        }

        String defaultDriver = switch (databaseType.toLowerCase()) {
            case "postgresql" -> "org.postgresql.Driver";
            case "mysql" -> "com.mysql.cj.jdbc.Driver";
            default -> throw new IllegalStateException("Unsupported relational database: " + databaseType);
        };
        String driver = environment.getProperty("spring.datasource.driver-class-name");
        if (driver == null || driver.isBlank()) {
            driver = defaultDriver;
        }
        return DataSourceBuilder.create()
                .driverClassName(driver)
                .url(url)
                .username(username)
                .password(password)
                .build();
    }
}

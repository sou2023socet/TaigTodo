package com.example.todolist.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

final class RelationalDatabaseBootstrapper {
    private static final Logger LOGGER = LoggerFactory.getLogger(RelationalDatabaseBootstrapper.class);

    private RelationalDatabaseBootstrapper() {
    }

    static void ensureDatabaseExists(String databaseType, String jdbcUrl, String username, String password) {
        ensureDatabaseExists(databaseType, jdbcUrl, username, password, DriverManager::getConnection);
    }

    static void ensureDatabaseExists(
            String databaseType,
            String jdbcUrl,
            String username,
            String password,
            ConnectionProvider connectionProvider) {
        String type = normalizeDatabaseType(databaseType);
        DatabaseAddress address = parseAddress(type, jdbcUrl);

        try (Connection ignored = connectionProvider.getConnection(jdbcUrl, username, password)) {
            return;
        } catch (SQLException exception) {
            if (!isMissingDatabase(type, exception)) {
                throw new IllegalStateException(
                        "Could not connect to the configured " + type + " database. Verify DB_URL and credentials.",
                        exception);
            }
        }

        try (Connection connection = connectionProvider.getConnection(
                     address.maintenanceUrl(), username, password);
             Statement statement = connection.createStatement()) {
            statement.execute(createDatabaseSql(type, address.databaseName()));
        } catch (SQLException exception) {
            if (!isDatabaseAlreadyCreated(type, exception)) {
                throw new IllegalStateException(
                        "The configured " + type + " database is missing and could not be created. "
                                + "The database user must have CREATE DATABASE permission.",
                        exception);
            }
        }

        try (Connection ignored = connectionProvider.getConnection(jdbcUrl, username, password)) {
            LOGGER.info("Created missing {} database '{}'.", type, address.databaseName());
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "The " + type + " database was created but could not be opened. Verify its URL and permissions.",
                    exception);
        }
    }

    static String maintenanceUrl(String databaseType, String jdbcUrl) {
        return parseAddress(normalizeDatabaseType(databaseType), jdbcUrl).maintenanceUrl();
    }

    static String createDatabaseSql(String databaseType, String databaseName) {
        String type = normalizeDatabaseType(databaseType);
        if (databaseName == null || databaseName.isBlank()) {
            throw new IllegalArgumentException("Database name must not be blank.");
        }

        return switch (type) {
            case "postgresql" -> "CREATE DATABASE \"" + databaseName.replace("\"", "\"\"") + "\"";
            case "mysql" -> "CREATE DATABASE IF NOT EXISTS `" + databaseName.replace("`", "``") + "`";
            default -> throw new IllegalArgumentException("Unsupported relational database: " + databaseType);
        };
    }

    static boolean isMissingDatabase(String databaseType, SQLException exception) {
        String type = normalizeDatabaseType(databaseType);
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if ("postgresql".equals(type) && "3D000".equals(current.getSQLState())) {
                return true;
            }
            if ("mysql".equals(type) && current.getErrorCode() == 1049) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDatabaseAlreadyCreated(String databaseType, SQLException exception) {
        if (!"postgresql".equals(databaseType)) {
            return false;
        }
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if ("42P04".equals(current.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeDatabaseType(String databaseType) {
        String type = databaseType == null ? "" : databaseType.toLowerCase(Locale.ROOT);
        if (!"postgresql".equals(type) && !"mysql".equals(type)) {
            throw new IllegalArgumentException("Unsupported relational database: " + databaseType);
        }
        return type;
    }

    private static DatabaseAddress parseAddress(String databaseType, String jdbcUrl) {
        URI uri;
        try {
            if (jdbcUrl == null || !jdbcUrl.regionMatches(true, 0, "jdbc:", 0, 5)) {
                throw new IllegalArgumentException("DB_URL must be a JDBC URL.");
            }
            uri = URI.create(jdbcUrl.substring(5));
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("DB_URL is not a valid JDBC URL for " + databaseType + ".", exception);
        }

        if (!databaseType.equalsIgnoreCase(uri.getScheme()) || uri.getRawAuthority() == null) {
            throw new IllegalStateException("DB_URL must use the " + databaseType + " JDBC driver.");
        }

        String rawPath = uri.getRawPath();
        if (rawPath == null || rawPath.length() < 2 || rawPath.substring(1).contains("/")) {
            throw new IllegalStateException("DB_URL must include a single database name.");
        }

        String rawDatabaseName = rawPath.substring(1);
        String databaseName;
        try {
            databaseName = URLDecoder.decode(rawDatabaseName.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("DB_URL contains an invalid encoded database name.", exception);
        }

        if (databaseName.isBlank()) {
            throw new IllegalStateException("DB_URL must include a database name.");
        }

        String maintenanceDatabase = "postgresql".equals(databaseType) ? "/postgres" : "";
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        String maintenanceUrl = "jdbc:" + uri.getScheme() + "://" + uri.getRawAuthority()
                + maintenanceDatabase + query;
        return new DatabaseAddress(databaseName, maintenanceUrl);
    }

    private record DatabaseAddress(String databaseName, String maintenanceUrl) {
    }

    @FunctionalInterface
    interface ConnectionProvider {
        Connection getConnection(String url, String username, String password) throws SQLException;
    }
}

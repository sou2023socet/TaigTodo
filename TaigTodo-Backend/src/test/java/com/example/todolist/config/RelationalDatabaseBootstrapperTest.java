package com.example.todolist.config;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RelationalDatabaseBootstrapperTest {
    @Test
    void buildsPostgresqlMaintenanceUrlAndPreservesQueryOptions() {
        assertThat(RelationalDatabaseBootstrapper.maintenanceUrl(
                "postgresql",
                "jdbc:postgresql://localhost:27018/taigtodo?sslmode=disable"))
                .isEqualTo("jdbc:postgresql://localhost:27018/postgres?sslmode=disable");
    }

    @Test
    void buildsMysqlMaintenanceUrlWithoutSelectingTheMissingDatabase() {
        assertThat(RelationalDatabaseBootstrapper.maintenanceUrl(
                "mysql",
                "jdbc:mysql://localhost:3306/taigtodo?serverTimezone=UTC"))
                .isEqualTo("jdbc:mysql://localhost:3306?serverTimezone=UTC");
    }

    @Test
    void quotesDatabaseIdentifiersForEachEngine() {
        assertThat(RelationalDatabaseBootstrapper.createDatabaseSql("postgresql", "todo\"data"))
                .isEqualTo("CREATE DATABASE \"todo\"\"data\"");
        assertThat(RelationalDatabaseBootstrapper.createDatabaseSql("mysql", "todo`data"))
                .isEqualTo("CREATE DATABASE IF NOT EXISTS `todo``data`");
    }

    @Test
    void recognizesOnlyMissingDatabaseErrors() {
        assertThat(RelationalDatabaseBootstrapper.isMissingDatabase(
                "postgresql", new SQLException("missing", "3D000")))
                .isTrue();
        assertThat(RelationalDatabaseBootstrapper.isMissingDatabase(
                "postgresql", new SQLException("auth", "28P01")))
                .isFalse();
        assertThat(RelationalDatabaseBootstrapper.isMissingDatabase(
                "mysql", new SQLException("missing", "42000", 1049)))
                .isTrue();
        assertThat(RelationalDatabaseBootstrapper.isMissingDatabase(
                "mysql", new SQLException("auth", "28000", 1045)))
                .isFalse();
    }

    @Test
    void createsMissingPostgresqlDatabaseAndVerifiesItCanBeOpened() throws SQLException {
        String jdbcUrl = "jdbc:postgresql://localhost:27018/taigtodo";
        Connection maintenanceConnection = mock(Connection.class);
        Connection reopenedConnection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        when(maintenanceConnection.createStatement()).thenReturn(statement);
        List<String> connectionUrls = new ArrayList<>();

        RelationalDatabaseBootstrapper.ConnectionProvider connectionProvider = (url, username, password) -> {
            connectionUrls.add(url);
            return switch (connectionUrls.size()) {
                case 1 -> throw new SQLException("missing database", "3D000");
                case 2 -> maintenanceConnection;
                default -> reopenedConnection;
            };
        };

        RelationalDatabaseBootstrapper.ensureDatabaseExists(
                "postgresql", jdbcUrl, "todo-user", "secret", connectionProvider);

        assertThat(connectionUrls).containsExactly(
                jdbcUrl,
                "jdbc:postgresql://localhost:27018/postgres",
                jdbcUrl);
        verify(statement).execute("CREATE DATABASE \"taigtodo\"");
    }
}

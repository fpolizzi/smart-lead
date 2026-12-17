package com.fpolizzi.smartlead.repository;

import org.flywaydb.core.Flyway;
import java.sql.Connection;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the baseline path of the prod profile: a database that already has the tables (created by hand, so
 * without Flyway history) must be marked as baseline version 1 and then receive the later migrations.
 * Runs Flyway directly with the same settings as application-prod.properties; no Spring context is needed.
 */
@Testcontainers(disabledWithoutDocker = true)
class FlywayBaselineTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Test
    void handMadeSchemaIsBaselinedAndLaterMigrationsStillRun() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        // Simulate a hand-made database: the V1 tables exist, but there is no flyway_schema_history table.
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V1__init.sql"));
        }

        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .baselineOnMigrate(true)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        // V1 is recorded as the baseline (not executed), and the later migrations run on top of it.
        var history = jdbc.queryForList(
                "SELECT version, type, success FROM flyway_schema_history ORDER BY installed_rank");
        assertThat(history).hasSize(4);
        assertThat(history.get(0)).containsEntry("version", "1").containsEntry("type", "BASELINE");
        assertThat(history.get(1)).containsEntry("version", "2").containsEntry("success", true);
        assertThat(history.get(2)).containsEntry("version", "3").containsEntry("success", true);
        assertThat(history.get(3)).containsEntry("version", "4").containsEntry("success", true);

        Integer createdAtIndexes = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE indexname IN ('comment_created_at_idx', 'ticket_created_at_idx')",
                Integer.class);
        assertThat(createdAtIndexes).isEqualTo(2);
    }
}

package com.fpolizzi.smartlead.repository;

import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the prod profile against a real PostgreSQL 18 container. Proves that Flyway's V1 migration applies and
 * that Hibernate's ddl-auto=validate accepts the schema (the context fails to start otherwise).
 * Skipped automatically when Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("prod")
class PostgresMigrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    @Container
    static final PostgreSQLContainer TEST_POSTGRES = new PostgreSQLContainer("postgres:18");

    /** The prod profile reads its connection from these placeholders; point them at the container. */
    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", POSTGRES::getJdbcUrl);
        registry.add("DB_USERNAME", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("DEMO_DB_URL", TEST_POSTGRES::getJdbcUrl);
        registry.add("DEMO_DB_USERNAME", TEST_POSTGRES::getUsername);
        registry.add("DEMO_DB_PASSWORD", TEST_POSTGRES::getPassword);
        registry.add("APP_ADMIN_USERNAME", () -> "admin");
        registry.add("APP_ADMIN_PASSWORD", () -> "migration-test-password");
    }

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayCreatesSchemaAndEntitiesPersist() {
        Comment comment = commentRepository.save(new Comment("jane@example.com", "Hello, I need help"));
        Ticket ticket = ticketRepository.save(
                new Ticket("Login broken", LeadType.SUPPORT, Category.BUG, Priority.HIGH, "Cannot log in", comment));

        assertThat(ticket.getId()).isNotNull();
        assertThat(ticketRepository.findById(ticket.getId())).isPresent();

        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE", Integer.class);
        assertThat(appliedMigrations).isEqualTo(3);
    }

    @Test
    void testDatabaseIsMigratedAndSeededButProductionIsNot() {
        JdbcTemplate testDatabase = new JdbcTemplate(new DriverManagerDataSource(
                TEST_POSTGRES.getJdbcUrl(), TEST_POSTGRES.getUsername(), TEST_POSTGRES.getPassword()));

        assertThat(testDatabase.queryForObject("SELECT COUNT(*) FROM comment", Integer.class)).isEqualTo(100);
        assertThat(testDatabase.queryForList(
                "SELECT priority || ' ' || COUNT(*) FROM ticket GROUP BY priority ORDER BY priority", String.class))
                .containsExactly("HIGH 25", "LOW 25", "MEDIUM 25");
        // Every seeded sender uses the reserved .example domain.
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM comment WHERE sender_email LIKE '%.example'", Integer.class)).isZero();
    }

    /**
     * Hibernate's ddl-auto=validate does not check constraints, lengths or indexes, so they are asserted here.
     * A hand-made database that skips these is caught by the query in README, "Verifying a hand-made schema".
     */
    @Test
    void migrationCreatesConstraintsAndIndexesHibernateDoesNotValidate() {
        Integer checkConstraints = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint WHERE conrelid = 'ticket'::regclass AND contype = 'c'", Integer.class);
        Integer uniqueConstraints = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint WHERE conrelid = 'ticket'::regclass AND contype = 'u'", Integer.class);
        Integer createdAtIndexes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_indexes WHERE indexname IN ('comment_created_at_idx', 'ticket_created_at_idx')",
                Integer.class);

        assertThat(checkConstraints).isEqualTo(3);   // lead_type, category, priority
        assertThat(uniqueConstraints).isEqualTo(1);  // comment_id
        assertThat(createdAtIndexes).isEqualTo(2);
    }
}

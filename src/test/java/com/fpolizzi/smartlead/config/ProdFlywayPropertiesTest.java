package com.fpolizzi.smartlead.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** Guards the prod Flyway settings that the baseline and migration-user behaviour depend on. */
class ProdFlywayPropertiesTest {

    private static Properties prodProperties() throws IOException {
        return PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-prod.properties"));
    }

    @Test
    void baselinesHandMadeDatabases() throws IOException {
        assertThat(prodProperties().getProperty("spring.flyway.baseline-on-migrate")).isEqualTo("true");
    }

    @Test
    void migrationUserFallsBackToApplicationUser() throws IOException {
        Properties properties = prodProperties();

        assertThat(properties.getProperty("spring.flyway.user"))
                .isEqualTo("${DB_MIGRATION_USERNAME:${DB_USERNAME}}");
        assertThat(properties.getProperty("spring.flyway.password"))
                .isEqualTo("${DB_MIGRATION_PASSWORD:${DB_PASSWORD}}");
    }

    @Test
    void migrationsCanBeSwitchedOffPerInstance() throws IOException {
        assertThat(prodProperties().getProperty("spring.flyway.enabled")).isEqualTo("${DB_MIGRATE_ON_STARTUP:true}");
    }
}

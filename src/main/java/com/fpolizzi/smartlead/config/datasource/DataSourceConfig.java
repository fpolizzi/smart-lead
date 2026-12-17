package com.fpolizzi.smartlead.config.datasource;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.flyway.autoconfigure.FlywayDataSource;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import javax.sql.DataSource;
import java.util.Map;

/** The primary database, the demo database, and the routing data source that the application actually uses. */
@Configuration
@EnableConfigurationProperties(DemoDataSourceProperties.class)
public class DataSourceConfig {

    @Bean
    @FlywayDataSource
    @ConfigurationProperties("spring.datasource.hikari")
    HikariDataSource primaryDataSource(DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    HikariDataSource demoDataSource(DemoDataSourceProperties properties) {
        HikariDataSource dataSource = DataSourceBuilder.create()
                .type(HikariDataSource.class)
                .url(properties.url())
                .username(properties.username())
                .password(properties.password())
                .build();
        dataSource.setMaximumPoolSize(5);
        return dataSource;
    }

    @Bean
    @Primary
    DataSource dataSource(@Qualifier("primaryDataSource") DataSource primary,
                          @Qualifier("demoDataSource") DataSource demo) {
        RoutingDataSource routing = new RoutingDataSource();
        routing.setTargetDataSources(Map.of(
                RoutingDataSource.Target.PRIMARY, primary,
                RoutingDataSource.Target.DEMO, demo));
        routing.setDefaultTargetDataSource(primary);
        return routing;
    }

    /** Migrates the primary database as configured, then the demo database, which also gets the fake data. */
    @Bean
    FlywayMigrationStrategy migrateBothDatabases(DemoDataSourceProperties demo) {
        return primary -> {
            primary.migrate();
            Flyway.configure(primary.getConfiguration().getClassLoader())
                    .configuration(primary.getConfiguration())
                    .dataSource(demo.url(), demo.effectiveMigrationUsername(), demo.effectiveMigrationPassword())
                    .locations("classpath:db/migration", "classpath:db/demo")
                    .load()
                    .migrate();
        };
    }
}

package com.fpolizzi.smartlead.config.datasource;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Connection settings of the demo database. The migration user falls back to the application user. */
@ConfigurationProperties("app.demo-datasource")
public record DemoDataSourceProperties(String url, String username, String password,
                                       String migrationUsername, String migrationPassword) {

    String effectiveMigrationUsername() {
        return StringUtils.hasText(migrationUsername) ? migrationUsername : username;
    }

    String effectiveMigrationPassword() {
        return StringUtils.hasText(migrationUsername) ? migrationPassword : password;
    }
}

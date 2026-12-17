package com.fpolizzi.smartlead.config;

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

import java.util.List;

/**
 * Fails startup with a readable message when a prod-profile setting is missing. Without this check the
 * datasource error is cryptic (for example "'url' must start with jdbc") because the ${DB_URL} placeholder
 * is not reported as unresolved. Runs before any bean is created, so no database connection is attempted.
 */
public class RequiredProdSettingsCheck implements ApplicationListener<ApplicationEnvironmentPreparedEvent> {

    static final List<String> REQUIRED_IN_PROD = List.of("DB_URL", "DB_USERNAME", "DB_PASSWORD",
            "DEMO_DB_URL", "DEMO_DB_USERNAME", "DEMO_DB_PASSWORD");

    @Override
    public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
        check(event.getEnvironment());
    }

    static void check(ConfigurableEnvironment environment) {
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        List<String> missing = REQUIRED_IN_PROD.stream()
                .filter(key -> {
                    String value = environment.getProperty(key);
                    return value == null || value.isBlank();
                })
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Missing required setting(s) for the prod profile: "
                    + String.join(", ", missing)
                    + ". Set them as environment variables or in the git-ignored .env file.");
        }
        if (environment.getProperty("DEMO_DB_URL").trim().equalsIgnoreCase(environment.getProperty("DB_URL").trim())) {
            throw new IllegalStateException("DEMO_DB_URL must point to a different database than DB_URL: "
                    + "demo accounts change and delete whatever is in it.");
        }
    }
}

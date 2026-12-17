package com.fpolizzi.smartlead.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequiredProdSettingsCheckTest {

    private static MockEnvironment prodWith(String... keyValuePairs) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        for (int i = 0; i < keyValuePairs.length; i += 2) {
            environment.setProperty(keyValuePairs[i], keyValuePairs[i + 1]);
        }
        return environment;
    }

    @Test
    void passesWhenAllProdSettingsArePresent() {
        MockEnvironment environment = prodWith(
                "DB_URL", "jdbc:postgresql://localhost:5432/smartlead",
                "DB_USERNAME", "smartlead",
                "DB_PASSWORD", "secret",
                "DEMO_DB_URL", "jdbc:postgresql://localhost:5432/smartlead_demo",
                "DEMO_DB_USERNAME", "smartlead",
                "DEMO_DB_PASSWORD", "secret");

        assertThatCode(() -> RequiredProdSettingsCheck.check(environment)).doesNotThrowAnyException();
    }

    @Test
    void namesEveryMissingSettingWithoutRevealingValues() {
        MockEnvironment environment = prodWith("DB_USERNAME", "smartlead");

        assertThatThrownBy(() -> RequiredProdSettingsCheck.check(environment))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_URL")
                .hasMessageContaining("DB_PASSWORD")
                .hasMessageNotContaining("smartlead");
    }

    @Test
    void blankValueCountsAsMissing() {
        MockEnvironment environment = prodWith(
                "DB_URL", "   ",
                "DB_USERNAME", "smartlead",
                "DB_PASSWORD", "secret");

        assertThatThrownBy(() -> RequiredProdSettingsCheck.check(environment))
                .hasMessageContaining("DB_URL");
    }

    @Test
    void refusesDemoDatabaseThatIsTheProductionDatabase() {
        MockEnvironment environment = prodWith(
                "DB_URL", "jdbc:postgresql://localhost:5432/smartlead",
                "DB_USERNAME", "smartlead",
                "DB_PASSWORD", "secret",
                "DEMO_DB_URL", "jdbc:postgresql://localhost:5432/smartlead",
                "DEMO_DB_USERNAME", "smartlead",
                "DEMO_DB_PASSWORD", "secret");

        assertThatThrownBy(() -> RequiredProdSettingsCheck.check(environment))
                .hasMessageContaining("DEMO_DB_URL must point to a different database");
    }

    @Test
    void doesNotCheckOtherProfiles() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        assertThatCode(() -> RequiredProdSettingsCheck.check(environment)).doesNotThrowAnyException();
    }
}

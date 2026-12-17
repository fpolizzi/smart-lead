package com.fpolizzi.smartlead.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Accounts to create at startup. Prod configures only the admin; dev configures all three. */
@ConfigurationProperties("app.bootstrap")
public record BootstrapProperties(Account admin, Account user, Account demo) {

    public record Account(String username, String password) {
        boolean isComplete() {
            return StringUtils.hasText(username) && StringUtils.hasText(password);
        }
    }
}

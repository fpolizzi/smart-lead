package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import com.fpolizzi.smartlead.service.UserAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** Creates the first administrator, so there is someone who can log in and add the other accounts. */
@Component
@EnableConfigurationProperties(BootstrapProperties.class)
public class AccountBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AccountBootstrap.class);

    private final BootstrapProperties properties;
    private final AppUserRepository users;
    private final UserAccountService accounts;

    public AccountBootstrap(BootstrapProperties properties, AppUserRepository users, UserAccountService accounts) {
        this.properties = properties;
        this.users = users;
        this.accounts = accounts;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!users.existsByRoleAndEnabledTrue(Role.ADMIN)) {
            BootstrapProperties.Account admin = properties.admin();
            if (admin == null || !admin.isComplete()) {
                throw new IllegalStateException("No administrator exists. Set APP_ADMIN_USERNAME and "
                        + "APP_ADMIN_PASSWORD (environment or .env) to create one.");
            }
            accounts.create(admin.username(), admin.password(), Role.ADMIN);
            log.info("Created the initial administrator account");
        }
        createIfAbsent(properties.user(), Role.USER);
        createIfAbsent(properties.demo(), Role.DEMO);
    }

    private void createIfAbsent(BootstrapProperties.Account account, Role role) {
        if (account != null && account.isComplete() && !users.existsByUsername(account.username())) {
            accounts.create(account.username(), account.password(), role);
            log.info("Created the initial {} account", role);
        }
    }
}

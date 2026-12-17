package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.config.datasource.RoutingDataSource;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/**
 * Logs failed logins and web logins. Successful API requests are not logged here: every one of them
 * authenticates, so they would drown out the rest.
 */
@Component
public class SecurityAuditLog {

    private static final Logger log = LoggerFactory.getLogger(SecurityAuditLog.class);

    private final AppUserRepository users;

    public SecurityAuditLog(AppUserRepository users) {
        this.users = users;
    }

    @EventListener
    void onFailure(AbstractAuthenticationFailureEvent event) {
        log.warn("Failed login: account={}, address={}, reason={}", account(event.getAuthentication()),
                address(event.getAuthentication()), event.getException().getClass().getSimpleName());
    }

    @EventListener
    void onWebLogin(InteractiveAuthenticationSuccessEvent event) {
        log.info("Login: account={}, address={}", event.getAuthentication().getName(),
                address(event.getAuthentication()));
    }

    /**
     * The name only when such an account exists. Anything else typed into the username field stays out of the
     * log: it could be a password, or text made to look like log lines.
     */
    private String account(Authentication authentication) {
        String name = authentication.getName();
        boolean known = RoutingDataSource.onPrimary(() -> users.existsByUsername(name));
        return known ? name : "<unknown>";
    }

    private static String address(Authentication authentication) {
        return authentication.getDetails() instanceof WebAuthenticationDetails details
                ? details.getRemoteAddress()
                : "<none>";
    }
}

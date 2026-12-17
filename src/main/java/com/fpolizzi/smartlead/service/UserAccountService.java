package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.entity.AppUser;
import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.exception.UserAccountException;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import com.fpolizzi.smartlead.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Account management. For a DEMO account every method works on the demo database, whose accounts cannot log in.
 */
@Service
public class UserAccountService {

    public static final int MIN_PASSWORD_LENGTH = 8;
    /** BCrypt ignores everything after 72 bytes. */
    public static final int MAX_PASSWORD_BYTES = 72;

    private static final Logger log = LoggerFactory.getLogger(UserAccountService.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SessionRegistry sessionRegistry;

    public UserAccountService(AppUserRepository users, PasswordEncoder passwordEncoder,
                              SessionRegistry sessionRegistry) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sessionRegistry = sessionRegistry;
    }

    @Transactional(readOnly = true)
    public List<AppUser> findAll() {
        return users.findAll(Sort.by("username"));
    }

    @Transactional
    public AppUser create(String username, String password, Role role) {
        if (users.existsByUsername(username)) {
            throw new UserAccountException("The username " + username + " is already taken.");
        }
        AppUser user = users.save(new AppUser(username, encode(password), role));
        log.info("Created account id={}, role={}, by={}", user.getId(), role, actor());
        return user;
    }

    @Transactional
    public void changeRole(Long id, Role role) {
        AppUser user = getOtherThanSelf(id);
        user.setRole(role);
        log.info("Changed account id={} to role={}, by={}", id, role, actor());
        endSessions(user.getUsername());
    }

    @Transactional
    public void setEnabled(Long id, boolean enabled) {
        AppUser user = getOtherThanSelf(id);
        user.setEnabled(enabled);
        log.info("Account id={} enabled={}, by={}", id, enabled, actor());
        endSessions(user.getUsername());
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        AppUser user = get(id);
        user.setPasswordHash(encode(password));
        log.info("Reset password of account id={}, by={}", id, actor());
        endSessions(user.getUsername());
    }

    /**
     * Changes the password of the logged-in account and ends its other sessions.
     * Returns false, changing nothing, when the current password is wrong.
     */
    @Transactional
    public boolean changeOwnPassword(String currentPassword, String newPassword, String currentSessionId) {
        AppUser user = users.findByUsername(CurrentUser.username())
                .orElseThrow(() -> new UserAccountException("That account does not exist."));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            log.warn("Password change refused, wrong current password: account id={}", user.getId());
            return false;
        }
        user.setPasswordHash(encode(newPassword));
        log.info("Account id={} changed its own password", user.getId());
        endSessions(user.getUsername(), currentSessionId);
        return true;
    }

    private AppUser get(Long id) {
        return users.findById(id).orElseThrow(() -> new UserAccountException("That account does not exist."));
    }

    /** Keeps at least one administrator: nobody can demote or disable the account they are using. */
    private AppUser getOtherThanSelf(Long id) {
        AppUser user = get(id);
        if (user.getUsername().equals(CurrentUser.username())) {
            throw new UserAccountException("You cannot change the role or status of your own account.");
        }
        return user;
    }

    /** Who is making the change, for the audit log. Accounts created at startup have no one logged in. */
    private static String actor() {
        String username = CurrentUser.username();
        return username == null ? "<startup>" : username;
    }

    private String encode(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new UserAccountException("The password must have " + MIN_PASSWORD_LENGTH + " to "
                    + MAX_PASSWORD_BYTES + " characters.");
        }
        return passwordEncoder.encode(password);
    }

    /** Roles live in the session, so a changed account has to log in again. */
    private void endSessions(String username) {
        endSessions(username, null);
    }

    private void endSessions(String username, String keptSessionId) {
        // A demo user edits sandbox accounts; a same-named real user must not be logged out by that.
        if (CurrentUser.hasRole(Role.DEMO)) {
            return;
        }
        sessionRegistry.getAllPrincipals().stream()
                .filter(principal -> principal instanceof UserDetails details && details.getUsername().equals(username))
                .flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
                .filter(session -> !session.getSessionId().equals(keptSessionId))
                .forEach(SessionInformation::expireNow);
    }
}

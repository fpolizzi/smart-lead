package com.fpolizzi.smartlead.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Limits failed logins per client address. Counting per address rather than per username means nobody can
 * lock someone else out of an account. A successful login does not reset the count: otherwise anyone with one
 * valid password (the demo's) could keep guessing another. The counts are in memory, so each instance has its
 * own and a restart clears them.
 */
@Component
public class LoginAttemptLimiter {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptLimiter.class);
    /** Above this many tracked addresses, expired entries are dropped. */
    private static final int PRUNE_THRESHOLD = 10_000;

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Attempts> attempts = new HashMap<>();

    @Autowired
    public LoginAttemptLimiter(@Value("${app.login-limit.max-failures}") int maxFailures,
                               @Value("${app.login-limit.window}") Duration window) {
        this(maxFailures, window, Clock.systemUTC());
    }

    LoginAttemptLimiter(int maxFailures, Duration window, Clock clock) {
        this.maxFailures = maxFailures;
        this.window = window;
        this.clock = clock;
    }

    /**
     * Reserves a login attempt for this address. Attempts still being checked count too, so that parallel
     * requests cannot get past the limit. A true result must be followed by {@link #finish}.
     */
    synchronized boolean tryStart(String address) {
        if (attempts.size() > PRUNE_THRESHOLD) {
            attempts.values().removeIf(entry -> entry.inProgress == 0 && expired(entry));
        }
        Attempts entry = attempts.computeIfAbsent(key(address), key -> new Attempts());
        if (expired(entry)) {
            entry.failures = 0;
        }
        if (entry.failures + entry.inProgress >= maxFailures) {
            return false;
        }
        entry.inProgress++;
        return true;
    }

    synchronized void finish(String address) {
        String key = key(address);
        Attempts entry = attempts.get(key);
        if (entry != null && --entry.inProgress <= 0 && entry.failures == 0) {
            attempts.remove(key);
        }
    }

    public synchronized void recordFailure(String address) {
        Attempts entry = attempts.computeIfAbsent(key(address), key -> new Attempts());
        if (entry.failures == 0 || expired(entry)) {
            entry.failures = 0;
            entry.firstFailure = clock.instant();
        }
        if (++entry.failures == maxFailures) {
            log.warn("Too many failed logins from one address; blocking it for up to {}", window);
        }
    }

    @EventListener
    void onFailure(AbstractAuthenticationFailureEvent event) {
        if (event.getAuthentication().getDetails() instanceof WebAuthenticationDetails details) {
            recordFailure(details.getRemoteAddress());
        }
    }

    Duration window() {
        return window;
    }

    private boolean expired(Attempts entry) {
        return entry.firstFailure != null && !clock.instant().isBefore(entry.firstFailure.plus(window));
    }

    /** One IPv6 client usually controls a whole /64, so those addresses share a count. */
    private static String key(String address) {
        if (address == null || !address.contains(":")) {
            return String.valueOf(address);
        }
        try {
            byte[] bytes = InetAddress.getByName(address).getAddress();
            return bytes.length == 16 ? HexFormat.of().formatHex(bytes, 0, 8) : address;
        } catch (UnknownHostException e) {
            return address;
        }
    }

    private static final class Attempts {
        private int failures;
        private int inProgress;
        private Instant firstFailure;
    }
}

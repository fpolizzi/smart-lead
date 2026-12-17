package com.fpolizzi.smartlead.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginAttemptLimiterTest {

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(2, Duration.ofMinutes(15), clock());

    private Clock clock() {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(call -> now.get());
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        return clock;
    }

    private boolean attempt(String address, boolean fails) {
        if (!limiter.tryStart(address)) {
            return false;
        }
        if (fails) {
            limiter.recordFailure(address);
        }
        limiter.finish(address);
        return true;
    }

    @Test
    void blocksAnAddressUntilTheWindowEnds() {
        attempt("203.0.113.1", true);
        attempt("203.0.113.1", true);

        assertThat(attempt("203.0.113.1", false)).isFalse();
        assertThat(attempt("203.0.113.2", false)).isTrue();

        now.set(now.get().plus(Duration.ofMinutes(15)));
        assertThat(attempt("203.0.113.1", false)).isTrue();
    }

    @Test
    void aSuccessfulLoginDoesNotResetTheCount() {
        attempt("203.0.113.1", true);
        attempt("203.0.113.1", false);
        attempt("203.0.113.1", true);

        assertThat(attempt("203.0.113.1", false)).isFalse();
    }

    @Test
    void attemptsStillBeingCheckedCountTowardsTheLimit() {
        assertThat(limiter.tryStart("203.0.113.1")).isTrue();
        assertThat(limiter.tryStart("203.0.113.1")).isTrue();
        assertThat(limiter.tryStart("203.0.113.1")).isFalse();
    }

    @Test
    void ipv6AddressesOfOneNetworkShareACount() {
        attempt("2001:db8:1:2::1", true);
        attempt("2001:db8:1:2::2", true);

        assertThat(attempt("2001:db8:1:2:ffff::3", false)).isFalse();
        assertThat(attempt("2001:db8:1:3::1", false)).isTrue();
    }
}

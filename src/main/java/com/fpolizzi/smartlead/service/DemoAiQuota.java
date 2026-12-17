package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.exception.DemoAiLimitException;
import com.fpolizzi.smartlead.security.CurrentUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Daily number of AI requests shared by all DEMO accounts, so that the public demo cannot use up the provider
 * tokens. Other roles are not limited. The count is in memory: a restart clears it.
 */
@Component
public class DemoAiQuota {

    private final int dailyLimit;
    private final Clock clock;
    private LocalDate day;
    private int used;

    @Autowired
    public DemoAiQuota(@Value("${app.demo-ai.daily-limit}") int dailyLimit) {
        this(dailyLimit, Clock.systemUTC());
    }

    DemoAiQuota(int dailyLimit, Clock clock) {
        this.dailyLimit = dailyLimit;
        this.clock = clock;
    }

    /** Counts one request of the current account, or throws when the demo has none left today (UTC). */
    public void consume() {
        if (CurrentUser.hasRole(Role.DEMO)) {
            take();
        }
    }

    private synchronized void take() {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
        if (used >= dailyLimit) {
            throw new DemoAiLimitException();
        }
        used++;
    }
}

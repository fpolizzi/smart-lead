package com.fpolizzi.smartlead.config.datasource;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.security.CurrentUser;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

import java.util.function.Supplier;

/**
 * Sends every connection request of a DEMO account to the demo database and everything else to the primary one.
 * The choice is made when a connection is taken, from the security context of the calling thread. Work moved
 * to another thread (async, scheduling) would lose that context and reach the primary database, so such code
 * must carry the security context with it.
 */
public class RoutingDataSource extends AbstractRoutingDataSource {

    enum Target {
        PRIMARY,
        DEMO
    }

    private static final ThreadLocal<Boolean> PINNED_TO_PRIMARY = new ThreadLocal<>();

    /**
     * Runs the action against the primary database whoever is logged in. Used to look up accounts at login.
     * Has no effect inside a transaction that already holds a connection.
     */
    public static <T> T onPrimary(Supplier<T> action) {
        Boolean previous = PINNED_TO_PRIMARY.get();
        PINNED_TO_PRIMARY.set(true);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                PINNED_TO_PRIMARY.remove();
            }
        }
    }

    @Override
    protected Object determineCurrentLookupKey() {
        if (PINNED_TO_PRIMARY.get() == null && CurrentUser.hasRole(Role.DEMO)) {
            return Target.DEMO;
        }
        return Target.PRIMARY;
    }
}

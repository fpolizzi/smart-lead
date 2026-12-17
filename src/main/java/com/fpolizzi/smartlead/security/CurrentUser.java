package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.entity.enums.Role;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Reads the account behind the current request. */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** Null when nobody is logged in. */
    public static String username() {
        Authentication authentication = authentication();
        return authentication == null ? null : authentication.getName();
    }

    public static boolean hasRole(Role role) {
        Authentication authentication = authentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role.name()).equals(authority.getAuthority()));
    }

    private static Authentication authentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return authentication;
    }
}

package com.fpolizzi.smartlead.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Turns away login attempts, by form or HTTP Basic, from an address that has failed too often.
 * Not a bean on purpose: SecurityConfig adds it to the security chains only.
 */
public class LoginAttemptFilter extends OncePerRequestFilter {

    /** Writes the answer to a blocked attempt. */
    @FunctionalInterface
    public interface Rejection {
        void reject(HttpServletRequest request, HttpServletResponse response) throws IOException;
    }

    private final LoginAttemptLimiter limiter;
    private final Rejection rejection;

    public LoginAttemptFilter(LoginAttemptLimiter limiter, Rejection rejection) {
        this.limiter = limiter;
        this.rejection = rejection;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!isLoginAttempt(request)) {
            chain.doFilter(request, response);
            return;
        }
        String address = request.getRemoteAddr();
        if (!limiter.tryStart(address)) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(limiter.window().toSeconds()));
            rejection.reject(request, response);
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            limiter.finish(address);
        }
    }

    private static boolean isLoginAttempt(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, "Basic", 0, 5)) {
            return true;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        // Changing the own password checks the current one, so it is a way to guess it too.
        return "POST".equals(request.getMethod()) && ("/login".equals(path) || "/ui/account/password".equals(path));
    }
}

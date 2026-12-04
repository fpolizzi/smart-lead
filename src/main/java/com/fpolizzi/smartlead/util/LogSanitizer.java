package com.fpolizzi.smartlead.util;

/** Helpers that keep personal data out of log lines. */
public final class LogSanitizer {

    private LogSanitizer() {
    }

    /**
     * Masks an email address for logging: {@code jane.doe@example.com} becomes {@code j***@example.com}.
     * Returns {@code <none>} for a missing value and {@code ***} when the value is not an email address.
     */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "<none>";
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}

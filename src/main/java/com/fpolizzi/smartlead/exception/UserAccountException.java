package com.fpolizzi.smartlead.exception;

/** A rejected change to a user account. The message is shown to the administrator. */
public class UserAccountException extends RuntimeException {
    public UserAccountException(String message) {
        super(message);
    }
}

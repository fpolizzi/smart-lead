package com.fpolizzi.smartlead.exception;

/**
 * Thrown when a message does not exist or belongs to someone else, so that ids cannot be probed.
 * The handler maps it to 404.
 */
public class MessageNotFoundException extends RuntimeException {
    public MessageNotFoundException(Long messageId) {
        super("Message " + messageId + " not found");
    }
}

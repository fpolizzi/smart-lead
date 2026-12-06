package com.fpolizzi.smartlead.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Inbound contact form message. senderEmail is optional, so clients that only send "message" still work.
 */
public record InboundMessageRequest(
        @Schema(description = "Message text", example = "Hi, we need a quote for 50 licences.")
        @NotBlank @Size(max = InboundMessageRequest.MAX_MESSAGE_LENGTH) String message,
        @Schema(description = "Sender email (optional)", example = "jane@example.com")
        @Email @Size(max = InboundMessageRequest.MAX_EMAIL_LENGTH) String senderEmail) {

    /** Maximum message length. Must match the length of Comment.content. */
    public static final int MAX_MESSAGE_LENGTH = 2000;
    /** Maximum sender email length. Must match the length of Comment.senderEmail (VARCHAR(255)). */
    public static final int MAX_EMAIL_LENGTH = 255;

    public InboundMessageRequest(String message) {
        this(message, null);
    }
}

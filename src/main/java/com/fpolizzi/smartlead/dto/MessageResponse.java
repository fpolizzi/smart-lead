package com.fpolizzi.smartlead.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fpolizzi.smartlead.entity.Comment;

import java.time.LocalDateTime;

public record MessageResponse(
        @Schema(example = "1") Long id,
        @Schema(description = "Sender email, null when not provided", example = "jane@example.com", nullable = true) String senderEmail,
        @Schema(description = "Message text") String content,
        LocalDateTime createdAt) {

    public static MessageResponse from(Comment comment) {
        return new MessageResponse(
                comment.getId(),
                comment.getSenderEmail(),
                comment.getContent(),
                comment.getCreatedAt());
    }
}

package com.fpolizzi.smartlead.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;

import java.time.LocalDateTime;

public record LeadResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Quote request for 50 licences") String title,
        LeadType leadType,
        Category category,
        Priority priority,
        @Schema(description = "One-sentence summary") String summary,
        @Schema(description = "Id of the message this lead came from", example = "1") Long messageId,
        LocalDateTime createdAt) {

    public static LeadResponse from(Ticket ticket) {
        return new LeadResponse(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getLeadType(),
                ticket.getCategory(),
                ticket.getPriority(),
                ticket.getSummary(),
                ticket.getComment().getId(),
                ticket.getCreatedAt());
    }
}

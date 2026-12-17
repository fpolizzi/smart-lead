package com.fpolizzi.smartlead.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonProperty;

public record LeadAnalysisResponse(
    @Schema(description = "Whether the AI judged the message to be a lead") @JsonProperty("isLead") boolean isLead,
    @Schema(description = "Short title", example = "Quote request for 50 licences") String title,
    @Schema(description = "Lead type as classified by the AI") String type,
    @Schema(description = "Urgency as classified by the AI") String urgency,
    @Schema(description = "One-sentence summary") String summary,
    @Schema(description = "Category within the lead type, as classified by the AI") String category
) {}

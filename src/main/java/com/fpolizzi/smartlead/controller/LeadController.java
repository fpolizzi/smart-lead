package com.fpolizzi.smartlead.controller;

import com.fpolizzi.smartlead.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ProblemDetail;
import com.fpolizzi.smartlead.dto.LeadResponse;
import com.fpolizzi.smartlead.service.TicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/leads")
@Tag(name = "Leads", description = "Leads created from qualified messages")
public class LeadController {

    private static final Logger log = LoggerFactory.getLogger(LeadController.class);

    private final TicketService ticketService;

    public LeadController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Operation(summary = "List leads",
            description = "Paged list of leads. Default: page 0, size 20, sorted by createdAt descending. Maximum page size is 25.")
    @ApiResponse(responseCode = "200", description = "Page of leads")
    @ApiResponse(responseCode = "400", description = "Invalid paging or sorting parameter", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public PagedModel<LeadResponse> list(
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("GET /leads: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return new PagedModel<>(ticketService.findAll(pageable).map(LeadResponse::from));
    }

    @Operation(summary = "Get a lead by id", description = "Users can read only leads opened from their own messages.")
    @ApiResponse(responseCode = "200", description = "The lead")
    @ApiResponse(responseCode = "400", description = "leadId is not a number", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No lead with this id that you may read", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{leadId}")
    public LeadResponse get(@Parameter(description = "Lead id", example = "1") @PathVariable Long leadId) {
        log.debug("GET /leads/{}", leadId);
        return LeadResponse.from(ticketService.getById(leadId));
    }
}

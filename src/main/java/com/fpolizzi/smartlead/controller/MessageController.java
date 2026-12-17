package com.fpolizzi.smartlead.controller;

import com.fpolizzi.smartlead.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ProblemDetail;
import com.fpolizzi.smartlead.dto.InboundMessageRequest;
import com.fpolizzi.smartlead.dto.MessageIntakeResponse;
import com.fpolizzi.smartlead.dto.MessageResponse;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.service.CommentService;
import com.fpolizzi.smartlead.service.IntakeResult;
import com.fpolizzi.smartlead.service.LeadIntakeService;
import com.fpolizzi.smartlead.util.LogSanitizer;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/messages")
@Tag(name = "Messages", description = "Inbound messages and their AI qualification")
public class MessageController {

    private static final Logger log = LoggerFactory.getLogger(MessageController.class);

    private final LeadIntakeService leadIntakeService;
    private final CommentService commentService;

    public MessageController(LeadIntakeService leadIntakeService, CommentService commentService) {
        this.leadIntakeService = leadIntakeService;
        this.commentService = commentService;
    }

    /** Stores the message, qualifies it with the AI, and opens a lead when it qualifies. */
    @Operation(summary = "Submit a message",
            description = "Stores the message, qualifies it with the AI and opens a lead when it qualifies. "
                    + "leadId in the response is null when the message is not a lead.")
    @ApiResponse(responseCode = "201", description = "Message stored",
            headers = @Header(name = "Location", description = "URL of the created lead. Only set when a lead was created."))
    @ApiResponse(responseCode = "400", description = "Validation failed or the body is unreadable", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "502", description = "The AI provider answered with something unusable", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "The AI provider is unavailable", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<MessageIntakeResponse> create(@Valid @RequestBody InboundMessageRequest request) {
        log.debug("POST /messages: sender={}", LogSanitizer.maskEmail(request.senderEmail()));
        IntakeResult result = leadIntakeService.process(request);
        Ticket ticket = result.ticket();

        ResponseEntity.BodyBuilder response = ResponseEntity.status(HttpStatus.CREATED);
        if (ticket != null) {
            response.location(ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/leads/{leadId}")
                    .buildAndExpand(ticket.getId())
                    .toUri());
        }
        log.debug("POST /messages answered 201, leadCreated={}", ticket != null);
        return response.body(MessageIntakeResponse.from(result));
    }

    @Operation(summary = "Edit a message",
            description = "Replaces the text and sender email. Users can edit their own messages only. "
                    + "The message is not analysed again.")
    @ApiResponse(responseCode = "200", description = "The updated message")
    @ApiResponse(responseCode = "400", description = "Validation failed or the body is unreadable", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "No message with this id that you may edit", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/{messageId}")
    public MessageResponse update(@PathVariable Long messageId, @Valid @RequestBody InboundMessageRequest request) {
        log.debug("PUT /messages/{}", messageId);
        return MessageResponse.from(commentService.update(messageId, request.senderEmail(), request.message()));
    }

    @Operation(summary = "List messages",
            description = "Paged list of messages; users see their own only. Default: page 0, size 20, sorted by createdAt descending. Maximum page size is 25.")
    @ApiResponse(responseCode = "200", description = "Page of messages")
    @ApiResponse(responseCode = "400", description = "Invalid paging or sorting parameter", content = @Content(mediaType = OpenApiConfig.PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public PagedModel<MessageResponse> list(
            @ParameterObject
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("GET /messages: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return new PagedModel<>(commentService.findAll(pageable).map(MessageResponse::from));
    }
}

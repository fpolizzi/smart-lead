package com.fpolizzi.smartlead.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    /** Media type used by every error response (RFC 7807). */
    public static final String PROBLEM_JSON = "application/problem+json";

    @Bean
    public OpenAPI smartLeadOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Smart Lead API")
                .description("Receives inbound messages, qualifies them with AI and opens leads. "
                        + "Errors follow RFC 7807 (ProblemDetail).")
                .version("v1"));
    }
}

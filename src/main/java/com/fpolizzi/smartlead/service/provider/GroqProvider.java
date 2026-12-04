package com.fpolizzi.smartlead.service.provider;

import com.fpolizzi.smartlead.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Component
@Order(1)
public class GroqProvider implements AiProvider {
    // Never log apiKey or the Authorization header.
    private static final Logger log = LoggerFactory.getLogger(GroqProvider.class);

    private final RestClient restClient;
    private final String apiKey;
    private final String url;
    private final String model;
    private final int maxTokens;
    private final double temperature;

    public GroqProvider(RestClient restClient,
                        @Value("${groq.api-key:}") String apiKey,
                        @Value("${groq.url}") String url,
                        @Value("${groq.model}") String model,
                        @Value("${groq.max-tokens:256}") int maxTokens,
                        @Value("${groq.temperature:0.1}") double temperature) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.url = url;
        this.model = model;
        this.maxTokens = maxTokens;
        this.temperature = temperature;
    }

    @Override
    public String generateText(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiProviderException("Groq token is missing");
        }

        Map<String, Object> request = Map.of(
            "model", model,
            "messages", List.of(Map.of("role", "user", "content", prompt)),
            "max_tokens", maxTokens,
            "temperature", temperature
        );

        log.debug("Groq request: model={}, promptLength={}, maxTokens={}", model, prompt.length(), maxTokens);
        long start = System.nanoTime();

        ChatResponse response;
        try {
            response = restClient.post()
                .uri(url)
                .header("Authorization", "Bearer " + apiKey)
                .body(request)
                .retrieve()
                .body(ChatResponse.class);
        } catch (RestClientException e) {
            log.warn("Groq request failed after {} ms: {}", elapsedMs(start), e.getClass().getSimpleName());
            log.debug("Groq error detail: {}", e.getMessage());
            throw new AiProviderException("Groq request failed", e);
        }

        String content = response == null ? null : response.firstContent();
        if (content == null || content.isBlank()) {
            log.warn("Groq returned no content after {} ms", elapsedMs(start));
            throw new AiProviderException("Groq returned no content");
        }
        log.debug("Groq response in {} ms, contentLength={}", elapsedMs(start), content.length());
        return content;
    }

    @Override
    public String getName() {
        return "Groq (" + model + ")";
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private record ChatResponse(List<Choice> choices) {
        String firstContent() {
            if (choices == null || choices.isEmpty() || choices.getFirst() == null
                || choices.getFirst().message() == null) {
                return null;
            }
            return choices.getFirst().message().content();
        }
    }

    private record Choice(Message message) {
    }

    private record Message(String content) {
    }
}
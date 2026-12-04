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
@Order(2)
public class HuggingFaceProvider implements AiProvider {

    // Never log apiKey or the Authorization header.
    private static final Logger log = LoggerFactory.getLogger(HuggingFaceProvider.class);

    private final RestClient restClient;
    private final String apiKey;
    private final String url;
    private final String model;
    private final int maxTokens;
    private final double temperature;

    public HuggingFaceProvider(RestClient restClient,
                              @Value("${huggingface.api-key}") String apiKey,
                              @Value("${huggingface.url}") String url,
                              @Value("${huggingface.model}") String model,
                              @Value("${huggingface.max-tokens:256}") int maxTokens,
                              @Value("${huggingface.temperature:0.7}") double temperature) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.url = url;
        this.model = model;
        this.maxTokens = maxTokens;
        this.temperature = temperature;
    }

    @Override
    public String generateText(String prompt) {
        Map<String, Object> request = Map.of(
            "model", model,
            "messages", List.of(Map.of("role", "user", "content", prompt)),
            "max_tokens", maxTokens,
            "temperature", temperature
        );

        log.debug("HuggingFace request: model={}, promptLength={}, maxTokens={}", model, prompt.length(), maxTokens);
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
            log.warn("HuggingFace request failed after {} ms: {}", elapsedMs(start), e.getClass().getSimpleName());
            log.debug("HuggingFace error detail: {}", e.getMessage());
            throw new AiProviderException(getName() + " request failed", e);
        }

        String content = response == null ? null : response.firstContent();
        if (content == null || content.isBlank()) {
            log.warn("HuggingFace returned no content after {} ms", elapsedMs(start));
            throw new AiProviderException(getName() + " returned no content");
        }

        log.debug("HuggingFace response in {} ms, contentLength={}", elapsedMs(start), content.length());
        return content;
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    @Override
    public String getName() {
        return "HuggingFace (" + model + ")";
    }

    private record ChatResponse(List<Choice> choices) {
        String firstContent() {
            if (choices == null || choices.isEmpty() || choices.getFirst().message() == null) {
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

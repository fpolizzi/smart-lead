package com.fpolizzi.smartlead.service.provider;

import com.fpolizzi.smartlead.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@Component
@Order(3)
public class OllamaProvider implements AiProvider {

    private static final Logger log = LoggerFactory.getLogger(OllamaProvider.class);

    private final RestClient restClient;
    private final String url;
    private final String model;

    public OllamaProvider(RestClient restClient,
                         @Value("${ollama.url}") String url,
                         @Value("${ollama.model}") String model) {
        this.restClient = restClient;
        this.url = url;
        this.model = model;
    }

    @Override
    public String generateText(String prompt) {
        Map<String, Object> request = Map.of(
            "model", model,
            "prompt", prompt,
            "stream", false,
            // Force valid JSON output and keep sampling near-deterministic for the lead analysis.
            "format", "json",
            "options", Map.of("temperature", 0.1)
        );

        log.debug("Ollama request: model={}, url={}, promptLength={}", model, url, prompt.length());
        long start = System.nanoTime();

        GenerateResponse response;
        try {
            response = restClient.post()
                .uri(url)
                .body(request)
                .retrieve()
                .body(GenerateResponse.class);
        } catch (RestClientException e) {
            log.warn("Ollama request failed after {} ms: {}", elapsedMs(start), e.getClass().getSimpleName());
            log.debug("Ollama error detail: {}", e.getMessage());
            throw new AiProviderException(getName() + " request failed", e);
        }

        String content = response == null ? null : response.response();
        if (content == null || content.isBlank()) {
            log.warn("Ollama returned no content after {} ms", elapsedMs(start));
            throw new AiProviderException(getName() + " returned no content");
        }

        log.debug("Ollama response in {} ms, contentLength={}", elapsedMs(start), content.length());
        return content;
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    @Override
    public String getName() {
        return "Ollama (" + model + ")";
    }

    private record GenerateResponse(String response) {
    }
}

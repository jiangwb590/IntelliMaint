package com.llmops.ai.provider;

import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.dto.EmbeddingRequest;
import com.llmops.ai.dto.EmbeddingResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import reactor.core.publisher.Flux;

@Slf4j
@Component
public class AnthropicProvider implements ModelProviderAdapter {

    private final RestTemplate restTemplate = new RestTemplate();
    private String apiKey;
    private String baseUrl = "https://api.anthropic.com/v1";

//    public AnthropicProvider(RestTemplate restTemplate) {
//        this.restTemplate = restTemplate;
//    }

    public void configure(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        if (baseUrl != null && !baseUrl.isEmpty()) {
            this.baseUrl = baseUrl;
        }
    }

    @Override
    public String getProviderName() {
        return "anthropic";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-api-key", apiKey);
            headers.set("anthropic-version", "2023-06-01");

            HttpEntity<ChatRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<ChatResponse> response = restTemplate.postForEntity(
                baseUrl + "/messages",
                entity,
                ChatResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("Anthropic chat failed", e);
            throw new RuntimeException("Anthropic API call failed: " + e.getMessage());
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        return Flux.empty();
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        throw new UnsupportedOperationException("Anthropic does not support embeddings");
    }

    @Override
    public boolean validateConfig() {
        return apiKey != null && !apiKey.isEmpty();
    }

    @Override
    public int getMaxTokens(String model) {
        return 200000;
    }

    @Override
    public double getInputPrice(String model) {
        if (model.contains("opus")) return 0.015;
        if (model.contains("sonnet")) return 0.003;
        return 0.00025;
    }

    @Override
    public double getOutputPrice(String model) {
        if (model.contains("opus")) return 0.075;
        if (model.contains("sonnet")) return 0.015;
        return 0.00125;
    }
}

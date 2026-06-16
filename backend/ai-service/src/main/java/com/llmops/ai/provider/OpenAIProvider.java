package com.llmops.ai.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.dto.EmbeddingRequest;
import com.llmops.ai.dto.EmbeddingResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class OpenAIProvider implements ModelProviderAdapter {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper;
    private String apiKey;
    private String baseUrl = "https://api.openai.com/v1";

    public OpenAIProvider( ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void configure(String apiKey, String baseUrl) {
        this.apiKey = apiKey;
        if (baseUrl != null && !baseUrl.isEmpty()) {
            this.baseUrl = baseUrl;
        }
    }

    @Override
    public String getProviderName() {
        return "openai";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            HttpEntity<ChatRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<ChatResponse> response = restTemplate.postForEntity(
                baseUrl + "/chat/completions",
                entity,
                ChatResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("OpenAI chat failed", e);
            throw new RuntimeException("OpenAI API call failed: " + e.getMessage());
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        return Flux.create(sink -> {
            // SSE streaming implementation
            sink.complete();
        });
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> body = new HashMap<>();
            body.put("input", request.getInputs());
            body.put("model", request.getModel());

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<EmbeddingResponse> response = restTemplate.postForEntity(
                baseUrl + "/embeddings",
                entity,
                EmbeddingResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("OpenAI embedding failed", e);
            throw new RuntimeException("OpenAI embedding failed: " + e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() {
        return apiKey != null && !apiKey.isEmpty();
    }

    @Override
    public int getMaxTokens(String model) {
        return switch (model) {
            case "gpt-4" -> 8192;
            case "gpt-4-32k" -> 32768;
            case "gpt-4-turbo" -> 128000;
            case "gpt-3.5-turbo" -> 16385;
            default -> 4096;
        };
    }

    @Override
    public double getInputPrice(String model) {
        return switch (model) {
            case "gpt-4" -> 0.03;
            case "gpt-4-32k" -> 0.06;
            case "gpt-4-turbo" -> 0.01;
            case "gpt-3.5-turbo" -> 0.0005;
            default -> 0.0;
        };
    }

    @Override
    public double getOutputPrice(String model) {
        return switch (model) {
            case "gpt-4" -> 0.06;
            case "gpt-4-32k" -> 0.12;
            case "gpt-4-turbo" -> 0.03;
            case "gpt-3.5-turbo" -> 0.0015;
            default -> 0.0;
        };
    }
}

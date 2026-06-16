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
public class OllamaProvider implements ModelProviderAdapter {

    private final RestTemplate restTemplate = new RestTemplate();
    private String baseUrl = "http://localhost:11434";

//    public OllamaProvider(RestTemplate restTemplate) {
//        this.restTemplate = restTemplate;
//    }

    public void configure(String apiKey, String baseUrl) {
        if (baseUrl != null && !baseUrl.isEmpty()) {
            this.baseUrl = baseUrl;
        }
    }

    @Override
    public String getProviderName() {
        return "ollama";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<ChatRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<ChatResponse> response = restTemplate.postForEntity(
                baseUrl + "/api/chat",
                entity,
                ChatResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("Ollama chat failed", e);
            throw new RuntimeException("Ollama API call failed: " + e.getMessage());
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        return Flux.empty();
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<EmbeddingRequest> entity = new HttpEntity<>(request, headers);

            ResponseEntity<EmbeddingResponse> response = restTemplate.postForEntity(
                baseUrl + "/api/embeddings",
                entity,
                EmbeddingResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("Ollama embedding failed", e);
            throw new RuntimeException("Ollama embedding failed: " + e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() {
        try {
            restTemplate.getForEntity(baseUrl + "/api/tags", String.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public int getMaxTokens(String model) {
        return 4096;
    }

    @Override
    public double getInputPrice(String model) {
        return 0.0; // 本地模型免费
    }

    @Override
    public double getOutputPrice(String model) {
        return 0.0;
    }
}

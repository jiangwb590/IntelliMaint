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

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class DeepSeekProvider implements ModelProviderAdapter {

    private final RestTemplate restTemplate = new RestTemplate();
    private String apiKey;
    private String baseUrl = "https://api.deepseek.com/v1";

//    public DeepSeekProvider(RestTemplate restTemplate) {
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
        return "deepseek";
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
            log.error("DeepSeek chat failed", e);
            throw new RuntimeException("DeepSeek API call failed: " + e.getMessage());
        }
    }

    @Override
    public Flux<String> chatStream(ChatRequest request) {
        return Flux.empty();
    }

    @Override
    public EmbeddingResponse embed(EmbeddingRequest request) {
        throw new UnsupportedOperationException("DeepSeek does not support embeddings");
    }

    @Override
    public boolean validateConfig() {
        return apiKey != null && !apiKey.isEmpty();
    }

    @Override
    public int getMaxTokens(String model) {
        return 32000;
    }

    @Override
    public double getInputPrice(String model) {
        return 0.0001; // 非常便宜
    }

    @Override
    public double getOutputPrice(String model) {
        return 0.0002;
    }
}

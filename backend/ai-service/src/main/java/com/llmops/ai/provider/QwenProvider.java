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
public class QwenProvider implements ModelProviderAdapter {

    private final RestTemplate restTemplate  = new RestTemplate();
    private String apiKey;
    private String baseUrl = "https://dashscope.aliyuncs.com/api/v1";
//
//    public QwenProvider(RestTemplate restTemplate) {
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
        return "qwen";
    }

    @Override
    public ChatResponse chat(ChatRequest request) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            Map<String, Object> body = new HashMap<>();
            body.put("model", request.getModel());

            Map<String, Object> input = new HashMap<>();
            input.put("messages", request.getMessages());
            body.put("input", input);

            Map<String, Object> parameters = new HashMap<>();
            if (request.getTemperature() != null) parameters.put("temperature", request.getTemperature());
            if (request.getMaxTokens() != null) parameters.put("max_tokens", request.getMaxTokens());
            if (request.getTopP() != null) parameters.put("top_p", request.getTopP());
            body.put("parameters", parameters);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl + "/services/aigc/text-generation/generation",
                entity,
                Map.class
            );

            return convertToStandardResponse(response.getBody());
        } catch (Exception e) {
            log.error("Qwen chat failed", e);
            throw new RuntimeException("Qwen API call failed: " + e.getMessage());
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
            headers.set("Authorization", "Bearer " + apiKey);

            Map<String, Object> body = new HashMap<>();
            body.put("model", request.getModel());

            Map<String, Object> input = new HashMap<>();
            input.put("texts", request.getInputs());
            body.put("input", input);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<EmbeddingResponse> response = restTemplate.postForEntity(
                baseUrl + "/services/embeddings/text-embedding/text-embedding",
                entity,
                EmbeddingResponse.class
            );

            return response.getBody();
        } catch (Exception e) {
            log.error("Qwen embedding failed", e);
            throw new RuntimeException("Qwen embedding failed: " + e.getMessage());
        }
    }

    @Override
    public boolean validateConfig() {
        return apiKey != null && !apiKey.isEmpty();
    }

    @Override
    public int getMaxTokens(String model) {
        if (model.contains("max")) return 30000;
        if (model.contains("long")) return 8000;
        return 6000;
    }

    @Override
    public double getInputPrice(String model) {
        return 0.0008;
    }

    @Override
    public double getOutputPrice(String model) {
        return 0.002;
    }

    private ChatResponse convertToStandardResponse(Map<String, Object> qwenResponse) {
        // Convert Qwen response format to standard format
        return ChatResponse.builder().build();
    }
}

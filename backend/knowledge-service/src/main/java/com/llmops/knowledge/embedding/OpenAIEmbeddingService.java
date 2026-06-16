package com.llmops.knowledge.embedding;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Service
public class OpenAIEmbeddingService implements EmbeddingService {

    @Value("${openai.api.key:}")
    private String apiKey;

    @Value("${openai.api.base-url:https://api.openai.com/v1}")
    private String baseUrl;

    @Value("${openai.embedding.model:text-embedding-3-small}")
    private String model;

    private final RestTemplate restTemplate = new RestTemplate();

    @Override
    @Cacheable(value = "embeddings", key = "#text")
    public List<Float> embed(String text) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);

            Map<String, Object> body = new HashMap<>();
            body.put("input", text);
            body.put("model", model);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.postForEntity(
                baseUrl + "/embeddings",
                entity,
                Map.class
            );

            List<Map<String, Object>> data = (List<Map<String, Object>>) response.getBody().get("data");
            List<Double> embedding = (List<Double>) data.get(0).get("embedding");

            return embedding.stream()
                .map(Double::floatValue)
                .toList();
        } catch (Exception e) {
            log.error("Embedding failed", e);
            throw new RuntimeException("Embedding failed", e);
        }
    }

    @Override
    public List<List<Float>> embedBatch(List<String> texts) {
        return texts.stream()
            .map(this::embed)
            .toList();
    }

    @Override
    public int getDimension() {
        return model.contains("large") ? 3072 : 1536;
    }

    @Override
    public String getModelName() {
        return model;
    }
}

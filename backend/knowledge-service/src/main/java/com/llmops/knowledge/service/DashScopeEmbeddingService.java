package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.config.DashScopeConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DashScope 向量化服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashScopeEmbeddingService {

    private final DashScopeConfig dashScopeConfig;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 单文本向量化
     *
     * @param text 文本
     * @return 向量
     */
    public List<Float> embedText(String text) {
        return embedText(text, "document");
    }

    public List<Float> embedQuery(String text) {
        return embedText(text, "query");
    }

    private List<Float> embedText(String text, String textType) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }

        List<List<Float>> results = embedTexts(List.of(text), textType);
        return results.isEmpty() ? new ArrayList<>() : results.get(0);
    }

    /**
     * 批量文本向量化
     *
     * @param texts 文本列表
     * @return 向量列表
     */
    public List<List<Float>> embedTexts(List<String> texts) {
        return embedTexts(texts, "document");
    }

    public List<List<Float>> embedTexts(List<String> texts, String textType) {
        if (texts == null || texts.isEmpty()) {
            return new ArrayList<>();
        }

        String apiKey = dashScopeConfig.getApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            log.error("DashScope API Key 未配置");
            throw new RuntimeException("DashScope API Key 未配置");
        }

        String url = dashScopeConfig.getBaseUrl() + "/services/embeddings/text-embedding/text-embedding";

        // 构建请求体
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", dashScopeConfig.getEmbeddingModel());

        Map<String, Object> input = new HashMap<>();
        input.put("texts", texts);
        requestBody.put("input", input);

        Map<String, Object> parameters = new HashMap<>();
        parameters.put("text_type", textType != null ? textType : "document");
        requestBody.put("parameters", parameters);

        // 构建请求头
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + apiKey);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        try {
            log.info("调用 DashScope Embedding API, 文本数量: {}", texts.size());
            ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);

            if (response.getStatusCode() == HttpStatus.OK) {
                return parseEmbeddings(response.getBody());
            } else {
                log.error("DashScope API 调用失败: {}", response.getBody());
                throw new RuntimeException("向量化失败: " + response.getBody());
            }
        } catch (Exception e) {
            log.error("调用 DashScope API 失败", e);
            throw new RuntimeException("向量化服务调用失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析响应中的向量
     */
    private List<List<Float>> parseEmbeddings(String responseBody) {
        List<List<Float>> embeddings = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode output = root.path("output");
            JsonNode embeddingsNode = output.path("embeddings");

            for (JsonNode embNode : embeddingsNode) {
                JsonNode embeddingNode = embNode.path("embedding");
                List<Float> vector = new ArrayList<>();
                for (JsonNode val : embeddingNode) {
                    vector.add(val.floatValue());
                }
                embeddings.add(vector);
            }
        } catch (Exception e) {
            log.error("解析向量响应失败", e);
            throw new RuntimeException("解析向量响应失败", e);
        }
        return embeddings;
    }
}

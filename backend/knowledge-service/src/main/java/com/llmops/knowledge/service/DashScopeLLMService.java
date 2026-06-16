package com.llmops.knowledge.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.config.DashScopeConfig;
import com.llmops.knowledge.dto.SopStep;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashScopeLLMService {

    private final DashScopeConfig dashScopeConfig;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 从维护文档中提取SOP步骤
     */
    public List<String> extractSopSteps(String documentContent, String faultDescription, int maxSteps) {
        String prompt = String.format(
            "请从以下维护文档中提取与故障\"%s\"相关的维护步骤。\n\n" +
            "要求：\n" +
            "1. 只提取具体的操作步骤，每个步骤一行\n" +
            "2. 步骤要简洁明确，包含动作词（检查、更换、调整等）\n" +
            "3. 最多提取%d个步骤\n" +
            "4. 直接输出步骤列表，不要编号，每行一个步骤\n\n" +
            "维护文档：\n%s",
            faultDescription, maxSteps, documentContent
        );

        try {
            String response = callLLM(prompt);
            return parseStepsFromResponse(response, maxSteps);
        } catch (Exception e) {
            log.error("Failed to extract SOP steps using LLM", e);
            return Collections.emptyList();
        }
    }

    private String callLLM(String prompt) throws Exception {
        String url = "https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + dashScopeConfig.getApiKey());

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "qwen-plus");

        Map<String, Object> input = new HashMap<>();
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> message = new HashMap<>();
        message.put("role", "user");
        message.put("content", prompt);
        messages.add(message);
        input.put("messages", messages);
        requestBody.put("input", input);

        Map<String, Object> parameters = new HashMap<>();
        parameters.put("result_format", "message");
        requestBody.put("parameters", parameters);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        log.info("Calling DashScope LLM to extract SOP steps");
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

        JsonNode root = objectMapper.readTree(response.getBody());
        return root.path("output").path("choices").get(0).path("message").path("content").asText();
    }

    /**
     * 从维护文档中提取结构化 SOP 步骤（JSON 数组格式）
     */
    public List<SopStep> extractStructuredSopSteps(String documentContent, String faultDescription, int maxSteps) {
        String prompt = String.format(
            "请从以下维护文档中提取与故障\"%s\"直接相关的操作步骤，以JSON数组格式输出。\n" +
            "要求：\n" +
            "1. 只提取与该故障直接相关的步骤，最多%d步\n" +
            "2. 每个步骤包含：action(操作动作，10字内), detail(详细说明，50字内), expectedResult(预期结果，30字内), " +
            "verificationMethod(MANUAL_CONFIRM/PHOTO_UPLOAD/SENSOR_READING之一), toolRequired(数组), " +
            "estimatedMinutes(数字), mandatory(true/false)\n" +
            "3. 直接输出JSON数组，不要其他内容\n" +
            "维护文档：\n%s",
            faultDescription, maxSteps, documentContent
        );

        try {
            String response = callLLM(prompt);
            String json = extractJsonArray(response);
            List<SopStep> steps = objectMapper.readValue(json, new TypeReference<List<SopStep>>() {});
            for (SopStep step : steps) {
                step.setWeight(step.isMandatory() ? 1.0 : 0.3);
                step.setSource("LLM");
            }
            log.info("Extracted {} structured SOP steps from LLM response", steps.size());
            return steps;
        } catch (Exception e) {
            log.warn("Failed to extract structured SOP steps, falling back to empty list: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 将故障案例经验整理为标准化维护知识
     */
    public String extractStructuredKnowledge(String faultTitle, String rootCause, String solution, String lessonsLearned) {
        String prompt = String.format(
            "请将以下故障案例经验整理为一段标准化的维护知识，格式要求：\n" +
            "1. 先描述故障现象和根因（2句话）\n" +
            "2. 再列出解决步骤（3-5步，每步以数字加点开头）\n" +
            "3. 最后写预防措施（1-2句话）\n" +
            "输出纯文本，不超过300字。\n" +
            "故障标题：%s\n" +
            "根因分析：%s\n" +
            "解决方案：%s\n" +
            "经验总结：%s",
            faultTitle, rootCause, solution, lessonsLearned
        );
        try {
            return callLLM(prompt);
        } catch (Exception e) {
            log.warn("extractStructuredKnowledge LLM call failed, falling back to raw text: {}", e.getMessage());
            return String.format("故障标题：%s。根因分析：%s；解决方案：%s；经验总结：%s",
                    faultTitle, rootCause, solution, lessonsLearned);
        }
    }

    private String extractJsonArray(String response) {
        if (response == null) {
            return "[]";
        }
        int start = response.indexOf('[');
        int end = response.lastIndexOf(']');
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }
        return "[]";
    }

    private List<String> parseStepsFromResponse(String response, int maxSteps) {
        List<String> steps = new ArrayList<>();
        String[] lines = response.split("\\r?\\n");

        for (String line : lines) {
            if (steps.size() >= maxSteps) {
                break;
            }
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            // 移除可能的编号
            line = line.replaceAll("^[\\d]+[.、]\\s*", "");
            line = line.replaceAll("^[-•*]\\s*", "");

            if (line.length() >= 5 && line.length() <= 100) {
                steps.add(line);
            }
        }

        log.info("Extracted {} steps from LLM response", steps.size());
        return steps;
    }
}

package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.config.DashScopeConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * 语音识别服务
 * 使用阿里云DashScope Paraformer模型实现语音转文字
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpeechRecognitionService {

    private final DashScopeConfig dashScopeConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    private static final String ASR_API_URL = "https://dashscope.aliyuncs.com/api/v1/services/audio/asr/transcription";
    private static final String ASR_MODEL = "paraformer-realtime-v2";

    /**
     * 语音转文字
     * @param audioBase64 音频文件的Base64编码
     * @param audioFormat 音频格式 (pcm, wav, mp3, m4a等)
     * @return 识别出的文字
     */
    public String transcribe(String audioBase64, String audioFormat) {
        String apiKey = dashScopeConfig.getApiKey();
        
        if (apiKey == null || apiKey.isEmpty()) {
            log.warn("DashScope API Key 未配置，使用模拟结果");
            return "语音识别功能暂不可用，请配置DashScope API Key";
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            // 构建请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", ASR_MODEL);
            
            Map<String, Object> input = new HashMap<>();
            // 使用base64格式传入音频数据
            String mimeType = getMimeType(audioFormat);
            input.put("audio", "data:" + mimeType + ";base64," + audioBase64);
            requestBody.put("input", input);

            Map<String, Object> parameters = new HashMap<>();
            parameters.put("language_hints", List.of("zh", "en")); // 支持中英文
            requestBody.put("parameters", parameters);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
            
            log.info("调用DashScope ASR API: model={}", ASR_MODEL);
            ResponseEntity<String> response = restTemplate.exchange(
                    ASR_API_URL,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                log.info("DashScope ASR API 响应成功");
                return parseASRResponse(response.getBody());
            } else {
                log.error("DashScope ASR API 调用失败: {}", response.getStatusCode());
                return "语音识别失败";
            }

        } catch (Exception e) {
            log.error("调用DashScope ASR API异常", e);
            return "语音识别异常: " + e.getMessage();
        }
    }

    /**
     * 从文件路径读取音频并转文字
     */
    public String transcribeFromFile(String filePath) {
        try {
            Path audioPath = Paths.get(filePath);
            if (!Files.exists(audioPath)) {
                log.error("音频文件不存在: {}", filePath);
                return "音频文件不存在";
            }

            byte[] audioBytes = Files.readAllBytes(audioPath);
            String base64 = Base64.getEncoder().encodeToString(audioBytes);
            
            // 获取音频格式
            String fileName = audioPath.getFileName().toString();
            String format = fileName.substring(fileName.lastIndexOf(".") + 1);
            
            return transcribe(base64, format);
        } catch (IOException e) {
            log.error("读取音频文件失败", e);
            return "读取音频文件失败";
        }
    }

    /**
     * 解析ASR API响应
     */
    private String parseASRResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode output = root.path("output");
            
            // 获取识别结果
            if (output.has("results")) {
                JsonNode results = output.get("results");
                StringBuilder text = new StringBuilder();
                for (JsonNode result : results) {
                    if (result.has("transcription_text")) {
                        text.append(result.get("transcription_text").asText());
                    }
                }
                return text.toString();
            }
            
            // 尝试其他格式
            if (output.has("text")) {
                return output.get("text").asText();
            }
            
            if (output.has("transcription")) {
                return output.get("transcription").asText();
            }

            log.warn("无法解析ASR响应格式");
            return "无法解析识别结果";
        } catch (Exception e) {
            log.error("解析ASR响应失败", e);
            return "解析识别结果失败";
        }
    }

    /**
     * 获取音频MIME类型
     */
    private String getMimeType(String format) {
        return switch (format.toLowerCase()) {
            case "mp3" -> "audio/mpeg";
            case "m4a" -> "audio/mp4";
            case "wav" -> "audio/wav";
            case "pcm" -> "audio/pcm";
            case "ogg" -> "audio/ogg";
            case "flac" -> "audio/flac";
            default -> "audio/wav";
        };
    }
}

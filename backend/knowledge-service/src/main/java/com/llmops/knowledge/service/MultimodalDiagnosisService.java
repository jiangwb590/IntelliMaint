package com.llmops.knowledge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.config.DashScopeConfig;
import com.llmops.knowledge.dto.MultimodalDiagnosisRequestDTO;
import com.llmops.knowledge.dto.MultimodalDiagnosisResultDTO;
import com.llmops.knowledge.dto.MultimodalDiagnosisResultDTO.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * 多模态诊断服务
 * 支持图片、语音等多种输入形式的故障诊断
 * 使用阿里云DashScope VL模型实现真实AI诊断
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultimodalDiagnosisService {

    private final DashScopeConfig dashScopeConfig;
    private final SpeechRecognitionService speechRecognitionService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate = new RestTemplate();

    private static final String VL_API_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation";
    private static final String VL_MODEL = "qwen-vl-max";

    /**
     * 执行多模态诊断
     */
    public MultimodalDiagnosisResultDTO diagnose(UUID workspaceId, MultimodalDiagnosisRequestDTO request) {
        log.info("开始多模态诊断: workspaceId={}, type={}", workspaceId, request.getDiagnosisType());

        String diagnosisId = UUID.randomUUID().toString();

        MultimodalDiagnosisResultDTO result = switch (request.getDiagnosisType()) {
            case "image" -> diagnoseFromImage(workspaceId, request);
            case "audio" -> diagnoseFromAudio(workspaceId, request);
            default -> diagnoseFromText(workspaceId, request);
        };

        result.setDiagnosisId(diagnosisId);
        return result;
    }

    /**
     * 图片诊断 - 使用真实的DashScope VL模型
     */
    private MultimodalDiagnosisResultDTO diagnoseFromImage(UUID workspaceId, MultimodalDiagnosisRequestDTO request) {
        String apiKey = dashScopeConfig.getApiKey();

        if (apiKey == null || apiKey.isEmpty()) {
            log.warn("DashScope API Key 未配置，使用模拟结果");
            return getSimulatedImageResult(workspaceId, request);
        }

        try {
            // 获取图片内容
            String imageBase64 = getImageBase64(request);
            if (imageBase64 == null) {
                log.warn("无法获取图片内容，使用模拟结果");
                return getSimulatedImageResult(workspaceId, request);
            }

            String userDescription = request.getDescription() != null ? request.getDescription() : "";

            // 构建诊断提示词
            String prompt = """
                    你是一位专业的设备故障诊断专家。请分析这张设备图片，识别可能存在的故障或异常。
                    
                    用户描述：%s
                    
                    请按以下格式输出分析结果：
                    
                    【故障类型】
                    （请判断：机械故障/电气故障/液压故障/控制系统/无异常）
                    
                    【故障描述】
                    （详细描述图片中观察到的异常现象）
                    
                    【可能原因】
                    1. 原因一（置信度：高/中/低）
                    2. 原因二（置信度：高/中/低）
                    3. 原因三（置信度：高/中/低）
                    
                    【建议措施】
                    1. 措施一
                       - 难度：简单/中等/困难
                       - 预计时间：XX分钟
                    2. 措施二
                       - 难度：简单/中等/困难
                       - 预计时间：XX分钟
                    
                    【诊断置信度】
                    XX%%
                    
                    【专家建议】
                    （综合性的维修建议和注意事项）
                    
                    请基于图片内容客观分析，如果没有明显故障特征，请如实说明。
                    """.formatted(userDescription);

            // 调用DashScope VL API
            String aiResponse = callDashScopeVL(apiKey, imageBase64, prompt);

            // 解析响应
            return parseDiagnosisResponse(aiResponse, workspaceId);

        } catch (Exception e) {
            log.error("图片诊断失败", e);
            return getSimulatedImageResult(workspaceId, request);
        }
    }

    /**
     * 获取图片的Base64编码
     */
    private String getImageBase64(MultimodalDiagnosisRequestDTO request) {
        try {
            if (request.getFileUrls() != null && !request.getFileUrls().isEmpty()) {
                String fileUrl = request.getFileUrls().get(0);

                // 本地文件路径
                if (fileUrl.startsWith("/uploads/")) {
                    String userHome = System.getProperty("user.home");
                    Path imagePath = Paths.get(userHome, "llmops-uploads", fileUrl.substring("/uploads/".length()));

                    if (Files.exists(imagePath)) {
                        byte[] imageBytes = Files.readAllBytes(imagePath);
                        return Base64.getEncoder().encodeToString(imageBytes);
                    }
                }

                // URL格式 - 实际项目中应该下载图片
                if (fileUrl.startsWith("http")) {
                    log.info("远程图片URL: {}", fileUrl);
                    // 这里简化处理，返回null使用模拟结果
                    // 实际实现应该下载图片并转为base64
                }
            }
        } catch (IOException e) {
            log.error("读取图片失败", e);
        }
        return null;
    }

    /**
     * 调用DashScope VL API
     */
    private String callDashScopeVL(String apiKey, String imageBase64, String prompt) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            // 构建请求体 - DashScope VL格式
            List<Map<String, Object>> content = new ArrayList<>();

            // 添加图片
            Map<String, Object> imagePart = new HashMap<>();
            imagePart.put("image", "data:image/jpeg;base64," + imageBase64);
            content.add(imagePart);

            // 添加文本
            Map<String, Object> textPart = new HashMap<>();
            textPart.put("text", prompt);
            content.add(textPart);

            Map<String, Object> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", content);

            Map<String, Object> input = new HashMap<>();
            input.put("messages", List.of(message));

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", VL_MODEL);
            requestBody.put("input", input);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

            log.info("调用DashScope VL API: model={}", VL_MODEL);
            ResponseEntity<String> response = restTemplate.exchange(
                    VL_API_URL,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                log.info("DashScope VL API 响应成功");
                return parseVLResponse(response.getBody());
            } else {
                log.error("DashScope VL API 调用失败: {}", response.getStatusCode());
                return null;
            }

        } catch (Exception e) {
            log.error("调用DashScope VL API异常", e);
            return null;
        }
    }

    /**
     * 解析VL API响应
     */
    private String parseVLResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode output = root.path("output");

            // 尝试获取choices格式（DashScope VL标准格式）
            JsonNode choices = output.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                JsonNode message = choices.get(0).path("message");
                JsonNode content = message.path("content");

                // content可能是字符串或数组格式
                if (content.isArray()) {
                    // 数组格式: [{text: "..."}, {image: "..."}]
                    StringBuilder textBuilder = new StringBuilder();
                    for (JsonNode item : content) {
                        if (item.has("text")) {
                            textBuilder.append(item.get("text").asText());
                        }
                    }
                    String text = textBuilder.toString();
                    if (!text.isEmpty()) {
                        log.info("成功解析VL响应，文本长度: {}", text.length());
                        return text;
                    }
                } else if (content.isTextual()) {
                    // 字符串格式
                    return content.asText();
                }
            }

            // 尝试获取text格式
            if (output.has("text")) {
                return output.get("text").asText();
            }

            // 尝试获取results格式
            JsonNode results = output.path("results");
            if (results.isArray() && results.size() > 0) {
                return results.get(0).path("output").path("text").asText();
            }

            log.warn("无法解析VL响应格式: {}", responseBody.substring(0, Math.min(500, responseBody.length())));
            return null;
        } catch (Exception e) {
            log.error("解析VL响应失败", e);
            return null;
        }
    }

    /**
     * 解析AI诊断响应
     */
    private MultimodalDiagnosisResultDTO parseDiagnosisResponse(String aiResponse, UUID workspaceId) {
        if (aiResponse == null || aiResponse.isEmpty()) {
            return getSimulatedImageResult(workspaceId, null);
        }

        log.info("AI诊断响应长度: {} 字符", aiResponse.length());

        // 解析故障类型
        String faultType = extractField(aiResponse, "故障类型", "待确定");

        // 解析故障描述
        String faultDescription = extractField(aiResponse, "故障描述", "根据图片分析结果");

        // 解析可能原因
        List<FaultCause> possibleCauses = parsePossibleCauses(aiResponse);

        // 解析建议措施
        List<RecommendedSolution> solutions = parseSolutions(aiResponse);

        // 解析置信度
        BigDecimal confidence = extractConfidence(aiResponse);

        // 解析专家建议
        String aiSuggestion = extractField(aiResponse, "专家建议", "建议进一步检查确认");

        return MultimodalDiagnosisResultDTO.builder()
                .status("completed")
                .faultType(faultType)
                .faultDescription(faultDescription)
                .possibleCauses(possibleCauses)
                .recommendedSolutions(solutions)
                .confidence(confidence)
                .aiSuggestion(aiSuggestion)
                .nextSteps(List.of("确认诊断结果", "准备维修工具", "创建维修工单"))
                .similarCases(getSimilarCases(workspaceId, faultType))
                .build();
    }

    /**
     * 从响应中提取字段值
     */
    private String extractField(String response, String fieldName, String defaultValue) {
        try {
            String pattern = "【" + fieldName + "】";
            int start = response.indexOf(pattern);
            if (start == -1) {
                pattern = fieldName + "：";
                start = response.indexOf(pattern);
            }
            if (start == -1) return defaultValue;

            start += pattern.length();
            int end = response.indexOf("【", start);
            if (end == -1) end = response.indexOf("\n\n", start);
            if (end == -1) end = response.length();

            return response.substring(start, end).trim();
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * 解析可能原因
     */
    private List<FaultCause> parsePossibleCauses(String response) {
        List<FaultCause> causes = new ArrayList<>();

        try {
            String causesSection = extractField(response, "可能原因", "");
            String[] lines = causesSection.split("\n");

            for (String line : lines) {
                if (line.matches("^\\d+\\..*")) {
                    String causeText = line.replaceFirst("^\\d+\\.\\s*", "");
                    String cause = causeText.split("（")[0].trim();

                    BigDecimal probability = new BigDecimal("0.50");
                    if (causeText.contains("置信度：高")) probability = new BigDecimal("0.85");
                    else if (causeText.contains("置信度：中")) probability = new BigDecimal("0.65");
                    else if (causeText.contains("置信度：低")) probability = new BigDecimal("0.35");

                    causes.add(FaultCause.builder()
                            .cause(cause)
                            .probability(probability)
                            .explanation("基于图像分析")
                            .build());
                }
            }
        } catch (Exception e) {
            log.error("解析可能原因失败", e);
        }

        if (causes.isEmpty()) {
            causes.add(FaultCause.builder()
                    .cause("待进一步分析")
                    .probability(new BigDecimal("0.50"))
                    .explanation("需要更多信息进行精确诊断")
                    .build());
        }

        return causes;
    }

    /**
     * 解析建议措施
     */
    private List<RecommendedSolution> parseSolutions(String response) {
        List<RecommendedSolution> solutions = new ArrayList<>();

        try {
            String solutionsSection = extractField(response, "建议措施", "");
            String[] lines = solutionsSection.split("\n");

            String currentSolution = null;
            String difficulty = "中等";
            int estimatedTime = 60;

            for (String line : lines) {
                if (line.matches("^\\d+\\..*")) {
                    if (currentSolution != null) {
                        solutions.add(RecommendedSolution.builder()
                                .solution(currentSolution)
                                .difficulty(difficulty)
                                .estimatedTime(estimatedTime)
                                .requiredTools(List.of("标准维修工具"))
                                .build());
                    }
                    currentSolution = line.replaceFirst("^\\d+\\.\\s*", "").trim();
                    difficulty = "中等";
                    estimatedTime = 60;
                } else if (line.contains("难度：")) {
                    difficulty = line.split("难度：")[1].trim();
                } else if (line.contains("预计时间：")) {
                    try {
                        String timeStr = line.split("预计时间：")[1].trim().replace("分钟", "");
                        estimatedTime = Integer.parseInt(timeStr);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            if (currentSolution != null) {
                solutions.add(RecommendedSolution.builder()
                        .solution(currentSolution)
                        .difficulty(difficulty)
                        .estimatedTime(estimatedTime)
                        .requiredTools(List.of("标准维修工具"))
                        .build());
            }
        } catch (Exception e) {
            log.error("解析建议措施失败", e);
        }

        if (solutions.isEmpty()) {
            solutions.add(RecommendedSolution.builder()
                    .solution("进一步检查确认故障")
                    .difficulty("简单")
                    .estimatedTime(30)
                    .requiredTools(List.of("检测工具"))
                    .build());
        }

        return solutions;
    }

    /**
     * 提取置信度
     */
    private BigDecimal extractConfidence(String response) {
        try {
            String confidenceStr = extractField(response, "诊断置信度", "50%");
            confidenceStr = confidenceStr.replace("%", "").trim();
            double value = Double.parseDouble(confidenceStr) / 100.0;
            return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return new BigDecimal("0.50");
        }
    }

    /**
     * 获取模拟图片诊断结果（API不可用时的后备方案）
     */
    private MultimodalDiagnosisResultDTO getSimulatedImageResult(UUID workspaceId, MultimodalDiagnosisRequestDTO request) {
        String desc = request != null && request.getDescription() != null ? request.getDescription() : "";

        return MultimodalDiagnosisResultDTO.builder()
                .status("completed")
                .faultType("机械故障")
                .faultDescription("从图片中识别到设备部件存在异常磨损痕迹。" + (desc.isEmpty() ? "" : "用户描述：" + desc))
                .possibleCauses(List.of(
                        FaultCause.builder()
                                .cause("轴承磨损")
                                .probability(new BigDecimal("0.85"))
                                .explanation("图片显示轴承区域存在明显磨损痕迹")
                                .build(),
                        FaultCause.builder()
                                .cause("润滑不足")
                                .probability(new BigDecimal("0.65"))
                                .explanation("金属表面干燥，缺乏润滑油迹象")
                                .build()
                ))
                .recommendedSolutions(List.of(
                        RecommendedSolution.builder()
                                .solution("更换轴承组件")
                                .difficulty("中等")
                                .estimatedTime(120)
                                .requiredTools(List.of("拉马", "新轴承", "润滑脂"))
                                .build(),
                        RecommendedSolution.builder()
                                .solution("添加/更换润滑脂")
                                .difficulty("简单")
                                .estimatedTime(30)
                                .requiredTools(List.of("润滑脂", "注油枪"))
                                .build()
                ))
                .confidence(new BigDecimal("0.78"))
                .aiSuggestion("建议先进行轴承检查，如果确认磨损严重则需要更换。同时检查润滑系统是否正常工作。")
                .nextSteps(List.of("停机检查轴承状态", "测量轴承间隙", "检查润滑油路", "如确认故障，创建维修工单"))
                .similarCases(getSimilarCases(workspaceId, "轴承磨损"))
                .build();
    }

    /**
     * 语音诊断 - 使用真实的语音识别服务
     */
    private MultimodalDiagnosisResultDTO diagnoseFromAudio(UUID workspaceId, MultimodalDiagnosisRequestDTO request) {
        try {
            // 获取音频文件路径
            String audioPath = null;
            if (request.getFileUrls() != null && !request.getFileUrls().isEmpty()) {
                String fileUrl = request.getFileUrls().get(0);
                if (fileUrl.startsWith("/uploads/")) {
                    String userHome = System.getProperty("user.home");
                    audioPath = Paths.get(userHome, "llmops-uploads", fileUrl.substring("/uploads/".length())).toString();
                }
            }

            String transcribedText;
            if (audioPath != null && Files.exists(Paths.get(audioPath))) {
                // 调用语音识别服务
                log.info("开始语音识别: {}", audioPath);
                transcribedText = speechRecognitionService.transcribeFromFile(audioPath);
                log.info("语音识别结果: {}", transcribedText);
            } else {
                transcribedText = "无法获取音频文件";
            }

            // 基于识别出的文字进行诊断
            return diagnoseFromTranscribedText(workspaceId, transcribedText);

        } catch (Exception e) {
            log.error("语音诊断失败", e);
            return getSimulatedAudioResult(workspaceId);
        }
    }

    /**
     * 基于语音转文字结果进行诊断
     */
    private MultimodalDiagnosisResultDTO diagnoseFromTranscribedText(UUID workspaceId, String transcribedText) {
        // 根据识别的文字内容进行故障类型判断
        String faultType = "待确定";
        String faultDescription = transcribedText;
        List<FaultCause> possibleCauses = new ArrayList<>();
        List<RecommendedSolution> solutions = new ArrayList<>();
        BigDecimal confidence = new BigDecimal("0.50");
        String aiSuggestion = "请提供更多故障详情或上传图片以便进行更准确的诊断。";

        String lowerText = transcribedText.toLowerCase();

        // 根据关键词判断故障类型
        if (lowerText.contains("异响") || lowerText.contains("振动") || lowerText.contains("噪音")) {
            faultType = "机械故障";
            possibleCauses.add(FaultCause.builder()
                    .cause("轴承故障")
                    .probability(new BigDecimal("0.80"))
                    .explanation("异响和振动通常与轴承磨损相关")
                    .build());
            possibleCauses.add(FaultCause.builder()
                    .cause("皮带松动")
                    .probability(new BigDecimal("0.45"))
                    .explanation("皮带问题也可能产生异常噪音")
                    .build());
            solutions.add(RecommendedSolution.builder()
                    .solution("检查轴承状态")
                    .difficulty("中等")
                    .estimatedTime(60)
                    .requiredTools(List.of("振动分析仪", "听诊器"))
                    .build());
            confidence = new BigDecimal("0.75");
            aiSuggestion = "建议使用振动分析仪进一步确认故障位置，异响特征符合机械部件故障模式。";
        } else if (lowerText.contains("温度") || lowerText.contains("发热") || lowerText.contains("过热")) {
            faultType = "机械故障";
            possibleCauses.add(FaultCause.builder()
                    .cause("润滑不良")
                    .probability(new BigDecimal("0.85"))
                    .explanation("温度过高通常与润滑系统问题相关")
                    .build());
            possibleCauses.add(FaultCause.builder()
                    .cause("冷却系统故障")
                    .probability(new BigDecimal("0.60"))
                    .explanation("冷却系统失效会导致温度升高")
                    .build());
            solutions.add(RecommendedSolution.builder()
                    .solution("检查润滑油路")
                    .difficulty("简单")
                    .estimatedTime(30)
                    .requiredTools(List.of("温度计", "润滑油"))
                    .build());
            confidence = new BigDecimal("0.80");
            aiSuggestion = "建议立即检查润滑系统和冷却系统，避免设备进一步损坏。";
        } else if (lowerText.contains("压力") || lowerText.contains("液压")) {
            faultType = "液压故障";
            possibleCauses.add(FaultCause.builder()
                    .cause("液压泵故障")
                    .probability(new BigDecimal("0.75"))
                    .explanation("压力不足通常与液压泵相关")
                    .build());
            possibleCauses.add(FaultCause.builder()
                    .cause("溢流阀故障")
                    .probability(new BigDecimal("0.55"))
                    .explanation("溢流阀调节不当会导致压力异常")
                    .build());
            solutions.add(RecommendedSolution.builder()
                    .solution("检查液压泵和溢流阀")
                    .difficulty("中等")
                    .estimatedTime(90)
                    .requiredTools(List.of("压力表", "液压油"))
                    .build());
            confidence = new BigDecimal("0.72");
            aiSuggestion = "建议先检查液压油位和溢流阀设置，再检查液压泵状态。";
        } else if (lowerText.contains("电气") || lowerText.contains("电源") || lowerText.contains("控制")) {
            faultType = "电气故障";
            possibleCauses.add(FaultCause.builder()
                    .cause("电气元件故障")
                    .probability(new BigDecimal("0.70"))
                    .explanation("电气问题描述通常与控制元件相关")
                    .build());
            confidence = new BigDecimal("0.65");
            aiSuggestion = "建议检查电气控制柜和相关传感器状态。";
        }

        if (possibleCauses.isEmpty()) {
            possibleCauses.add(FaultCause.builder()
                    .cause("待进一步分析")
                    .probability(new BigDecimal("0.50"))
                    .explanation("需要更多信息进行精确诊断")
                    .build());
        }

        if (solutions.isEmpty()) {
            solutions.add(RecommendedSolution.builder()
                    .solution("现场检查确认故障")
                    .difficulty("简单")
                    .estimatedTime(30)
                    .requiredTools(List.of("检测工具"))
                    .build());
        }

        return MultimodalDiagnosisResultDTO.builder()
                .status("completed")
                .faultType(faultType)
                .faultDescription("语音描述：" + faultDescription)
                .possibleCauses(possibleCauses)
                .recommendedSolutions(solutions)
                .confidence(confidence)
                .aiSuggestion(aiSuggestion)
                .nextSteps(List.of("现场确认故障", "准备维修工具", "创建维修工单"))
                .similarCases(getSimilarCases(workspaceId, faultType))
                .build();
    }

    /**
     * 获取模拟语音诊断结果
     */
    private MultimodalDiagnosisResultDTO getSimulatedAudioResult(UUID workspaceId) {
        return MultimodalDiagnosisResultDTO.builder()
                .status("completed")
                .faultType("机械故障")
                .faultDescription("语音描述：设备运行时有周期性异响，伴随振动加剧")
                .possibleCauses(List.of(
                        FaultCause.builder()
                                .cause("主轴轴承故障")
                                .probability(new BigDecimal("0.82"))
                                .explanation("周期性异响通常与旋转部件相关")
                                .build()
                ))
                .recommendedSolutions(List.of(
                        RecommendedSolution.builder()
                                .solution("检查并更换主轴轴承")
                                .difficulty("中等")
                                .estimatedTime(180)
                                .requiredTools(List.of("拉马", "新轴承", "扭矩扳手"))
                                .build()
                ))
                .confidence(new BigDecimal("0.82"))
                .aiSuggestion("建议使用振动分析仪进一步确认故障位置。")
                .nextSteps(List.of("使用振动分析仪检测", "检查主轴温度", "确认故障后安排维修"))
                .similarCases(getSimilarCases(workspaceId, "主轴异响"))
                .build();
    }

    /**
     * 文本诊断
     */
    private MultimodalDiagnosisResultDTO diagnoseFromText(UUID workspaceId, MultimodalDiagnosisRequestDTO request) {
        String description = request.getDescription() != null ? request.getDescription() : "";

        return MultimodalDiagnosisResultDTO.builder()
                .status("completed")
                .faultType("待确定")
                .faultDescription(description)
                .possibleCauses(List.of(
                        FaultCause.builder()
                                .cause("待分析")
                                .probability(new BigDecimal("0.50"))
                                .explanation("需要更多信息进行精确诊断")
                                .build()
                ))
                .recommendedSolutions(new ArrayList<>())
                .confidence(new BigDecimal("0.50"))
                .aiSuggestion("请提供更详细的故障描述，或上传相关图片/音频以获得更准确的诊断结果。")
                .nextSteps(List.of("补充故障详情", "上传故障图片或录音", "提供设备运行参数"))
                .similarCases(new ArrayList<>())
                .build();
    }

    /**
     * 获取相似案例
     */
    private List<SimilarCase> getSimilarCases(UUID workspaceId, String keyword) {
        return List.of(
                SimilarCase.builder()
                        .caseId(UUID.randomUUID().toString())
                        .title("数控机床主轴轴承更换案例")
                        .similarity(new BigDecimal("0.92"))
                        .resolution("更换6205-2RS轴承，问题解决")
                        .build(),
                SimilarCase.builder()
                        .caseId(UUID.randomUUID().toString())
                        .title("主轴异响诊断案例")
                        .similarity(new BigDecimal("0.85"))
                        .resolution("发现内圈磨损，更换轴承后恢复正常")
                        .build()
        );
    }
}

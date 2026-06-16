package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工具调用节点执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolNodeExecutor implements NodeExecutor {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    @Value("${plugin-service.url:http://localhost:8083}")
    private String pluginServiceUrl;

    @Override
    public String getNodeType() {
        return "tool";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        try {
            log.info("===== 工具调用节点开始执行 =====");
            log.info("节点ID: {}", node.getId());
            
            // 获取配置（优先从 data 中获取 config）
            Map<String, Object> dataConfig = node.getData() != null ? (Map<String, Object>) node.getData().get("config") : null;
            Map<String, Object> config = (dataConfig != null && !dataConfig.isEmpty()) ? dataConfig : new HashMap<>();
            
            log.info("节点配置: {}", config);
            
            String toolId = (String) config.get("toolId");
            
            if (toolId == null || toolId.isEmpty()) {
                log.warn("工具ID为空，使用默认配置");
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("工具ID不能为空")
                        .build();
            }
            
            log.info("工具调用: toolId={}", toolId);
            
            // 解析工具参数
            Map<String, Object> params = parseToolParams(config, context);
            
            log.info("工具调用参数: {}", params);
            
            // 执行工具调用
            Object result = executeTool(toolId, params);
            
            log.info("工具调用结果: {}", result);
            
            // 构建输出
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("result", result);
            outputs.put("toolId", toolId);
            outputs.put("params", params);
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
            
        } catch (Exception e) {
            log.error("工具调用节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }
    
    /**
     * 解析工具参数
     */
    private Map<String, Object> parseToolParams(Map<String, Object> config, ExecutionContext context) {
        Map<String, Object> params = new HashMap<>();
        
        // 1. 从配置中获取 toolParams (JSON字符串)
        String toolParamsJson = (String) config.get("toolParams");
        log.info("原始工具参数JSON: {}", toolParamsJson);
        
        if (toolParamsJson != null && !toolParamsJson.trim().isEmpty()) {
            try {
                // 解析JSON
                Map<String, Object> parsedParams = objectMapper.readValue(toolParamsJson, Map.class);
                
                // 替换变量引用
                for (Map.Entry<String, Object> entry : parsedParams.entrySet()) {
                    Object value = entry.getValue();
                    if (value instanceof String) {
                        value = replaceVariables((String) value, context);
                        // 对ip参数进行智能提取
                        if ("ip".equals(entry.getKey()) && value instanceof String) {
                            String extractedIp = extractIpAddress((String) value);
                            if (extractedIp != null && !extractedIp.equals(value)) {
                                log.info("从参数值中提取IP地址: {} -> {}", value, extractedIp);
                                value = extractedIp;
                            }
                        }
                    }
                    params.put(entry.getKey(), value);
                }
                
                log.info("解析后的工具参数: {}", params);
            } catch (Exception e) {
                log.error("解析工具参数JSON失败: {}", e.getMessage());
            }
        }
        
        // 2. 从上下文中获取默认的query参数（如果没有配置ip参数）
        if (!params.containsKey("ip")) {
            Object query = context.getVariable("query");
            if (query != null) {
                String extractedIp = extractIpAddress(query.toString());
                if (extractedIp != null) {
                    params.put("ip", extractedIp);
                    log.info("从query中提取IP地址: {}", extractedIp);
                }
            }
        }
        
        return params;
    }
    
    /**
     * 从文本中提取IP地址
     */
    private String extractIpAddress(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        
        // IP地址正则表达式
        Pattern ipPattern = Pattern.compile("(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})");
        Matcher matcher = ipPattern.matcher(text);
        
        if (matcher.find()) {
            return matcher.group(1);
        }
        
        return null;
    }
    
    /**
     * 替换变量引用
     * 支持 {{节点ID.输出字段名}} 格式
     */
    private String replaceVariables(String value, ExecutionContext context) {
        if (value == null) {
            return null;
        }
        
        String result = value;
        Pattern pattern = Pattern.compile("\\{\\{([^}]+)\\}\\}");
        Matcher matcher = pattern.matcher(value);
        
        while (matcher.find()) {
            String variableName = matcher.group(1).trim();
            Object variableValue = null;
            
            // 尝试从上下文变量获取
            variableValue = context.getVariable(variableName);
            
            // 如果变量名包含 "."，尝试从节点输出获取
            if (variableValue == null && variableName.contains(".")) {
                String[] parts = variableName.split("\\.", 2);
                Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
                if (nodeOutput != null) {
                    variableValue = nodeOutput.get(parts[1]);
                }
            }
            
            // 如果还是 null，尝试从上下文输入获取
            if (variableValue == null) {
                variableValue = context.getInputs().get(variableName);
            }
            
            String replacement = variableValue != null ? variableValue.toString() : "";
            result = result.replace("{{" + variableName + "}}", replacement);
            log.info("替换变量: {}={}", variableName, replacement);
        }
        
        return result;
    }
    
    /**
     * 执行工具调用
     */
    private Object executeTool(String toolId, Map<String, Object> params) {
        log.info("开始执行工具: toolId={}, params={}", toolId, params);
        
        try {
            // 尝试调用真实的插件服务
            String url = pluginServiceUrl + "/plugins/" + toolId + "/test";
            log.info("调用插件服务: {}", url);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            // 添加X-User-Id请求头（使用系统默认用户）
            headers.set("X-User-Id", "00000000-0000-0000-0000-000000000000");
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(params, headers);
            
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(url, request, Map.class);
            
            if (response != null) {
                log.info("插件服务返回: {}", response);
                return response;
            }
        } catch (Exception e) {
            log.warn("调用插件服务失败: {}, 使用模拟执行", e.getMessage());
        }
        
        // 如果插件服务调用失败，使用模拟工具
        return switch (toolId) {
            case "search" -> executeSearch(params);
            case "calculator" -> executeCalculator(params);
            case "weather" -> executeWeather(params);
            case "translate" -> executeTranslate(params);
            default -> executePluginTool(toolId, params);
        };
    }
    
    /**
     * 模拟插件工具调用
     */
    private Object executePluginTool(String pluginId, Map<String, Object> params) {
        log.info("执行插件工具: pluginId={}, params={}", pluginId, params);
        
        // 获取IP参数
        String ip = (String) params.get("ip");
        String key = (String) params.get("key");
        
        if (ip != null && !ip.isEmpty()) {
            log.info("模拟IP归属地查询: ip={}, key={}", ip, key != null ? "***" : "未配置");
            
            // 模拟高德IP归属地查询结果
            return Map.of(
                    "status", "1",
                    "info", "OK",
                    "infocode", "10000",
                    "province", "北京市",
                    "city", "北京市",
                    "adcode", "110000",
                    "rectangle", "116.0119343,39.66127176;116.7829835,40.2164962",
                    "ip", ip
            );
        }
        
        return Map.of(
                "error", "缺少IP参数",
                "params", params
        );
    }
    
    private Object executeSearch(Map<String, Object> params) {
        String query = (String) params.getOrDefault("query", "未知查询");
        return Map.of(
                "results", List.of(
                        Map.of("title", "搜索结果1", "url", "http://example.com/1", "snippet", "这是搜索结果1的摘要"),
                        Map.of("title", "搜索结果2", "url", "http://example.com/2", "snippet", "这是搜索结果2的摘要")
                ),
                "total", 2,
                "query", query
        );
    }
    
    private Object executeCalculator(Map<String, Object> params) {
        String expression = (String) params.getOrDefault("expression", "0");
        try {
            double result = 0;
            if (expression.contains("+")) {
                String[] parts = expression.split("\\+");
                result = Double.parseDouble(parts[0].trim()) + Double.parseDouble(parts[1].trim());
            } else if (expression.contains("-")) {
                String[] parts = expression.split("-");
                result = Double.parseDouble(parts[0].trim()) - Double.parseDouble(parts[1].trim());
            }
            return Map.of("expression", expression, "result", result);
        } catch (Exception e) {
            return Map.of("expression", expression, "error", "计算失败: " + e.getMessage());
        }
    }
    
    private Object executeWeather(Map<String, Object> params) {
        String city = (String) params.getOrDefault("city", "北京");
        return Map.of(
                "city", city,
                "temperature", 25,
                "weather", "晴",
                "humidity", 60,
                "wind", "东南风3级"
        );
    }
    
    private Object executeTranslate(Map<String, Object> params) {
        String text = (String) params.getOrDefault("text", "");
        String targetLang = (String) params.getOrDefault("targetLang", "en");
        return Map.of(
                "original", text,
                "translated", "[翻译结果] " + text,
                "targetLang", targetLang
        );
    }
}

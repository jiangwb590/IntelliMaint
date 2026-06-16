package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTTP请求节点执行器
 * 支持发送HTTP请求并处理响应
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HttpNodeExecutor implements NodeExecutor {

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getNodeType() {
        return "http";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== HTTP请求节点开始执行 =====");
        log.info("节点ID: {}", node.getId());
        
        // 获取配置
        Map<String, Object> dataConfig = node.getData() != null ? 
            (Map<String, Object>) node.getData().get("config") : null;
        Map<String, Object> config = (dataConfig != null && !dataConfig.isEmpty()) ? dataConfig : new HashMap<>();
        
        log.info("节点配置: {}", config);
        
        try {
            // 获取请求配置
            String method = (String) config.getOrDefault("method", "GET");
            String url = (String) config.get("url");
            Map<String, String> headers = (Map<String, String>) config.get("headers");
            Object body = config.get("body");
            Integer timeout = config.get("timeout") != null ? 
                ((Number) config.get("timeout")).intValue() : 30000;
            
            // 替换URL中的变量
            url = replaceVariables(url, context);
            log.info("请求URL: {}", url);
            log.info("请求方法: {}", method);
            
            if (url == null || url.isEmpty()) {
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("请求URL不能为空")
                        .build();
            }
            
            // 构建请求头
            HttpHeaders httpHeaders = new HttpHeaders();
            httpHeaders.setContentType(MediaType.APPLICATION_JSON);
            
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    String headerValue = replaceVariables(entry.getValue(), context);
                    httpHeaders.set(entry.getKey(), headerValue);
                }
            }
            
            // 构建请求体
            Object requestBody = null;
            if (body != null) {
                if (body instanceof String) {
                    String bodyStr = replaceVariables((String) body, context);
                    try {
                        requestBody = objectMapper.readValue(bodyStr, Map.class);
                    } catch (Exception e) {
                        requestBody = bodyStr;
                    }
                } else if (body instanceof Map) {
                    // 替换Map中的变量
                    Map<String, Object> bodyMap = new HashMap<>();
                    for (Map.Entry<String, Object> entry : ((Map<String, Object>) body).entrySet()) {
                        Object value = entry.getValue();
                        if (value instanceof String) {
                            value = replaceVariables((String) value, context);
                        }
                        bodyMap.put(entry.getKey(), value);
                    }
                    requestBody = bodyMap;
                }
            }
            
            // 创建请求实体
            HttpEntity<?> requestEntity = new HttpEntity<>(requestBody, httpHeaders);
            
            // 发送请求
            long startTime = System.currentTimeMillis();
            ResponseEntity<String> response;
            
            try {
                switch (method.toUpperCase()) {
                    case "GET":
                        response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, String.class);
                        break;
                    case "POST":
                        response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, String.class);
                        break;
                    case "PUT":
                        response = restTemplate.exchange(url, HttpMethod.PUT, requestEntity, String.class);
                        break;
                    case "DELETE":
                        response = restTemplate.exchange(url, HttpMethod.DELETE, requestEntity, String.class);
                        break;
                    case "PATCH":
                        response = restTemplate.exchange(url, HttpMethod.PATCH, requestEntity, String.class);
                        break;
                    default:
                        response = restTemplate.exchange(url, HttpMethod.GET, requestEntity, String.class);
                }
            } catch (Exception e) {
                log.error("HTTP请求失败: {}", e.getMessage());
                return NodeExecutionResult.builder()
                        .success(false)
                        .errorMessage("HTTP请求失败: " + e.getMessage())
                        .build();
            }
            
            long duration = System.currentTimeMillis() - startTime;
            log.info("HTTP请求完成: 状态码={}, 耗时={}ms", response.getStatusCode(), duration);
            
            // 解析响应
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("statusCode", response.getStatusCodeValue());
            outputs.put("duration", duration);
            outputs.put("headers", response.getHeaders().toSingleValueMap());
            
            // 尝试解析响应体为JSON
            String responseBody = response.getBody();
            if (responseBody != null && !responseBody.isEmpty()) {
                try {
                    Object jsonBody = objectMapper.readValue(responseBody, Object.class);
                    outputs.put("body", jsonBody);
                    outputs.put("data", jsonBody);
                } catch (Exception e) {
                    // 如果不是JSON，直接返回字符串
                    outputs.put("body", responseBody);
                    outputs.put("data", responseBody);
                }
            }
            
            // 检查响应状态
            boolean success = response.getStatusCode().is2xxSuccessful();
            
            if (!success) {
                log.warn("HTTP请求返回非成功状态码: {}", response.getStatusCode());
                outputs.put("error", "HTTP请求返回状态码: " + response.getStatusCode());
            }
            
            return NodeExecutionResult.builder()
                    .success(success)
                    .outputs(outputs)
                    .build();
            
        } catch (Exception e) {
            log.error("HTTP请求节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }
    
    /**
     * 替换变量引用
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
            Object variableValue = context.getVariable(variableName);
            
            // 如果变量名包含 "."，尝试从节点输出获取
            if (variableValue == null && variableName.contains(".")) {
                String[] parts = variableName.split("\\.", 2);
                Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
                if (nodeOutput != null) {
                    variableValue = nodeOutput.get(parts[1]);
                }
            }
            
            String replacement = variableValue != null ? variableValue.toString() : "";
            result = result.replace("{{" + variableName + "}}", replacement);
        }
        
        return result;
    }
}

package com.llmops.knowledge.adapter.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.knowledge.adapter.AbstractSensorDataAdapter;
import com.llmops.knowledge.adapter.AdapterException;
import com.llmops.knowledge.adapter.AdapterHealthStatus;
import com.llmops.knowledge.adapter.config.RestApiAdapterConfig;
import com.llmops.knowledge.dto.SensorDataDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * REST API适配器实现
 * 通过HTTP轮询方式从外部API获取传感器数据
 * 
 * 支持功能:
 * - GET/POST请求
 * - 多种认证方式(NONE/BASIC/BEARER/API_KEY/OAUTH2)
 * - 增量查询
 * - 自定义数据映射
 * - 错误重试
 */
@Slf4j
public class RestApiAdapter extends AbstractSensorDataAdapter<RestApiAdapterConfig> {

    public static final String TYPE = "REST_API";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskScheduler scheduler;

    private ScheduledFuture<?> scheduledTask;
    private String currentToken;
    private LocalDateTime tokenExpiry;
    private String lastIncrementalValue;
    private final AtomicInteger consecutiveErrors = new AtomicInteger(0);

    public RestApiAdapter(RestTemplate restTemplate, ObjectMapper objectMapper, ThreadPoolTaskScheduler scheduler) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.scheduler = scheduler;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String getName() {
        return "REST API适配器";
    }

    @Override
    public String getDescription() {
        return "通过HTTP请求从外部API获取传感器数据，支持多种认证方式";
    }

    @Override
    protected void doStart() throws Exception {
        // 初始化认证
        initAuthentication();

        // 启动定时任务
        int intervalSeconds = config.getPollIntervalSeconds() != null ? 
                config.getPollIntervalSeconds() : 60;
        
        scheduledTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                pullAndProcess();
                consecutiveErrors.set(0);
            } catch (Exception e) {
                int errors = consecutiveErrors.incrementAndGet();
                log.error("Failed to pull data from REST API (consecutive errors: {}): {}", 
                        errors, e.getMessage(), e);
                
                // 连续错误超过阈值，停止适配器
                int maxErrors = config.getRetryCount() != null ? config.getRetryCount() : 5;
                if (errors >= maxErrors) {
                    log.error("Too many consecutive errors, stopping adapter: {}", config.getConfigId());
                    stop();
                }
            }
        }, Duration.ofSeconds(intervalSeconds));

        log.info("REST API adapter started: id={}, interval={}s, url={}", 
                config.getConfigId(), intervalSeconds, config.getBaseUrl());
    }

    @Override
    protected void doStop() {
        if (scheduledTask != null) {
            scheduledTask.cancel(false);
            scheduledTask = null;
        }
        log.info("REST API adapter stopped: id={}", config.getConfigId());
    }

    @Override
    public List<SensorDataDTO> pull() throws AdapterException {
        try {
            return doPull();
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, "Pull failed", e);
        }
    }

    private void pullAndProcess() throws AdapterException {
        try {
            List<SensorDataDTO> dataList = pull();
            if (dataList != null && !dataList.isEmpty()) {
                UUID workspaceId = UUID.fromString(config.getWorkspaceId());
                processData(workspaceId, dataList);
            }
        } catch (AdapterException e) {
            // 重新抛出，保留原始原因
            throw e;
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, "Pull failed: " + e.getMessage(), e);
        }
    }

    private List<SensorDataDTO> doPull() throws Exception {
        // 构建请求
        HttpHeaders headers = buildHeaders();
        String requestBody = buildRequestBody();
        HttpEntity<?> entity = new HttpEntity<>(requestBody, headers);

        String url = buildUrl();

        // 发送请求
        HttpMethod method = "POST".equalsIgnoreCase(config.getHttpMethod()) ? 
                HttpMethod.POST : HttpMethod.GET;
        
        log.debug("Sending {} request to: {}", method, url);
        ResponseEntity<String> response;
        
        try {
            response = restTemplate.exchange(url, method, entity, String.class);
            log.debug("Response status: {}, body length: {}", 
                    response.getStatusCode(), 
                    response.getBody() != null ? response.getBody().length() : 0);
        } catch (RestClientException e) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "HTTP request failed: " + e.getMessage(), e);
        }

        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "API returned status: " + response.getStatusCode());
        }

        // 解析响应
        String responseBody = response.getBody();
        if (responseBody == null || responseBody.isEmpty()) {
            return new ArrayList<>();
        }
        
        // 打印响应内容前200字符用于调试
        log.debug("Response body preview: {}", 
                responseBody.substring(0, Math.min(200, responseBody.length())));
        
        return parseResponse(responseBody);
    }

    /**
     * 构建完整URL
     */
    private String buildUrl() {
        String url = config.getBaseUrl();
        
        if (config.getDataEndpoint() != null) {
            url = url.endsWith("/") ? url + config.getDataEndpoint() : url + "/" + config.getDataEndpoint();
        }
        
        // 增量查询参数
        if (lastIncrementalValue != null && url.contains("${lastValue}")) {
            url = url.replace("${lastValue}", lastIncrementalValue);
        }
        
        return url;
    }

    /**
     * 构建请求体
     */
    private String buildRequestBody() {
        if (config.getRequestBodyTemplate() == null) {
            return null;
        }
        
        String body = config.getRequestBodyTemplate();
        
        // 替换增量查询参数
        if (lastIncrementalValue != null) {
            body = body.replace("${lastValue}", lastIncrementalValue);
            body = body.replace("{{lastValue}}", lastIncrementalValue);
        }
        
        // 替换时间参数
        body = body.replace("${currentTime}", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        body = body.replace("${oneHourAgo}", LocalDateTime.now().minusHours(1).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        
        return body;
    }

    /**
     * 构建请求头
     */
    private HttpHeaders buildHeaders() throws AdapterException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        String authType = config.getAuthType() != null ? config.getAuthType() : "NONE";

        switch (authType) {
            case "BASIC":
                String auth = config.getUsername() + ":" + config.getPassword();
                headers.set("Authorization", "Basic " + Base64.getEncoder().encodeToString(auth.getBytes()));
                break;
            case "BEARER":
                ensureValidToken();
                headers.setBearerAuth(currentToken);
                break;
            case "API_KEY":
                String headerName = config.getApiKeyHeader() != null ? config.getApiKeyHeader() : "X-API-Key";
                headers.set(headerName, config.getApiKey());
                break;
            case "OAUTH2":
                ensureValidOAuthToken();
                headers.setBearerAuth(currentToken);
                break;
        }

        return headers;
    }

    /**
     * 初始化认证
     */
    private void initAuthentication() {
        String authType = config.getAuthType() != null ? config.getAuthType() : "NONE";
        
        if ("BEARER".equals(authType) && config.getBearerToken() != null) {
            currentToken = config.getBearerToken();
            tokenExpiry = LocalDateTime.now().plusHours(23); // 提前1小时刷新
        }
    }

    /**
     * 确保Bearer Token有效
     */
    private void ensureValidToken() {
        if (currentToken == null || (tokenExpiry != null && LocalDateTime.now().isAfter(tokenExpiry))) {
            if (config.getBearerToken() != null) {
                currentToken = config.getBearerToken();
                tokenExpiry = LocalDateTime.now().plusHours(23);
            }
        }
    }

    /**
     * 确保OAuth2 Token有效
     */
    private void ensureValidOAuthToken() throws AdapterException {
        if (currentToken == null || (tokenExpiry != null && LocalDateTime.now().isAfter(tokenExpiry))) {
            refreshOAuthToken();
        }
    }

    /**
     * 刷新OAuth2 Token
     */
    private void refreshOAuthToken() throws AdapterException {
        if (config.getOauthTokenUrl() == null || config.getOauthClientId() == null) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "OAuth2 configuration incomplete: tokenUrl and clientId required");
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.setBasicAuth(config.getOauthClientId(), config.getOauthClientSecret());

            String body = "grant_type=client_credentials";
            HttpEntity<String> entity = new HttpEntity<>(body, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                    config.getOauthTokenUrl(), entity, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode tokenResponse = objectMapper.readTree(response.getBody());
                currentToken = tokenResponse.get("access_token").asText();
                int expiresIn = tokenResponse.has("expires_in") ? 
                        tokenResponse.get("expires_in").asInt() : 3600;
                tokenExpiry = LocalDateTime.now().plusSeconds(expiresIn - 60); // 提前1分钟刷新
                log.info("OAuth2 token refreshed, expires in {}s", expiresIn);
            } else {
                throw new AdapterException(config.getConfigId(), TYPE, 
                        "OAuth2 token request failed: " + response.getStatusCode());
            }
        } catch (Exception e) {
            throw new AdapterException(config.getConfigId(), TYPE, 
                    "Failed to refresh OAuth2 token: " + e.getMessage(), e);
        }
    }

    /**
     * 解析响应数据
     */
    private List<SensorDataDTO> parseResponse(String responseBody) throws Exception {
        List<SensorDataDTO> result = new ArrayList<>();
        
        if (responseBody == null || responseBody.isEmpty()) {
            return result;
        }

        JsonNode root = objectMapper.readTree(responseBody);

        // 根据响应数据路径提取数据
        JsonNode dataArray = root;
        if (config.getResponseDataPath() != null && !config.getResponseDataPath().isEmpty()) {
            String[] paths = config.getResponseDataPath().split("\\.");
            for (String path : paths) {
                dataArray = dataArray.path(path);
            }
        }

        // 解析数据数组或单个对象
        if (dataArray.isArray()) {
            for (JsonNode item : dataArray) {
                SensorDataDTO dto = mapToSensorData(item);
                if (dto != null) {
                    result.add(dto);
                }
            }
        } else if (dataArray.isObject() && !dataArray.isEmpty()) {
            SensorDataDTO dto = mapToSensorData(dataArray);
            if (dto != null) {
                result.add(dto);
            }
        }

        // 更新增量值（取最后一条数据的时间戳）
        if (!result.isEmpty()) {
            SensorDataDTO lastData = result.get(result.size() - 1);
            if (lastData.getTimestamp() != null) {
                lastIncrementalValue = lastData.getTimestamp().toString();
            }
        }

        return result;
    }

    /**
     * 映射JSON到SensorDataDTO
     */
    private SensorDataDTO mapToSensorData(JsonNode item) {
        if (item == null || item.isEmpty()) {
            return null;
        }

        SensorDataDTO dto = new SensorDataDTO();
        
        // 使用映射规则或默认映射
        if (config.getMappingRules() != null && !config.getMappingRules().isEmpty()) {
            applyMappingRules(dto, item);
        } else {
            applyDefaultMapping(dto, item);
        }

        // 验证必要字段
        if (dto.getSensorType() == null || dto.getValue() == null) {
            return null;
        }

        // 设置默认时间戳
        if (dto.getTimestamp() == null) {
            dto.setTimestamp(LocalDateTime.now());
        }

        return dto;
    }

    /**
     * 应用映射规则
     */
    private void applyMappingRules(SensorDataDTO dto, JsonNode item) {
        try {
            // 映射规则格式: field1=sourceField1,field2=sourceField2
            String[] rules = config.getMappingRules().split(",");
            for (String rule : rules) {
                String[] parts = rule.trim().split("=");
                if (parts.length == 2) {
                    String targetField = parts[0].trim();
                    String sourceField = parts[1].trim();
                    JsonNode value = item.get(sourceField);
                    if (value != null && !value.isNull()) {
                        setFieldValue(dto, targetField, value);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to apply mapping rules: {}", e.getMessage());
            applyDefaultMapping(dto, item);
        }
    }

    /**
     * 应用默认映射
     */
    private void applyDefaultMapping(SensorDataDTO dto, JsonNode item) {
        dto.setEquipmentId(getTextValue(item, "equipmentId", "equipment_id", "deviceId"));
        dto.setEquipmentCode(getTextValue(item, "equipmentCode", "equipment_code", "deviceCode", "device"));
        dto.setSensorCode(getTextValue(item, "sensorCode", "sensor_code", "sensorId"));
        dto.setSensorName(getTextValue(item, "sensorName", "sensor_name", "name"));
        dto.setSensorType(getTextValue(item, "sensorType", "type", "sensorType", "sensor_type"));
        dto.setValue(getDoubleValue(item, "value", "val", "data", "reading"));
        dto.setUnit(getTextValue(item, "unit", "uom"));
        dto.setThresholdMin(getDoubleValue(item, "thresholdMin", "min", "lower_limit"));
        dto.setThresholdMax(getDoubleValue(item, "thresholdMax", "max", "upper_limit"));
        dto.setTimestamp(getDateTimeValue(item, "timestamp", "time", "createdAt", "recordedAt"));
    }

    /**
     * 设置字段值
     */
    private void setFieldValue(SensorDataDTO dto, String field, JsonNode value) {
        switch (field.toLowerCase()) {
            case "equipmentid" -> dto.setEquipmentId(value.asText());
            case "equipmentcode" -> dto.setEquipmentCode(value.asText());
            case "sensorcode" -> dto.setSensorCode(value.asText());
            case "sensorname" -> dto.setSensorName(value.asText());
            case "sensortype" -> dto.setSensorType(value.asText());
            case "value" -> dto.setValue(value.asDouble());
            case "unit" -> dto.setUnit(value.asText());
            case "thresholdmin" -> dto.setThresholdMin(value.asDouble());
            case "thresholdmax" -> dto.setThresholdMax(value.asDouble());
            case "timestamp" -> dto.setTimestamp(parseDateTime(value.asText()));
        }
    }

    private String getTextValue(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asText();
            }
        }
        return null;
    }

    private Double getDoubleValue(JsonNode node, String... fieldNames) {
        for (String name : fieldNames) {
            if (node.has(name) && !node.get(name).isNull()) {
                return node.get(name).asDouble();
            }
        }
        return null;
    }

    private LocalDateTime getDateTimeValue(JsonNode node, String... fieldNames) {
        String text = getTextValue(node, fieldNames);
        return parseDateTime(text);
    }

    private LocalDateTime parseDateTime(String text) {
        if (text == null) return null;
        try {
            // 处理ISO格式
            if (text.contains("T")) {
                return LocalDateTime.parse(text.replace("Z", "").replace("+00:00", ""));
            }
            // 处理时间戳
            if (text.matches("\\d+")) {
                long timestamp = Long.parseLong(text);
                if (timestamp > 1e12) {
                    return LocalDateTime.ofEpochSecond(timestamp / 1000, 0, java.time.ZoneOffset.UTC);
                } else {
                    return LocalDateTime.ofEpochSecond(timestamp, 0, java.time.ZoneOffset.UTC);
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    protected AdapterHealthStatus doHealthCheck() {
        try {
            // 尝试访问API根路径
            ResponseEntity<String> response = restTemplate.getForEntity(
                    config.getBaseUrl(), String.class);
            
            if (response.getStatusCode().is2xxSuccessful() || response.getStatusCode().is4xxClientError()) {
                // 4xx可能是正常的（如需要认证），说明服务可达
                return AdapterHealthStatus.healthy();
            } else {
                return AdapterHealthStatus.unhealthy("API returned: " + response.getStatusCode());
            }
        } catch (Exception e) {
            return AdapterHealthStatus.unhealthy(e.getMessage());
        }
    }
}
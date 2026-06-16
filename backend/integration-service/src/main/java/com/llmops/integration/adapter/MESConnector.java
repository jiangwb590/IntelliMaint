package com.llmops.integration.adapter;

import com.llmops.integration.connector.AbstractConnector;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.dto.SyncResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

/**
 * MES 系统连接器
 * 支持工单、生产计划、工艺路线等数据同步
 */
@Slf4j
public class MESConnector extends AbstractConnector {

    private WebClient webClient;
    private String baseUrl;
    private String apiKey;

    @Override
    public ConnectorType getType() {
        return ConnectorType.MES;
    }

    @Override
    protected void doInitialize(Map<String, Object> config) throws Exception {
        this.baseUrl = (String) config.get("baseUrl");
        this.apiKey = (String) config.get("apiKey");
        
        if (baseUrl == null || baseUrl.isEmpty()) {
            throw new IllegalArgumentException("MES baseUrl is required");
        }

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();
        
        log.info("[MESConnector] Initialized with baseUrl={}", baseUrl);
    }

    @Override
    protected boolean doTestConnection() throws Exception {
        try {
            String result = webClient.get()
                    .uri("/api/health")
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            return result != null;
        } catch (Exception e) {
            log.warn("[MESConnector] Health check failed, trying alternative endpoint: {}", e.getMessage());
            // 尝试其他健康检查端点
            try {
                webClient.get()
                        .uri("/api/v1/system/info")
                        .retrieve()
                        .bodyToMono(String.class)
                        .block();
                return true;
            } catch (Exception ex) {
                return false;
            }
        }
    }

    @Override
    protected SyncResult doSync(SyncType syncType) throws Exception {
        int totalCount = 0;
        int insertCount = 0;
        int updateCount = 0;

        // 同步工单数据
        SyncResult workOrderResult = syncWorkOrders(syncType);
        totalCount += workOrderResult.getRecordCount();
        insertCount += workOrderResult.getInsertCount();
        updateCount += workOrderResult.getUpdateCount();

        // 同步生产计划
        SyncResult planResult = syncProductionPlans(syncType);
        totalCount += planResult.getRecordCount();
        insertCount += planResult.getInsertCount();
        updateCount += planResult.getUpdateCount();

        return SyncResult.builder()
                .success(true)
                .recordCount(totalCount)
                .insertCount(insertCount)
                .updateCount(updateCount)
                .build();
    }

    /**
     * 同步工单数据
     */
    private SyncResult syncWorkOrders(SyncType syncType) {
        try {
            String endpoint = syncType == SyncType.INCREMENTAL 
                    ? "/api/v1/workorders/incremental" 
                    : "/api/v1/workorders";
            
            List<Map<String, Object>> workOrders = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(endpoint)
                            .queryParamIfPresent("since", 
                                    syncType == SyncType.INCREMENTAL && lastSyncTime != null 
                                            ? java.util.Optional.of(lastSyncTime.toString()) 
                                            : java.util.Optional.empty())
                            .build())
                    .retrieve()
                    .bodyToFlux(Map.class)
                    .map(m -> (Map<String, Object>) m)
                    .collectList()
                    .block();

            if (workOrders == null) {
                return SyncResult.success(connectorId, "MES_WORKORDER", 0);
            }

            // TODO: 保存到本地数据库或发送到其他服务
            log.info("[MESConnector] Synced {} work orders", workOrders.size());

            return SyncResult.success(connectorId, "MES_WORKORDER", workOrders.size());
        } catch (Exception e) {
            log.error("[MESConnector] Failed to sync work orders: {}", e.getMessage(), e);
            return SyncResult.failed(connectorId, "MES_WORKORDER", e.getMessage());
        }
    }

    /**
     * 同步生产计划
     */
    private SyncResult syncProductionPlans(SyncType syncType) {
        try {
            List<Map<String, Object>> plans = webClient.get()
                    .uri("/api/v1/production-plans")
                    .retrieve()
                    .bodyToFlux(Map.class)
                    .map(m -> (Map<String, Object>) m)
                    .collectList()
                    .block();

            if (plans == null) {
                return SyncResult.success(connectorId, "MES_PLAN", 0);
            }

            log.info("[MESConnector] Synced {} production plans", plans.size());

            return SyncResult.success(connectorId, "MES_PLAN", plans.size());
        } catch (Exception e) {
            log.error("[MESConnector] Failed to sync production plans: {}", e.getMessage(), e);
            return SyncResult.failed(connectorId, "MES_PLAN", e.getMessage());
        }
    }

    @Override
    protected void doShutdown() throws Exception {
        log.info("[MESConnector] Shutdown completed");
    }

    /**
     * 获取工单详情
     */
    public Map<String, Object> getWorkOrder(String workOrderId) {
        return webClient.get()
                .uri("/api/v1/workorders/{id}", workOrderId)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    /**
     * 创建工单
     */
    public Map<String, Object> createWorkOrder(Map<String, Object> workOrderData) {
        return webClient.post()
                .uri("/api/v1/workorders")
                .bodyValue(workOrderData)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }
}

package com.llmops.integration.adapter;

import com.llmops.integration.connector.AbstractConnector;
import com.llmops.integration.connector.Connector;
import com.llmops.integration.dto.SyncResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

/**
 * ERP 系统连接器
 * 支持备件库存、成本中心、采购数据同步
 */
@Slf4j
public class ERPConnector extends AbstractConnector {

    private WebClient webClient;
    private String baseUrl;
    private String apiKey;
    private String companyCode;

    @Override
    public ConnectorType getType() {
        return ConnectorType.ERP;
    }

    @Override
    protected void doInitialize(Map<String, Object> config) throws Exception {
        this.baseUrl = (String) config.get("baseUrl");
        this.apiKey = (String) config.get("apiKey");
        this.companyCode = (String) config.getOrDefault("companyCode", "DEFAULT");
        
        if (baseUrl == null || baseUrl.isEmpty()) {
            throw new IllegalArgumentException("ERP baseUrl is required");
        }

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .defaultHeader("X-Company-Code", companyCode)
                .build();
        
        log.info("[ERPConnector] Initialized with baseUrl={}, companyCode={}", baseUrl, companyCode);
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
            log.warn("[ERPConnector] Health check failed: {}", e.getMessage());
            return false;
        }
    }

    @Override
    protected SyncResult doSync(SyncType syncType) throws Exception {
        int totalCount = 0;
        int insertCount = 0;
        int updateCount = 0;

        // 同步备件库存
        SyncResult inventoryResult = syncSparePartsInventory(syncType);
        totalCount += inventoryResult.getRecordCount();
        insertCount += inventoryResult.getInsertCount();
        updateCount += inventoryResult.getUpdateCount();

        // 同步供应商信息
        SyncResult supplierResult = syncSuppliers(syncType);
        totalCount += supplierResult.getRecordCount();
        insertCount += supplierResult.getInsertCount();
        updateCount += supplierResult.getUpdateCount();

        // 同步成本中心
        SyncResult costCenterResult = syncCostCenters(syncType);
        totalCount += costCenterResult.getRecordCount();

        return SyncResult.builder()
                .success(true)
                .recordCount(totalCount)
                .insertCount(insertCount)
                .updateCount(updateCount)
                .build();
    }

    /**
     * 同步备件库存
     */
    private SyncResult syncSparePartsInventory(SyncType syncType) {
        try {
            List<Map<String, Object>> inventory = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/inventory/spare-parts")
                            .queryParamIfPresent("updatedSince",
                                    syncType == SyncType.INCREMENTAL && lastSyncTime != null
                                            ? java.util.Optional.of(lastSyncTime.toString())
                                            : java.util.Optional.empty())
                            .build())
                    .retrieve()
                    .bodyToFlux(Map.class)
                    .map(m -> (Map<String, Object>) m)
                    .collectList()
                    .block();

            if (inventory == null) {
                return SyncResult.success(connectorId, "ERP_INVENTORY", 0);
            }

            log.info("[ERPConnector] Synced {} spare parts inventory records", inventory.size());

            return SyncResult.success(connectorId, "ERP_INVENTORY", inventory.size());
        } catch (Exception e) {
            log.error("[ERPConnector] Failed to sync inventory: {}", e.getMessage(), e);
            return SyncResult.failed(connectorId, "ERP_INVENTORY", e.getMessage());
        }
    }

    /**
     * 同步供应商
     */
    private SyncResult syncSuppliers(SyncType syncType) {
        try {
            List<Map<String, Object>> suppliers = webClient.get()
                    .uri("/api/v1/suppliers")
                    .retrieve()
                    .bodyToFlux(Map.class)
                    .map(m -> (Map<String, Object>) m)
                    .collectList()
                    .block();

            if (suppliers == null) {
                return SyncResult.success(connectorId, "ERP_SUPPLIER", 0);
            }

            log.info("[ERPConnector] Synced {} suppliers", suppliers.size());

            return SyncResult.success(connectorId, "ERP_SUPPLIER", suppliers.size());
        } catch (Exception e) {
            log.error("[ERPConnector] Failed to sync suppliers: {}", e.getMessage(), e);
            return SyncResult.failed(connectorId, "ERP_SUPPLIER", e.getMessage());
        }
    }

    /**
     * 同步成本中心
     */
    private SyncResult syncCostCenters(SyncType syncType) {
        try {
            List<Map<String, Object>> costCenters = webClient.get()
                    .uri("/api/v1/cost-centers")
                    .retrieve()
                    .bodyToFlux(Map.class)
                    .map(m -> (Map<String, Object>) m)
                    .collectList()
                    .block();

            if (costCenters == null) {
                return SyncResult.success(connectorId, "ERP_COSTCENTER", 0);
            }

            log.info("[ERPConnector] Synced {} cost centers", costCenters.size());

            return SyncResult.success(connectorId, "ERP_COSTCENTER", costCenters.size());
        } catch (Exception e) {
            log.error("[ERPConnector] Failed to sync cost centers: {}", e.getMessage(), e);
            return SyncResult.failed(connectorId, "ERP_COSTCENTER", e.getMessage());
        }
    }

    @Override
    protected void doShutdown() throws Exception {
        log.info("[ERPConnector] Shutdown completed");
    }

    /**
     * 查询备件库存
     */
    public Map<String, Object> queryInventory(String partNumber) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/v1/inventory/query")
                        .queryParam("partNumber", partNumber)
                        .build())
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    /**
     * 创建采购申请
     */
    public Map<String, Object> createPurchaseRequest(Map<String, Object> requestData) {
        return webClient.post()
                .uri("/api/v1/purchase-requests")
                .bodyValue(requestData)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }
}

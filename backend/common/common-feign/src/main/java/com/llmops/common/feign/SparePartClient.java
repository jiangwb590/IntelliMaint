package com.llmops.common.feign;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 备件库存 Feign 客户端
 * 用于 integration-service 调用 knowledge-service 的备件库存接口
 */
@FeignClient(name = "knowledge-service", contextId = "sparePartClient")
public interface SparePartClient {

    /**
     * 查询备件库存
     */
    @GetMapping("/api/v1/internal/spare-parts/{partId}/stock")
    Result<SparePartStock> getStock(
            @PathVariable("partId") UUID partId,
            @RequestHeader("X-Workspace-Id") String workspaceId);

    /**
     * 批量查询备件库存
     */
    @PostMapping("/api/v1/internal/spare-parts/batch-stock")
    Result<List<SparePartStock>> batchGetStock(
            @RequestBody List<UUID> partIds,
            @RequestHeader("X-Workspace-Id") String workspaceId);

    /**
     * 搜索备件（按名称/编码模糊匹配）
     */
    @GetMapping("/api/v1/internal/spare-parts/search")
    Result<List<SparePartInfo>> searchParts(
            @RequestParam("keyword") String keyword,
            @RequestHeader("X-Workspace-Id") String workspaceId);

    /**
     * 预留备件（扣减库存）
     */
    @PostMapping("/api/v1/internal/spare-parts/{partId}/reserve")
    Result<Void> reserveStock(
            @PathVariable("partId") UUID partId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody ReserveRequest request);

    /**
     * 释放预留（归还库存）
     */
    @PostMapping("/api/v1/internal/spare-parts/{partId}/release")
    Result<Void> releaseStock(
            @PathVariable("partId") UUID partId,
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody ReleaseRequest request);

    /** 备件库存信息 */
    record SparePartStock(
            UUID partId,
            String partCode,
            String partName,
            String category,
            Integer totalQuantity,
            Integer availableQuantity,
            Integer reservedQuantity,
            java.math.BigDecimal unitPrice
    ) {}

    /** 备件基础信息 */
    record SparePartInfo(
            UUID id,
            String partCode,
            String partName,
            String category,
            String specification,
            java.math.BigDecimal unitPrice
    ) {}

    /** 预留请求 */
    record ReserveRequest(Integer quantity, String reason, String referenceId) {}

    /** 释放请求 */
    record ReleaseRequest(Integer quantity, String reason) {}
}

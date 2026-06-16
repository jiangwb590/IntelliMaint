package com.llmops.common.feign;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 故障案例服务 Feign 客户端
 * 用于 integration-service 调用 knowledge-service 的故障案例接口
 */
@FeignClient(name = "knowledge-service", contextId = "faultCaseClient")
public interface FaultCaseClient {

    /**
     * 获取故障案例详情
     */
    @GetMapping("/api/v1/internal/fault-cases/{id}")
    Result<Map<String, Object>> getFaultCase(
            @PathVariable("id") UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId);

    /**
     * 更新故障案例关联的工单ID
     */
    @PostMapping("/api/v1/internal/fault-cases/{id}/work-order")
    Result<Void> updateWorkOrderId(
            @PathVariable("id") UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String operatorId,
            @RequestBody Map<String, Object> request);

    /**
     * 工单完成时更新故障案例状态
     */
    @PostMapping("/api/v1/internal/fault-cases/{id}/complete")
    Result<Void> onWorkOrderCompleted(
            @PathVariable("id") UUID id,
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestHeader("X-User-Id") String operatorId);
}

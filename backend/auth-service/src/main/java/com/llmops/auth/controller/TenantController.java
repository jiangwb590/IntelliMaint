package com.llmops.auth.controller;

import com.llmops.auth.dto.TenantDTO;
import com.llmops.auth.service.TenantService;
import com.llmops.common.result.Result;
import com.llmops.common.web.auth.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 多租户管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/tenants")
@RequiredArgsConstructor
@Tag(name = "多租户管理", description = "租户层级、配额、组织树API")
@RequireRole("admin")
public class TenantController {

    private final TenantService tenantService;

    @PostMapping
    @Operation(summary = "创建租户")
    public Result<TenantDTO.TenantDetail> createTenant(
            @RequestBody TenantDTO.CreateTenantRequest request) {
        return Result.success(tenantService.createTenant(request));
    }

    @GetMapping
    @Operation(summary = "获取租户列表")
    public Result<List<TenantDTO.TenantSummary>> getTenants(
            @RequestParam(required = false) UUID parentId,
            @RequestParam(required = false) String tier) {
        return Result.success(tenantService.getTenants(parentId, tier));
    }

    @GetMapping("/{tenantId}")
    @Operation(summary = "获取租户详情")
    public Result<TenantDTO.TenantDetail> getTenantDetail(
            @PathVariable UUID tenantId) {
        return Result.success(tenantService.getTenantDetail(tenantId));
    }

    @PutMapping("/{tenantId}")
    @Operation(summary = "更新租户")
    public Result<TenantDTO.TenantDetail> updateTenant(
            @PathVariable UUID tenantId,
            @RequestBody TenantDTO.UpdateTenantRequest request) {
        return Result.success(tenantService.updateTenant(tenantId, request));
    }

    @DeleteMapping("/{tenantId}")
    @Operation(summary = "删除租户")
    public Result<Void> deleteTenant(@PathVariable UUID tenantId) {
        tenantService.deleteTenant(tenantId);
        return Result.success(null);
    }

    @GetMapping("/tree")
    @Operation(summary = "获取租户组织树")
    public Result<TenantDTO.TenantTree> getTenantTree(
            @RequestParam(required = false) UUID rootTenantId) {
        return Result.success(tenantService.getTenantTree(rootTenantId));
    }

    @GetMapping("/{tenantId}/quota")
    @Operation(summary = "获取租户配额")
    public Result<TenantDTO.QuotaInfo> getQuota(@PathVariable UUID tenantId) {
        return Result.success(tenantService.getQuota(tenantId));
    }

    @PutMapping("/{tenantId}/quota")
    @Operation(summary = "更新租户配额")
    public Result<TenantDTO.QuotaInfo> updateQuota(
            @PathVariable UUID tenantId,
            @RequestBody TenantDTO.UpdateQuotaRequest request) {
        return Result.success(tenantService.updateQuota(tenantId, request));
    }
}

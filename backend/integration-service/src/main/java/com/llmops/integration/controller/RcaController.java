package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.integration.dto.RcaDTO;
import com.llmops.integration.service.RcaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 根因分析(RCA)控制器
 * 支持FTA故障树分析和5-Why分析法
 */
@Slf4j
@RestController
@RequestMapping("/rca")
@RequiredArgsConstructor
@Tag(name = "根因分析", description = "RCA/FTA/5-Why根因分析API")
public class RcaController {

    private final RcaService rcaService;

    /**
     * 创建RCA分析
     */
    @PostMapping
    @Operation(summary = "创建RCA分析")
    public Result<RcaDTO.RcaDetail> createRca(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody RcaDTO.CreateRcaRequest request) {
        return Result.success(rcaService.createRca(UUID.fromString(workspaceId), request));
    }

    /**
     * 获取工作空间下的RCA列表
     */
    @GetMapping
    @Operation(summary = "获取RCA列表")
    public Result<List<RcaDTO.RcaSummary>> getRcaList(
            @RequestHeader("X-Workspace-Id") String workspaceId) {
        return Result.success(rcaService.getRcaList(UUID.fromString(workspaceId)));
    }

    /**
     * 获取故障案例关联的RCA列表
     */
    @GetMapping("/fault-case/{faultCaseId}")
    @Operation(summary = "获取故障案例关联的RCA")
    public Result<List<RcaDTO.RcaSummary>> getRcaByFaultCase(
            @PathVariable UUID faultCaseId) {
        return Result.success(rcaService.getRcaByFaultCase(faultCaseId));
    }

    /**
     * 获取RCA详情
     */
    @GetMapping("/{rcaId}")
    @Operation(summary = "获取RCA详情（含FTA树或5-Why链）")
    public Result<RcaDTO.RcaDetail> getRcaDetail(@PathVariable UUID rcaId) {
        return Result.success(rcaService.getRcaDetail(rcaId));
    }

    /**
     * 更新FTA故障树
     */
    @PutMapping("/{rcaId}/fta-tree")
    @Operation(summary = "更新FTA故障树")
    public Result<RcaDTO.RcaDetail> updateFtaTree(
            @PathVariable UUID rcaId,
            @RequestBody RcaDTO.UpdateFtaNodeRequest request) {
        request.setRcaId(rcaId);
        return Result.success(rcaService.updateFtaTree(rcaId, request));
    }

    /**
     * 更新5-Why分析链
     */
    @PutMapping("/{rcaId}/five-why")
    @Operation(summary = "更新5-Why分析链")
    public Result<RcaDTO.RcaDetail> updateFiveWhyChain(
            @PathVariable UUID rcaId,
            @RequestBody RcaDTO.UpdateFiveWhyRequest request) {
        request.setRcaId(rcaId);
        return Result.success(rcaService.updateFiveWhyChain(rcaId, request));
    }

    /**
     * 完成RCA分析
     */
    @PutMapping("/{rcaId}/complete")
    @Operation(summary = "完成RCA分析")
    public Result<RcaDTO.RcaDetail> completeRca(
            @PathVariable UUID rcaId,
            @RequestBody RcaDTO.CompleteRcaRequest request) {
        return Result.success(rcaService.completeRca(rcaId, request));
    }

    /**
     * 审核RCA
     */
    @PutMapping("/{rcaId}/verify")
    @Operation(summary = "审核RCA")
    public Result<RcaDTO.RcaDetail> verifyRca(
            @PathVariable UUID rcaId,
            @RequestParam String reviewer) {
        return Result.success(rcaService.verifyRca(rcaId, reviewer));
    }

    /**
     * 删除RCA
     */
    @DeleteMapping("/{rcaId}")
    @Operation(summary = "删除RCA分析")
    public Result<String> deleteRca(@PathVariable UUID rcaId) {
        rcaService.deleteRca(rcaId);
        return Result.success("已删除");
    }
}

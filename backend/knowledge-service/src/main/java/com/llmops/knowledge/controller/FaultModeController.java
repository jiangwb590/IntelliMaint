package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.entity.FaultMode;
import com.llmops.knowledge.service.FaultModeService;
import com.llmops.knowledge.service.EquipmentKnowledgeGraphService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/fault-modes")
@RequiredArgsConstructor
public class FaultModeController {

    private final FaultModeService faultModeService;
    private final EquipmentKnowledgeGraphService knowledgeGraphService;

    @GetMapping
    public Result<List<FaultMode>> list(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestParam(required = false) String equipmentType,
            @RequestParam(required = false, defaultValue = "0") Integer minRpn) {
        List<FaultMode> modes;
        if (equipmentType != null && !equipmentType.isBlank()) {
            modes = faultModeService.listByEquipmentType(workspaceId, equipmentType);
        } else if (minRpn > 0) {
            modes = faultModeService.getHighRiskModes(workspaceId, minRpn);
        } else {
            modes = faultModeService.listByWorkspace(workspaceId);
        }
        return Result.success(modes);
    }

    @PostMapping
    public Result<FaultMode> create(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody FaultMode faultMode) {
        faultMode.setWorkspaceId(workspaceId);
        return Result.success(faultModeService.create(faultMode));
    }

    @PostMapping("/match")
    public Result<List<FaultMode>> match(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody MatchRequest request) {
        List<FaultMode> matched = faultModeService.matchByDescription(
                workspaceId, request.description(), request.limit() != null ? request.limit() : 5);
        return Result.success(matched);
    }

    @GetMapping("/equipment/{equipmentId}/knowledge-graph")
    public Result<EquipmentKnowledgeGraphService.KnowledgeGraphDTO> getKnowledgeGraph(
            @PathVariable UUID equipmentId) {
        return Result.success(knowledgeGraphService.getEquipmentKnowledgeGraph(equipmentId));
    }

    public record MatchRequest(String description, Integer limit) {}
}

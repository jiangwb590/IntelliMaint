package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.AutoCaseRuleDTO;
import com.llmops.knowledge.service.AutoCaseRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/auto-case-rules")
@RequiredArgsConstructor
public class AutoCaseRuleController {
    private final AutoCaseRuleService ruleService;

    @GetMapping
    public Result<List<AutoCaseRuleDTO>> listRules(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        return Result.success(ruleService.listRules(workspaceId));
    }

    @PostMapping
    public Result<AutoCaseRuleDTO> createRule(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody AutoCaseRuleDTO dto) {
        return Result.success(ruleService.createRule(workspaceId, dto));
    }

    @PutMapping("/{id}")
    public Result<AutoCaseRuleDTO> updateRule(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id,
            @RequestBody AutoCaseRuleDTO dto) {
        return Result.success(ruleService.updateRule(workspaceId, id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteRule(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID id) {
        ruleService.deleteRule(workspaceId, id);
        return Result.success(null);
    }
}

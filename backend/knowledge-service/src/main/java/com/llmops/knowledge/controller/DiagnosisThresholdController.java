package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.DiagnosisThresholdConfigDTO;
import com.llmops.knowledge.service.DiagnosisThresholdService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/diagnosis-thresholds")
@RequiredArgsConstructor
public class DiagnosisThresholdController {

    private final DiagnosisThresholdService thresholdService;

    @GetMapping
    public Result<List<DiagnosisThresholdConfigDTO>> list() {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(thresholdService.getConfigs(workspaceId));
    }

    @GetMapping("/{faultType}")
    public Result<DiagnosisThresholdConfigDTO> get(@PathVariable String faultType) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(thresholdService.getConfig(workspaceId, faultType));
    }

    @PutMapping("/{faultType}")
    public Result<Void> update(
            @PathVariable String faultType,
            @RequestBody UpdateThresholdRequest body
    ) {
        var workspaceId = AppRequestContextHolder.requireWorkspaceId();
        thresholdService.updateConfig(
                workspaceId,
                faultType,
                body.getAutoExecuteThreshold(),
                body.getHumanApprovalThreshold(),
                body.getDescription()
        );
        return Result.success(null);
    }

    @Data
    static class UpdateThresholdRequest {
        private BigDecimal autoExecuteThreshold;
        private BigDecimal humanApprovalThreshold;
        private String description;
    }
}

package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.MaintenanceRecordDTO;
import com.llmops.knowledge.service.MaintenanceRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/maintenance-records")
@RequiredArgsConstructor
public class MaintenanceRecordController {

    private final MaintenanceRecordService recordService;

    @GetMapping
    public Result<List<MaintenanceRecordDTO>> list(
            @RequestParam(required = false) UUID equipmentId,
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(equipmentId, equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        return Result.success(recordService.listByEquipment(
                effectiveEquipmentId,
                AppRequestContextHolder.requireWorkspaceId()));
    }

    @PostMapping
    public Result<MaintenanceRecordDTO> create(
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader,
            @RequestBody MaintenanceRecordDTO dto
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(dto.getEquipmentId(), equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        dto.setEquipmentId(effectiveEquipmentId);
        return Result.success(recordService.create(dto, AppRequestContextHolder.requireWorkspaceId()));
    }

    private UUID resolveEquipmentId(UUID equipmentId, String equipmentHeader) {
        if (equipmentId != null) {
            return equipmentId;
        }
        if (StringUtils.hasText(equipmentHeader)) {
            try {
                return UUID.fromString(equipmentHeader);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }

}

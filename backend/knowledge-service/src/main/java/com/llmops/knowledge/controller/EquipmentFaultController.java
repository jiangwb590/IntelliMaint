package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.EquipmentFaultDTO;
import com.llmops.knowledge.service.EquipmentFaultService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/equipment-faults")
@RequiredArgsConstructor
public class EquipmentFaultController {

    private final EquipmentFaultService faultService;

    @GetMapping
    public Result<List<EquipmentFaultDTO>> list(
            @RequestParam(required = false) UUID equipmentId,
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(equipmentId, equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        return Result.success(faultService.listByEquipment(
                effectiveEquipmentId,
                AppRequestContextHolder.requireWorkspaceId()));
    }

    @PostMapping
    public Result<EquipmentFaultDTO> create(
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader,
            @RequestBody EquipmentFaultDTO dto
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(dto.getEquipmentId(), equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        dto.setEquipmentId(effectiveEquipmentId);
        return Result.success(faultService.create(dto, AppRequestContextHolder.requireWorkspaceId()));
    }

    @PutMapping("/{id}")
    public Result<EquipmentFaultDTO> update(
            @PathVariable UUID id,
            @RequestBody EquipmentFaultDTO dto
    ) {
        return Result.success(faultService.update(id, dto, AppRequestContextHolder.requireWorkspaceId()));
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

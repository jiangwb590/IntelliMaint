package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.SparePartDTO;
import com.llmops.knowledge.service.SparePartService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/spare-parts")
@RequiredArgsConstructor
public class SparePartController {

    private final SparePartService partService;

    @GetMapping
    public Result<List<SparePartDTO>> list(
            @RequestParam(required = false) UUID equipmentId,
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(equipmentId, equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        return Result.success(partService.listByEquipment(
                effectiveEquipmentId,
                AppRequestContextHolder.requireWorkspaceId()));
    }

    @PostMapping
    public Result<SparePartDTO> create(
            @RequestHeader(value = "X-Equipment-Id", required = false) String equipmentHeader,
            @RequestBody SparePartDTO dto
    ) {
        UUID effectiveEquipmentId = resolveEquipmentId(dto.getEquipmentId(), equipmentHeader);
        if (effectiveEquipmentId == null) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "equipmentId is required");
        }
        dto.setEquipmentId(effectiveEquipmentId);
        return Result.success(partService.create(dto, AppRequestContextHolder.requireWorkspaceId()));
    }

    @PutMapping("/{id}")
    public Result<SparePartDTO> update(
            @PathVariable UUID id,
            @RequestBody SparePartDTO dto
    ) {
        return Result.success(partService.update(id, dto, AppRequestContextHolder.requireWorkspaceId()));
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

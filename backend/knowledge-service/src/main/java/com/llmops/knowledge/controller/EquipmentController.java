package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.EquipmentDTO;
import com.llmops.knowledge.dto.EquipmentImportResultDTO;
import com.llmops.knowledge.service.EquipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/equipment")
@RequiredArgsConstructor
@Tag(name = "设备管理", description = "设备管理相关接口")
public class EquipmentController {

    private final EquipmentService equipmentService;

    @GetMapping
    public Result<List<EquipmentDTO>> list() {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(equipmentService.listEquipment(effectiveWorkspaceId));
    }

    @GetMapping("/{id}")
    public Result<EquipmentDTO> get(@PathVariable UUID id) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        EquipmentDTO equipment = equipmentService.getEquipment(id, effectiveWorkspaceId);
        if (equipment == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "equipment not found or no permission");
        }
        return Result.success(equipment);
    }

    @PostMapping
    public Result<EquipmentDTO> create(@RequestBody EquipmentDTO dto) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(equipmentService.createEquipment(effectiveWorkspaceId, dto));
    }

    @PutMapping("/{id}")
    public Result<EquipmentDTO> update(@PathVariable UUID id, @RequestBody EquipmentDTO dto) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(equipmentService.updateEquipment(id, effectiveWorkspaceId, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable UUID id) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        equipmentService.deleteEquipment(id, effectiveWorkspaceId);
        return Result.success();
    }

    /**
     * Excel批量导入设备台账
     */
    @PostMapping("/import")
    @Operation(summary = "Excel批量导入设备", description = "支持xlsx格式，导入设备台账数据")
    public Result<EquipmentImportResultDTO> importFromExcel(@RequestParam("file") MultipartFile file) throws IOException {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();

        if (file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "请选择要上传的文件");
        }

        String filename = file.getOriginalFilename();
        if (filename == null || (!filename.endsWith(".xlsx") && !filename.endsWith(".xls"))) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "仅支持Excel文件格式(.xlsx, .xls)");
        }

        EquipmentImportResultDTO result = equipmentService.importFromExcel(effectiveWorkspaceId, file);
        return Result.success(result);
    }

    /**
     * 下载设备导入模板
     */
    @GetMapping("/import/template")
    @Operation(summary = "下载导入模板", description = "下载设备台账导入Excel模板")
    public void downloadTemplate(jakarta.servlet.http.HttpServletResponse response) {
        equipmentService.downloadImportTemplate(response);
    }

    /**
     * MES系统数据同步
     */
    @PostMapping("/sync")
    @Operation(summary = "MES数据同步", description = "从MES系统同步设备数据")
    public Result<EquipmentImportResultDTO> syncFromMES(@RequestBody List<EquipmentDTO> equipmentList) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();

        if (equipmentList == null || equipmentList.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_MISSING, "设备列表不能为空");
        }

        EquipmentImportResultDTO result = equipmentService.batchSyncFromMES(effectiveWorkspaceId, equipmentList);
        return Result.success(result);
    }
}

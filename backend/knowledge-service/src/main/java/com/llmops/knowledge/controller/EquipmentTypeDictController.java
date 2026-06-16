package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.EquipmentTypeDictDTO;
import com.llmops.knowledge.dto.EquipmentTypeOptionDTO;
import com.llmops.knowledge.service.EquipmentTypeDictService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/equipment-type-dict")
@RequiredArgsConstructor
@Tag(name = "设备类型字典", description = "设备类型字典管理（全局，不区分工作空间）")
public class EquipmentTypeDictController {

    private final EquipmentTypeDictService service;

    @GetMapping("/options")
    @Operation(summary = "获取活跃设备类型选项", description = "返回可用于下拉选择的设备类型列表（仅活跃项），格式为 [{value, label}]")
    public Result<List<EquipmentTypeOptionDTO>> listOptions() {
        return Result.success(service.listActiveOptions());
    }

    @GetMapping
    @Operation(summary = "获取所有设备类型", description = "返回所有设备类型（含未激活项），用于管理页面")
    public Result<List<EquipmentTypeDictDTO>> listAll() {
        return Result.success(service.listAll());
    }

    @GetMapping("/{code}")
    @Operation(summary = "获取指定设备类型")
    public Result<EquipmentTypeDictDTO> get(@PathVariable String code) {
        return Result.success(service.getByCode(code));
    }

    @PostMapping
    @Operation(summary = "创建设备类型")
    public Result<EquipmentTypeDictDTO> create(
            @RequestBody EquipmentTypeDictService.CreateEquipmentTypeRequest req) {
        return Result.success(service.create(req));
    }

    @PutMapping("/{code}")
    @Operation(summary = "更新设备类型", description = "仅更新非null字段")
    public Result<EquipmentTypeDictDTO> update(
            @PathVariable String code,
            @RequestBody EquipmentTypeDictService.UpdateEquipmentTypeRequest req) {
        return Result.success(service.update(code, req));
    }

    @DeleteMapping("/{code}")
    @Operation(summary = "删除设备类型")
    public Result<Void> delete(@PathVariable String code) {
        service.delete(code);
        return Result.success();
    }
}

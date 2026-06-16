package com.llmops.integration.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.auth.RequireRole;
import com.llmops.integration.dto.EdgeDTO;
import com.llmops.integration.service.EdgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 边缘计算管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/edge")
@RequiredArgsConstructor
@Tag(name = "边缘计算", description = "边缘设备、数据流、命令下发API")
public class EdgeController {

    private final EdgeService edgeService;

    // ==================== 设备管理 ====================

    @PostMapping("/devices")
    @Operation(summary = "注册边缘设备")
    public Result<EdgeDTO.DeviceDetail> createDevice(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody EdgeDTO.CreateDeviceRequest request) {
        return Result.success(edgeService.createDevice(UUID.fromString(workspaceId), request));
    }

    @GetMapping("/devices")
    @Operation(summary = "获取边缘设备列表")
    public Result<List<EdgeDTO.DeviceSummary>> getDevices(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        return Result.success(edgeService.getDevices(UUID.fromString(workspaceId), type, status));
    }

    @GetMapping("/devices/{deviceId}")
    @Operation(summary = "获取边缘设备详情")
    public Result<EdgeDTO.DeviceDetail> getDeviceDetail(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID deviceId) {
        return Result.success(edgeService.getDeviceDetail(UUID.fromString(workspaceId), deviceId));
    }

    @PutMapping("/devices/{deviceId}")
    @Operation(summary = "更新边缘设备")
    public Result<EdgeDTO.DeviceDetail> updateDevice(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID deviceId,
            @RequestBody EdgeDTO.UpdateDeviceRequest request) {
        return Result.success(edgeService.updateDevice(UUID.fromString(workspaceId), deviceId, request));
    }

    @DeleteMapping("/devices/{deviceId}")
    @Operation(summary = "删除边缘设备")
    public Result<Void> deleteDevice(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID deviceId) {
        edgeService.deleteDevice(UUID.fromString(workspaceId), deviceId);
        return Result.success(null);
    }

    // ==================== 数据流 ====================

    @PostMapping("/streams")
    @Operation(summary = "创建数据流")
    public Result<EdgeDTO.DataStreamItem> createStream(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody EdgeDTO.CreateStreamRequest request) {
        return Result.success(edgeService.createStream(UUID.fromString(workspaceId), request));
    }

    @GetMapping("/streams")
    @Operation(summary = "获取数据流列表")
    public Result<List<EdgeDTO.DataStreamItem>> getStreams(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) UUID deviceId) {
        return Result.success(edgeService.getStreams(UUID.fromString(workspaceId), deviceId));
    }

    @DeleteMapping("/streams/{streamId}")
    @Operation(summary = "删除数据流")
    public Result<Void> deleteStream(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID streamId) {
        edgeService.deleteStream(UUID.fromString(workspaceId), streamId);
        return Result.success(null);
    }

    // ==================== 命令 ====================

    @PostMapping("/commands")
    @Operation(summary = "下发边缘命令")
    @RequireRole("admin")
    public Result<EdgeDTO.CommandDetail> sendCommand(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Name", required = false, defaultValue = "System") String userName,
            @RequestBody EdgeDTO.SendCommandRequest request) {
        return Result.success(edgeService.sendCommand(
                UUID.fromString(workspaceId), UUID.fromString(userId), userName, request));
    }

    @GetMapping("/commands")
    @Operation(summary = "获取命令列表")
    public Result<List<EdgeDTO.CommandSummary>> getCommands(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam(required = false) UUID deviceId,
            @RequestParam(required = false) String status) {
        return Result.success(edgeService.getCommands(UUID.fromString(workspaceId), deviceId, status));
    }

    @GetMapping("/commands/{commandId}")
    @Operation(summary = "获取命令详情")
    public Result<EdgeDTO.CommandDetail> getCommandDetail(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @PathVariable UUID commandId) {
        return Result.success(edgeService.getCommandDetail(UUID.fromString(workspaceId), commandId));
    }
}

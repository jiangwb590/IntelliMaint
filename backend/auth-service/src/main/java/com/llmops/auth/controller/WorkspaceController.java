package com.llmops.auth.controller;

import com.llmops.auth.dto.WorkspaceDTO;
import com.llmops.auth.service.WorkspaceService;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 工作空间控制器
 */
@RestController
@RequestMapping("/workspaces")
@RequiredArgsConstructor
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    /**
     * 创建工作空间
     */
    @PostMapping
    public Result<WorkspaceDTO> createWorkspace(
            @RequestBody WorkspaceDTO dto,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(workspaceService.createWorkspace(dto, UUID.fromString(userId)));
    }

    /**
     * 获取工作空间详情
     */
    @GetMapping("/{id}")
    public Result<WorkspaceDTO> getWorkspace(@PathVariable String id) {
        return Result.success(workspaceService.getWorkspace(UUID.fromString(id)));
    }

    /**
     * 获取用户的工作空间列表
     */
    @GetMapping
    public Result<List<WorkspaceDTO>> listUserWorkspaces(
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(workspaceService.listUserWorkspaces(UUID.fromString(userId)));
    }
}

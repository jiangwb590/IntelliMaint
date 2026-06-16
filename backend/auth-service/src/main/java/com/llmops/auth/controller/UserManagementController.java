package com.llmops.auth.controller;

import com.llmops.auth.dto.WorkspaceUserDTO;
import com.llmops.auth.repository.UserRepository;
import com.llmops.auth.repository.WorkspaceMemberRepository;
import com.llmops.auth.entity.User;
import com.llmops.auth.entity.WorkspaceMember;
import com.llmops.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户管理控制器
 * 提供工作空间下的用户列表和角色管理
 */
@Slf4j
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "用户管理", description = "工作空间用户与角色管理接口")
public class UserManagementController {

    private final UserRepository userRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;

    /**
     * 获取工作空间下的用户列表
     */
    @GetMapping
    @Operation(summary = "用户列表", description = "获取当前工作空间下的所有用户")
    public Result<List<WorkspaceUserDTO>> listWorkspaceUsers(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        List<WorkspaceMember> members = workspaceMemberRepository.findByWorkspaceId(workspaceId);

        List<WorkspaceUserDTO> users = members.stream()
                .map(member -> {
                    User user = userRepository.findById(member.getUserId()).orElse(null);
                    if (user == null) return null;
                    return WorkspaceUserDTO.builder()
                            .id(user.getId().toString())
                            .username(user.getUsername())
                            .email(user.getEmail())
                            .avatarUrl(user.getAvatarUrl())
                            .status(user.getStatus())
                            .role(member.getRole())
                            .workspaceId(member.getWorkspaceId().toString())
                            .createdAt(user.getCreatedAt())
                            .updatedAt(user.getUpdatedAt())
                            .build();
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        return Result.success(users);
    }

    /**
     * 修改用户角色（若用户不在工作空间则自动添加）
     */
    @PutMapping("/{userId}/role")
    @Operation(summary = "修改用户角色", description = "修改指定用户在当前工作空间的角色，若用户不在工作空间则自动添加")
    public Result<Void> updateUserRole(
            @PathVariable UUID userId,
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody Map<String, String> body) {
        String newRole = body.get("role");
        if (newRole == null || newRole.isBlank()) {
            return Result.error(1200, "角色不能为空");
        }
        Optional<WorkspaceMember> optMember = workspaceMemberRepository.findByWorkspaceIdAndUserId(workspaceId, userId);
        WorkspaceMember member;
        if (optMember.isEmpty()) {
            // 用户不在当前工作空间，自动添加
            member = new WorkspaceMember();
            member.setWorkspaceId(workspaceId);
            member.setUserId(userId);
            member.setRole(newRole);
            log.info("用户已添加到工作空间: userId={}, workspaceId={}, role={}", userId, workspaceId, newRole);
        } else {
            member = optMember.get();
            log.info("用户角色已更新: userId={}, workspaceId={}, oldRole={}, newRole={}", userId, workspaceId, member.getRole(), newRole);
        }
        member.setRole(newRole);
        workspaceMemberRepository.save(member);
        return Result.success();
    }

    /**
     * 修改用户状态
     */
    @PutMapping("/{userId}/status")
    @Operation(summary = "修改用户状态", description = "启用或禁用指定用户")
    public Result<Void> updateUserStatus(
            @PathVariable UUID userId,
            @RequestBody Map<String, String> body) {
        String newStatus = body.get("status");
        if (newStatus == null || newStatus.isBlank()) {
            return Result.error(1200, "状态不能为空");
        }
        Optional<User> optUser = userRepository.findById(userId);
        if (optUser.isEmpty()) {
            return Result.error(1100, "用户不存在");
        }
        User user = optUser.get();
        user.setStatus(newStatus);
        userRepository.save(user);
        log.info("用户状态已更新: userId={}, newStatus={}", userId, newStatus);
        return Result.success();
    }

    /**
     * 获取工作空间下的角色列表（含系统预定义角色）
     */
    @GetMapping("/roles")
    @Operation(summary = "角色列表", description = "获取当前工作空间下的角色统计（含系统预定义角色）")
    public Result<List<Map<String, Object>>> listWorkspaceRoles(
            @RequestHeader("X-Workspace-Id") UUID workspaceId) {
        List<WorkspaceMember> members = workspaceMemberRepository.findByWorkspaceId(workspaceId);

        Map<String, Long> roleCounts = members.stream()
                .collect(Collectors.groupingBy(m -> m.getRole() != null ? m.getRole() : "member", Collectors.counting()));

        // 系统预定义角色始终展示
        List<String> systemRoles = List.of("owner", "admin", "engineer", "worker", "member");
        Set<String> existingRoles = new LinkedHashSet<>(systemRoles);
        existingRoles.addAll(roleCounts.keySet());

        List<Map<String, Object>> roles = new ArrayList<>();
        for (String role : existingRoles) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", role);
            item.put("userCount", roleCounts.getOrDefault(role, 0L));
            item.put("isSystem", systemRoles.contains(role));
            roles.add(item);
        }

        return Result.success(roles);
    }

    /**
     * 新增自定义角色
     */
    @PostMapping("/roles")
    @Operation(summary = "新增自定义角色", description = "在工作空间下新增一个自定义角色")
    public Result<Map<String, Object>> createRole(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @RequestBody Map<String, String> body) {
        String roleName = body.get("name");
        if (roleName == null || roleName.isBlank()) {
            return Result.error(1200, "角色名称不能为空");
        }
        roleName = roleName.toLowerCase().replaceAll("[^a-z0-9_]", "");
        if (roleName.length() < 2 || roleName.length() > 50) {
            return Result.error(1200, "角色名称长度须在2-50之间（仅支持小写字母、数字、下划线）");
        }

        // 检查是否已存在
        List<String> systemRoles = List.of("owner", "admin", "engineer", "worker", "member");
        if (systemRoles.contains(roleName)) {
            return Result.error(1300, "系统角色不可重复创建: " + roleName);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", roleName);
        result.put("userCount", 0L);
        result.put("isSystem", false);
        log.info("自定义角色已创建: workspaceId={}, roleName={}", workspaceId, roleName);
        return Result.success(result);
    }
}

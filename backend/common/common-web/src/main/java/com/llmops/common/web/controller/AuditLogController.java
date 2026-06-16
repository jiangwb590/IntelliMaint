package com.llmops.common.web.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.entity.AuditLog;
import com.llmops.common.web.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 审计日志控制器
 */
@Slf4j
@RestController
@RequestMapping("/audit-logs")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    /**
     * 查询审计日志
     */
    @GetMapping
    public Result<Page<AuditLog>> search(
            @RequestParam(required = false) UUID workspaceId,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        try {
            Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
            Page<AuditLog> searchResult = auditLogService.search(workspaceId, userId, action,
                    resourceType, result, startTime, endTime, pageable);
            return Result.success(searchResult);
        } catch (Exception e) {
            log.error("查询审计日志失败: workspaceId={}, userId={}, error={}", workspaceId, userId, e.getMessage(), e);
            return Result.error(500, "查询审计日志失败: " + e.getMessage());
        }
    }

    /**
     * 获取审计日志详情
     */
    @GetMapping("/{id}")
    public Result<AuditLog> getById(@PathVariable UUID id) {
        try {
            return Result.success(auditLogService.findById(id).orElse(null));
        } catch (Exception e) {
            log.error("获取审计日志详情失败: id={}, error={}", id, e.getMessage(), e);
            return Result.error(500, "获取审计日志详情失败: " + e.getMessage());
        }
    }

    /**
     * 根据工作空间查询审计日志
     */
    @GetMapping("/workspace/{workspaceId}")
    public Result<Page<AuditLog>> findByWorkspace(
            @PathVariable UUID workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        try {
            Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
            return Result.success(auditLogService.findByWorkspace(workspaceId, pageable));
        } catch (Exception e) {
            log.error("按工作空间查询审计日志失败: workspaceId={}, error={}", workspaceId, e.getMessage(), e);
            return Result.error(500, "查询审计日志失败: " + e.getMessage());
        }
    }

    /**
     * 根据用户查询审计日志
     */
    @GetMapping("/user/{userId}")
    public Result<Page<AuditLog>> findByUser(
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        try {
            Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
            return Result.success(auditLogService.findByUser(userId, pageable));
        } catch (Exception e) {
            log.error("按用户查询审计日志失败: userId={}, error={}", userId, e.getMessage(), e);
            return Result.error(500, "查询审计日志失败: " + e.getMessage());
        }
    }

    /**
     * 统计操作次数
     */
    @GetMapping("/stats/count")
    public Result<Long> countOperations(
            @RequestParam UUID workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {

        try {
            return Result.success(auditLogService.countOperations(workspaceId, startTime, endTime));
        } catch (Exception e) {
            log.error("统计审计日志操作次数失败: workspaceId={}, error={}", workspaceId, e.getMessage(), e);
            return Result.error(500, "统计操作次数失败: " + e.getMessage());
        }
    }

    /**
     * 按操作类型统计
     */
    @GetMapping("/stats/by-action")
    public Result<Map<String, Long>> countByAction(
            @RequestParam UUID workspaceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endTime) {

        try {
            return Result.success(auditLogService.countByAction(workspaceId, startTime, endTime));
        } catch (Exception e) {
            log.error("按操作类型统计审计日志失败: workspaceId={}, error={}", workspaceId, e.getMessage(), e);
            return Result.error(500, "统计操作类型失败: " + e.getMessage());
        }
    }

    /**
     * 清理过期日志（管理员）
     */
    @DeleteMapping("/clean")
    public Result<Void> cleanOldLogs(@RequestParam(defaultValue = "90") int daysToKeep) {
        try {
            auditLogService.cleanOldLogs(daysToKeep);
            return Result.success();
        } catch (Exception e) {
            log.error("清理审计日志失败: daysToKeep={}, error={}", daysToKeep, e.getMessage(), e);
            return Result.error(500, "清理日志失败: " + e.getMessage());
        }
    }
}

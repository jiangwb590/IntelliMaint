package com.llmops.conversation.controller;

import com.llmops.common.result.Result;
import com.llmops.conversation.dto.LongTermMemoryDTO;
import com.llmops.conversation.service.LongTermMemoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * 长期记忆控制器
 */
@Tag(name = "长期记忆", description = "长期记忆管理接口")
@RestController
@RequestMapping("/memories")
@RequiredArgsConstructor
public class LongTermMemoryController {

    private final LongTermMemoryService memoryService;

    @Operation(summary = "获取应用的所有记忆")
    @GetMapping("/app/{appId}")
    public Result<List<LongTermMemoryDTO>> getMemoriesByAppId(@PathVariable UUID appId) {
        return Result.success(memoryService.getMemoriesByAppId(appId));
    }

    @Operation(summary = "获取指定类型的记忆")
    @GetMapping("/app/{appId}/type/{memoryType}")
    public Result<List<LongTermMemoryDTO>> getMemoriesByType(
            @PathVariable UUID appId,
            @PathVariable String memoryType) {
        return Result.success(memoryService.getMemoriesByType(appId, memoryType));
    }

    @Operation(summary = "搜索记忆")
    @GetMapping("/app/{appId}/search")
    public Result<List<LongTermMemoryDTO>> searchMemories(
            @PathVariable UUID appId,
            @RequestParam String keyword) {
        return Result.success(memoryService.searchMemories(appId, keyword));
    }

    @Operation(summary = "获取上下文记忆")
    @GetMapping("/app/{appId}/context")
    public Result<String> getContextMemories(
            @PathVariable UUID appId,
            @RequestParam(defaultValue = "5") int maxMemories) {
        return Result.success(memoryService.getContextMemories(appId, maxMemories));
    }

    @Operation(summary = "手动生成摘要")
    @PostMapping("/app/{appId}/conversation/{conversationId}/summary")
    public Result<LongTermMemoryDTO> generateSummary(
            @PathVariable UUID appId,
            @PathVariable UUID conversationId,
            @RequestHeader(value = "X-Workspace-Id", required = false) UUID workspaceId) {
        return Result.success(memoryService.generateSummary(appId, conversationId, workspaceId));
    }

    @Operation(summary = "添加用户偏好")
    @PostMapping("/app/{appId}/preference")
    public Result<LongTermMemoryDTO> addPreference(
            @PathVariable UUID appId,
            @RequestParam String preference,
            @RequestParam(required = false) Double importanceScore) {
        return Result.success(memoryService.addPreference(appId, preference, importanceScore));
    }

    @Operation(summary = "添加关键事实")
    @PostMapping("/app/{appId}/fact")
    public Result<LongTermMemoryDTO> addFact(
            @PathVariable UUID appId,
            @RequestParam String fact,
            @RequestParam(required = false) Double importanceScore,
            @RequestParam(required = false) List<String> keywords) {
        return Result.success(memoryService.addFact(appId, fact, importanceScore, keywords));
    }

    @Operation(summary = "更新记忆重要性")
    @PutMapping("/{memoryId}/importance")
    public Result<LongTermMemoryDTO> updateImportance(
            @PathVariable UUID memoryId,
            @RequestParam Double importanceScore) {
        return Result.success(memoryService.updateImportance(memoryId, importanceScore));
    }

    @Operation(summary = "删除记忆")
    @DeleteMapping("/{memoryId}")
    public Result<Void> deleteMemory(@PathVariable UUID memoryId) {
        memoryService.deleteMemory(memoryId);
        return Result.success();
    }

    @Operation(summary = "删除应用的所有记忆")
    @DeleteMapping("/app/{appId}")
    public Result<Void> deleteAllMemories(@PathVariable UUID appId) {
        memoryService.deleteAllMemories(appId);
        return Result.success();
    }
}

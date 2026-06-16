package com.llmops.ai.prompt.controller;

import com.llmops.ai.prompt.dto.*;
import com.llmops.ai.prompt.service.PromptService;
import com.llmops.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Prompt 内部 API 控制器（供其他微服务调用）
 */
@RestController
@RequestMapping("/api/internal/prompts")
@RequiredArgsConstructor
public class PromptInternalController {

    private final PromptService promptService;

    /**
     * 渲染 Prompt
     */
    @PostMapping("/render")
    public Result<RenderPromptResponse> renderPrompt(@RequestBody RenderPromptRequest request) {
        return Result.success(promptService.renderPrompt(request));
    }

    /**
     * 获取 Prompt 模板详情
     */
    @GetMapping("/{templateId}")
    public Result<PromptTemplateDTO> getPromptTemplate(@PathVariable UUID templateId) {
        return Result.success(promptService.getPrompt(templateId));
    }

    /**
     * 获取指定版本
     */
    @GetMapping("/{templateId}/versions/{version}")
    public Result<PromptVersionDTO> getPromptVersion(
            @PathVariable UUID templateId,
            @PathVariable String version) {
        return Result.success(promptService.getVersion(templateId, version));
    }
}
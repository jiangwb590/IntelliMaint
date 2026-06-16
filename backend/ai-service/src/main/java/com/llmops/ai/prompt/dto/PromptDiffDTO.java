package com.llmops.ai.prompt.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Prompt版本对比DTO
 */
@Data
@Builder
public class PromptDiffDTO {

    private String version1;
    private String version2;

    private String content1;
    private String content2;

    private List<DiffLine> contentDiff;

    private String systemPrompt1;
    private String systemPrompt2;

    private List<DiffLine> systemPromptDiff;

    @Data
    @Builder
    public static class DiffLine {
        private String type; // added, removed, unchanged
        private String content;
        private Integer lineNumber1;
        private Integer lineNumber2;
    }
}

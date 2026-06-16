package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * 文档DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentDTO {

    private UUID id;
    private UUID knowledgeBaseId;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String fileUrl;
    private String content;
    private Map<String, Object> metadata;
    private String status;
    private String errorMessage;
    private LocalDateTime processedAt;
    private LocalDateTime createdAt;
    private Integer charCount;
    private Integer chunkCount;
}

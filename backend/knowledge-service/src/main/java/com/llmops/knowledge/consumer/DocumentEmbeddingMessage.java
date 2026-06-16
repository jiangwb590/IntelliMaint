package com.llmops.knowledge.consumer;

import lombok.Data;

import java.util.UUID;

/**
 * 文档向量化消息
 */
@Data
public class DocumentEmbeddingMessage {
    private UUID documentId;
    private UUID knowledgeBaseId;

    // 分片配置参数（用于重新分片）
    private String segmentMode = "auto";
    private Integer chunkSize = 500;
    private Integer chunkOverlap = 50;
    private String separator;
    private Integer maxLength = 1000;
}

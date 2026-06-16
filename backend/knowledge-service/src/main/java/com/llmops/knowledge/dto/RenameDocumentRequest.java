package com.llmops.knowledge.dto;

import lombok.Data;

/**
 * 重命名文档请求
 */
@Data
public class RenameDocumentRequest {

    /**
     * 新文件名
     */
    private String fileName;
}

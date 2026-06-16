package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 上传结果DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UploadResultDTO {

    private UUID documentId;
    private String fileName;
    private String fileUrl;
    private Long fileSize;
    private String status;
    private String message;
}

package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 多模态诊断请求DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultimodalDiagnosisRequestDTO {

    /** 设备ID（可选） */
    private String equipmentId;

    /** 设备名称（可选，如果没有设备ID） */
    private String equipmentName;

    /** 故障描述（可选） */
    private String description;

    /** 诊断类型：image/audio/text */
    private String diagnosisType;

    /** 文件URL列表 */
    private List<String> fileUrls;

    /** 文件类型列表 */
    private List<String> fileTypes;
}

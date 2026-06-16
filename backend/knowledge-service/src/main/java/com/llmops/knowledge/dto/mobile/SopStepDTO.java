package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SOP 步骤 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SopStepDTO {
    private Integer seq;
    private String action;
    private String detail;
    private String expectedResult;
    private String verificationMethod;
}

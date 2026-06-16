package com.llmops.knowledge.dto;

import lombok.Data;

@Data
public class FaultCaseTransitionRequestDTO {
    private String toStatus;
    private String remark;
}

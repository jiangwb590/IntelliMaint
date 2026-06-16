package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class ProcessParameterDTO {
    private UUID id;
    private UUID processDocumentId;
    private String processStep;
    private String parameterName;
    private String parameterValue;
    private BigDecimal minValue;
    private BigDecimal maxValue;
    private String unit;
    private String sourceText;
    private BigDecimal confidence;
}

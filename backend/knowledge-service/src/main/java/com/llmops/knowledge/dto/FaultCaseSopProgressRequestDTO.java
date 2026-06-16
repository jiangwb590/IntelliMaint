package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class FaultCaseSopProgressRequestDTO {
 private Integer sopProgress;
 private List<Map<String, Object>> sopSteps;
 private String remark;
}

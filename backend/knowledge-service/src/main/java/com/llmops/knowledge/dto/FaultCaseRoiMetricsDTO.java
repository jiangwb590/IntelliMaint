package com.llmops.knowledge.dto;

import lombok.Data;

@Data
public class FaultCaseRoiMetricsDTO {
 private Long totalCases;
 private Long closedCases;
 private Double avgMttrHours;
 private Double repeatFaultRate;
 private Long overdueTaskCount;
 private Double sopAdoptionRate;
}

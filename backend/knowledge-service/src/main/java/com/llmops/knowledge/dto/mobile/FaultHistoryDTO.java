package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 故障历史 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaultHistoryDTO {
    private String id;
    private String title;
    private String status;
    private String faultType;
    private String occurredAt;
    private String resolvedAt;
    private String rootCause;
    private Integer durationHours;
}

package com.llmops.knowledge.dto.mobile;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 完成工单请求 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteWorkOrderDTO {
    private String remark;
    private List<String> photoUrls;
    private Boolean faultResolved;
    private String rootCause;
    private String solution;
}

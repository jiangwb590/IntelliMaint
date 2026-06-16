package com.llmops.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 多模态诊断结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MultimodalDiagnosisResultDTO {

    /** 诊断ID */
    private String diagnosisId;

    /** 诊断状态 */
    private String status;

    /** 识别到的故障类型 */
    private String faultType;

    /** 故障描述 */
    private String faultDescription;

    /** 可能原因列表 */
    private List<FaultCause> possibleCauses;

    /** 推荐解决方案 */
    private List<RecommendedSolution> recommendedSolutions;

    /** 置信度 */
    private BigDecimal confidence;

    /** 相似案例 */
    private List<SimilarCase> similarCases;

    /** AI建议 */
    private String aiSuggestion;

    /** 下一步操作建议 */
    private List<String> nextSteps;

    /**
     * 故障原因
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FaultCause {
        private String cause;
        private BigDecimal probability;
        private String explanation;
    }

    /**
     * 推荐解决方案
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecommendedSolution {
        private String solution;
        private String difficulty;
        private Integer estimatedTime;
        private List<String> requiredTools;
    }

    /**
     * 相似案例
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SimilarCase {
        private String caseId;
        private String title;
        private BigDecimal similarity;
        private String resolution;
    }
}

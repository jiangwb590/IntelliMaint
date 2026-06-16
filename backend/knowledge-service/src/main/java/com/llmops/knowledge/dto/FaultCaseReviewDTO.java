package com.llmops.knowledge.dto;

import lombok.Data;

@Data
public class FaultCaseReviewDTO {
    private String rootCause;
    private String solution;
    private String preventiveMeasures;
    private Integer difficulty;
    private String category;
    private String lessonsLearned;
}

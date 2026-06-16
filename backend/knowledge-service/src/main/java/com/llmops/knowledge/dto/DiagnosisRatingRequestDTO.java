package com.llmops.knowledge.dto;

import lombok.Data;

@Data
public class DiagnosisRatingRequestDTO {
    private Integer rating;
    private String comment;
}

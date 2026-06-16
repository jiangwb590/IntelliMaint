package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class DiagnosisRequestDTO {
    private UUID id;
    private UUID equipmentId;
    private String title;
    private String description;
    private List<String> imageUrls;
    private String status;
    private String diagnosis;
    private String solution;
}

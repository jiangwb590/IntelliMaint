package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.UUID;

@Data
public class EquipmentTypeDictDTO {
    private UUID id;
    private String code;
    private String label;
    private String description;
    private Integer sortOrder;
    private Boolean isActive;
}

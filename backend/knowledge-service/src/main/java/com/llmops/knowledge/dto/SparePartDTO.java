package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class SparePartDTO {
    private UUID id;
    private UUID equipmentId;
    private String name;
    private String partNumber;
    private String supplier;
    private BigDecimal price;
    private Integer stockQuantity;
    private Integer minQuantity;
    private String description;
}

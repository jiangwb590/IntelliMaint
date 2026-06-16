package com.llmops.knowledge.dto;

import lombok.Data;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

@Data
public class EquipmentDTO {
    private UUID id;
    private String name;
    private String equipmentCode;
    private String equipmentType;
    private String model;
    private String manufacturer;
    private String location;
    private LocalDate purchaseDate;
    private String description;
    private Map<String, Object> technicalParams;
    private String status;
    private Integer faultCount;
}

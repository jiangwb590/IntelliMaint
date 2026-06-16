package com.llmops.knowledge.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class MaintenanceRecordDTO {
    private UUID id;
    private UUID equipmentId;
    private String title;
    private String maintenanceType;
    private LocalDateTime maintenanceDate;
    private String description;
    private String technician;
    private BigDecimal cost;
    private String partsUsed;
    private String status;
}

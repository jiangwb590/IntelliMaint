package com.llmops.knowledge.entity;

import com.llmops.common.web.base.BaseEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "equipment")
public class Equipment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "equipment_code", length = 100)
    private String equipmentCode;

    @Column(name = "equipment_type", length = 100)
    private String equipmentType;

    @Column(length = 100)
    private String model;

    @Column(length = 100)
    private String manufacturer;

    @Column(length = 200)
    private String location;

    @Column(name = "purchase_date")
    private java.time.LocalDate purchaseDate;

    @Column(columnDefinition = "TEXT")
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "technical_params")
    private Map<String, Object> technicalParams;

    @Column(length = 50)
    private String status = "normal";

    @Column(name = "fault_count")
    private Integer faultCount = 0;
}

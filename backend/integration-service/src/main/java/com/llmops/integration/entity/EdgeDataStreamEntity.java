package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "edge_data_stream")
public class EdgeDataStreamEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "stream_code", nullable = false, length = 50)
    private String streamCode;

    @Column(length = 30)
    private String dataType; // NUMERIC/BOOLEAN/STRING/JSON

    @Column(name = "unit_of_measure", length = 20)
    private String unitOfMeasure;

    @Column(name = "sampling_interval_ms")
    private Integer samplingIntervalMs;

    @Column(name = "alert_rules", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<Map<String, Object>> alertRules;

    @Column(name = "is_enabled")
    private Boolean isEnabled;

    @Column(name = "last_value")
    private Double lastValue;

    @Column(name = "last_value_at")
    private LocalDateTime lastValueAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (isEnabled == null) isEnabled = true;
        if (samplingIntervalMs == null) samplingIntervalMs = 1000;
    }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}

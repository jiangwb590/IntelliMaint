package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 维护任务实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "maintenance_task")
public class MaintenanceTaskEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "code", unique = true, nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 30)
    private TaskType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", length = 20)
    private Priority priority;

    @Column(name = "equipment_id")
    private UUID equipmentId;

    @Column(name = "equipment_code", length = 50)
    private String equipmentCode;

    @Column(name = "equipment_name", length = 200)
    private String equipmentName;

    @Column(name = "equipment_location", length = 200)
    private String equipmentLocation;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "estimated_duration_minutes")
    private Integer estimatedDurationMinutes;

    @Column(name = "earliest_start_time")
    private LocalDateTime earliestStartTime;

    @Column(name = "latest_end_time")
    private LocalDateTime latestEndTime;

    @Column(name = "health_threshold")
    private Double healthThreshold;

    @Column(name = "current_health_score")
    private Double currentHealthScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private TaskStatus status;

    @Column(name = "fault_case_id")
    private UUID faultCaseId;

    @Column(name = "urgency_score")
    private Double urgencyScore;

    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // 枚举定义
    public enum TaskType {
        PREVENTIVE, CORRECTIVE, PREDICTIVE, INSPECTION, CALIBRATION
    }

    public enum Priority {
        CRITICAL(100), HIGH(75), MEDIUM(50), LOW(25);

        private final int score;

        Priority(int score) {
            this.score = score;
        }

        public int getScore() {
            return score;
        }
    }

    public enum TaskStatus {
        PENDING, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED, DEFERRED
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = TaskStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

package com.llmops.integration.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 技术人员实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "technician")
public class TechnicianEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "employee_code", unique = true, nullable = false, length = 50)
    private String employeeCode;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "team", length = 100)
    private String team;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private WorkStatus status;

    @Column(name = "current_location", length = 200)
    private String currentLocation;

    @Column(name = "current_task_id")
    private UUID currentTaskId;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "today_worked_minutes")
    private Integer todayWorkedMinutes;

    @Column(name = "max_daily_work_minutes")
    private Integer maxDailyWorkMinutes;

    @Column(name = "efficiency_factor")
    private Double efficiencyFactor;

    @Column(name = "skills", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<SkillJson> skills;

    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum WorkStatus {
        AVAILABLE, BUSY, OFF_DUTY, ON_LEAVE, TRAINING
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SkillJson {
        private String name;
        private String level;
        private LocalDateTime certificationExpiry;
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
            status = WorkStatus.AVAILABLE;
        }
        if (efficiencyFactor == null) {
            efficiencyFactor = 1.0;
        }
        if (maxDailyWorkMinutes == null) {
            maxDailyWorkMinutes = 480;
        }
        if (todayWorkedMinutes == null) {
            todayWorkedMinutes = 0;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

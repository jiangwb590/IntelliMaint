package com.llmops.integration.entity;

import com.llmops.integration.scheduling.MaintenanceTask;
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
 * 排程结果实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "maintenance_schedule")
public class MaintenanceScheduleEntity {

    @Id
    @GeneratedValue
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "name", length = 200)
    private String name;

    @Column(name = "schedule_date")
    private LocalDateTime scheduleDate;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private ScheduleStatus status;

    @Column(name = "items", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<ScheduleItemJson> items;

    @Column(name = "unscheduled_tasks", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<UnscheduledTaskJson> unscheduledTasks;

    @Column(name = "statistics", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private StatisticsJson statistics;

    @Column(name = "parameters", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private ParametersJson parameters;

    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum ScheduleStatus {
        DRAFT, PUBLISHED, IN_PROGRESS, COMPLETED, CANCELLED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleItemJson {
        private String taskId;
        private String taskCode;
        private String taskName;
        private String priority;
        private String technicianId;
        private String technicianName;
        private LocalDateTime plannedStartTime;
        private LocalDateTime plannedEndTime;
        private String location;
        private List<String> requiredParts;
        private double urgencyScore;
        private String notes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UnscheduledTaskJson {
        private String taskId;
        private String taskCode;
        private String taskName;
        private String reason;
        private List<String> missingResources;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatisticsJson {
        private int totalTasks;
        private int scheduledTasks;
        private int unscheduledTasks;
        private int totalTechnicians;
        private int activeTechnicians;
        private int totalWorkMinutes;
        private double averageUtilization;
        private int criticalTasksScheduled;
        private int highPriorityTasksScheduled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParametersJson {
        private String optimizationGoal;
        private boolean allowOvertime;
        private int maxOvertimeMinutes;
        private int breakMinutesBetweenTasks;
        private boolean considerSkillMatch;
        private boolean considerLocation;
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
            status = ScheduleStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

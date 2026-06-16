package com.llmops.integration.scheduling;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 维护排程计划
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceSchedule {

    /**
     * 排程ID
     */
    private UUID id;

    /**
     * 排程名称
     */
    private String name;

    /**
     * 排程日期
     */
    private LocalDateTime scheduleDate;

    /**
     * 排程时间范围
     */
    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /**
     * 排程状态: DRAFT(草稿), PUBLISHED(已发布), IN_PROGRESS(执行中), COMPLETED(已完成)
     */
    private ScheduleStatus status;

    /**
     * 排程项列表
     */
    private List<ScheduleItem> items;

    /**
     * 未排程任务列表（因资源不足等原因）
     */
    private List<UnscheduledTask> unscheduledTasks;

    /**
     * 排程统计
     */
    private ScheduleStatistics statistics;

    /**
     * 排程算法参数
     */
    private SchedulingParameters parameters;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 最后更新时间
     */
    private LocalDateTime updatedAt;

    // ==================== 枚举和内部类 ====================

    public enum ScheduleStatus {
        DRAFT("草稿"),
        PUBLISHED("已发布"),
        IN_PROGRESS("执行中"),
        COMPLETED("已完成"),
        CANCELLED("已取消");

        private final String description;

        ScheduleStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 排程项
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleItem {
        private UUID taskId;
        private String taskCode;
        private String taskName;
        private MaintenanceTask.Priority priority;
        private UUID technicianId;
        private String technicianName;
        private LocalDateTime plannedStartTime;
        private LocalDateTime plannedEndTime;
        private String location;
        private List<String> requiredParts;
        private double urgencyScore;
        private String notes;
    }

    /**
     * 未排程任务
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UnscheduledTask {
        private UUID taskId;
        private String taskCode;
        private String taskName;
        private String reason;
        private List<String> missingResources;
    }

    /**
     * 排程统计
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleStatistics {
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

    /**
     * 排程算法参数
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SchedulingParameters {
        /**
         * 优化目标: MINIMIZE_MAKESPAN(最短完成时间), MAXIMIZE_UTILIZATION(最大化资源利用), 
         *          BALANCE_WORKLOAD(均衡工作负载)
         */
        private OptimizationGoal optimizationGoal;

        /**
         * 是否允许加班
         */
        private boolean allowOvertime;

        /**
         * 最大加班时长（分钟）
         */
        private int maxOvertimeMinutes;

        /**
         * 任务间休息时间（分钟）
         */
        private int breakMinutesBetweenTasks;

        /**
         * 是否考虑技能匹配
         */
        private boolean considerSkillMatch;

        /**
         * 是否考虑位置距离
         */
        private boolean considerLocation;

        public enum OptimizationGoal {
            MINIMIZE_MAKESPAN,
            MAXIMIZE_UTILIZATION,
            BALANCE_WORKLOAD,
            MAXIMIZE_PRIORITY
        }
    }
}

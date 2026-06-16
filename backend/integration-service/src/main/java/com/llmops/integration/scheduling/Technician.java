package com.llmops.integration.scheduling;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 技术人员模型
 * 
 * 表示可执行维护任务的技术人员
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Technician {

    /**
     * 人员ID
     */
    private UUID id;

    /**
     * 工号
     */
    private String employeeCode;

    /**
     * 姓名
     */
    private String name;

    /**
     * 技能列表
     */
    private List<Skill> skills;

    /**
     * 班组
     */
    private String team;

    /**
     * 当前工作状态: AVAILABLE(空闲), BUSY(工作中), OFF_DUTY(下班), ON_LEAVE(休假)
     */
    private WorkStatus status;

    /**
     * 当前位置
     */
    private String currentLocation;

    /**
     * 当前任务ID（如果正在执行任务）
     */
    private UUID currentTaskId;

    /**
     * 已安排的任务列表
     */
    private List<AssignedTask> assignedTasks;

    /**
     * 工作时段
     */
    private List<TimeWindow> workShifts;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 今日已工作时长（分钟）
     */
    private int todayWorkedMinutes;

    /**
     * 每日最大工作时长（分钟）
     */
    private int maxDailyWorkMinutes;

    /**
     * 效率系数（0.5-1.5，用于调整任务预估时间）
     */
    private double efficiencyFactor;

    // ==================== 枚举和内部类 ====================

    public enum WorkStatus {
        AVAILABLE("空闲"),
        BUSY("工作中"),
        OFF_DUTY("下班"),
        ON_LEAVE("休假"),
        TRAINING("培训中");

        private final String description;

        WorkStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 技能
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Skill {
        /**
         * 技能名称
         */
        private String name;

        /**
         * 技能等级: JUNIOR(初级), INTERMEDIATE(中级), SENIOR(高级), EXPERT(专家)
         */
        private SkillLevel level;

        /**
         * 认证到期日期
         */
        private LocalDateTime certificationExpiry;

        public enum SkillLevel {
            JUNIOR(1, "初级"),
            INTERMEDIATE(2, "中级"),
            SENIOR(3, "高级"),
            EXPERT(4, "专家");

            private final int level;
            private final String description;

            SkillLevel(int level, String description) {
                this.level = level;
                this.description = description;
            }

            public int getLevel() {
                return level;
            }

            public String getDescription() {
                return description;
            }
        }
    }

    /**
     * 已分配的任务
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssignedTask {
        private UUID taskId;
        private LocalDateTime scheduledStartTime;
        private LocalDateTime scheduledEndTime;
        private boolean confirmed;
    }

    /**
     * 检查是否具备所需技能
     */
    public boolean hasRequiredSkill(String skillName, Skill.SkillLevel minLevel) {
        if (skills == null) return false;
        
        return skills.stream()
                .anyMatch(skill -> skill.getName().equals(skillName) 
                        && skill.getLevel().getLevel() >= minLevel.getLevel());
    }

    /**
     * 检查在指定时间是否可用
     */
    public boolean isAvailableAt(LocalDateTime time, Duration duration) {
        if (status != WorkStatus.AVAILABLE && status != WorkStatus.BUSY) {
            return false;
        }

        // 检查是否在班次内
        boolean inShift = false;
        if (workShifts != null) {
            for (TimeWindow shift : workShifts) {
                if (shift.isApplicableAt(time)) {
                    inShift = true;
                    break;
                }
            }
        }

        if (!inShift) return false;

        // 检查是否有任务冲突
        if (assignedTasks != null) {
            LocalDateTime endTime = time.plus(duration);
            for (AssignedTask task : assignedTasks) {
                if (time.isBefore(task.getScheduledEndTime()) 
                        && endTime.isAfter(task.getScheduledStartTime())) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * 计算调整后的任务时间
     */
    public int getAdjustedDuration(int baseDurationMinutes) {
        return (int) Math.ceil(baseDurationMinutes / efficiencyFactor);
    }
}

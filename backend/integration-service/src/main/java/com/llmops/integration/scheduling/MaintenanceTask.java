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
 * 维护任务模型
 * 
 * 表示一个需要排程的维护任务
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MaintenanceTask {

    /**
     * 任务ID
     */
    private UUID id;

    /**
     * 任务编码
     */
    private String code;

    /**
     * 任务名称
     */
    private String name;

    /**
     * 任务类型: PREVENTIVE(预防性), CORRECTIVE(纠正性), PREDICTIVE(预测性)
     */
    private TaskType type;

    /**
     * 优先级: CRITICAL(紧急), HIGH(高), MEDIUM(中), LOW(低)
     */
    private Priority priority;

    /**
     * 关联设备ID
     */
    private UUID equipmentId;

    /**
     * 设备编码
     */
    private String equipmentCode;

    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 设备位置
     */
    private String equipmentLocation;

    /**
     * 维护内容描述
     */
    private String description;

    /**
     * 预计工时（分钟）
     */
    private int estimatedDurationMinutes;

    /**
     * 所需技能列表
     */
    private List<String> requiredSkills;

    /**
     * 所需备件列表 (备件ID -> 数量)
     */
    private List<PartRequirement> requiredParts;

    /**
     * 最早开始时间
     */
    private LocalDateTime earliestStartTime;

    /**
     * 最晚完成时间（截止时间）
     */
    private LocalDateTime latestEndTime;

    /**
     * 维护窗口（可选，指定只能在某些时间段执行）
     */
    private List<TimeWindow> maintenanceWindows;

    /**
     * 健康度阈值（预测性维护时使用）
     */
    private double healthThreshold;

    /**
     * 当前健康度
     */
    private double currentHealthScore;

    /**
     * 任务状态: PENDING(待排程), SCHEDULED(已排程), IN_PROGRESS(进行中), COMPLETED(已完成), CANCELLED(已取消)
     */
    private TaskStatus status;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 关联的故障案例ID
     */
    private UUID faultCaseId;

    /**
     * 任务紧急度评分 (0-100)
     * 综合考虑优先级、截止时间、健康度等因素
     */
    private double urgencyScore;

    // ==================== 枚举定义 ====================

    public enum TaskType {
        PREVENTIVE("预防性维护"),
        CORRECTIVE("纠正性维护"),
        PREDICTIVE("预测性维护"),
        INSPECTION("巡检"),
        CALIBRATION("校准");

        private final String description;

        TaskType(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    public enum Priority {
        CRITICAL(100, "紧急"),
        HIGH(75, "高"),
        MEDIUM(50, "中"),
        LOW(25, "低");

        private final int score;
        private final String description;

        Priority(int score, String description) {
            this.score = score;
            this.description = description;
        }

        public int getScore() {
            return score;
        }

        public String getDescription() {
            return description;
        }
    }

    public enum TaskStatus {
        PENDING("待排程"),
        SCHEDULED("已排程"),
        IN_PROGRESS("进行中"),
        COMPLETED("已完成"),
        CANCELLED("已取消"),
        DEFERRED("已延期");

        private final String description;

        TaskStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 计算任务紧急度评分
     */
    public void calculateUrgencyScore(LocalDateTime now) {
        double score = 0;

        // 基础优先级分数 (0-40)
        score += priority.getScore() * 0.4;

        // 时间紧迫度 (0-30)
        if (latestEndTime != null) {
            Duration timeUntilDeadline = Duration.between(now, latestEndTime);
            if (timeUntilDeadline.isNegative()) {
                score += 30; // 已过期，最高分
            } else if (timeUntilDeadline.toHours() < 4) {
                score += 30;
            } else if (timeUntilDeadline.toHours() < 24) {
                score += 20;
            } else if (timeUntilDeadline.toDays() < 3) {
                score += 10;
            }
        }

        // 健康度影响 (0-30)
        if (type == TaskType.PREDICTIVE && currentHealthScore < healthThreshold) {
            double healthGap = healthThreshold - currentHealthScore;
            score += Math.min(30, healthGap * 0.6);
        }

        this.urgencyScore = Math.min(100, score);
    }
}

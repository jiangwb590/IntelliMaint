package com.llmops.knowledge.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * ML训练样本实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "training_sample")
public class TrainingSample {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "equipment_id")
    private UUID equipmentId;

    @Column(name = "equipment_type", length = 100)
    private String equipmentType;

    // 振动特征
    @Column(name = "vibration_mean")
    private BigDecimal vibrationMean;

    @Column(name = "vibration_std")
    private BigDecimal vibrationStd;

    @Column(name = "vibration_max")
    private BigDecimal vibrationMax;

    @Column(name = "vibration_trend")
    private BigDecimal vibrationTrend;

    // 温度特征
    @Column(name = "temperature_mean")
    private BigDecimal temperatureMean;

    @Column(name = "temperature_std")
    private BigDecimal temperatureStd;

    @Column(name = "temperature_max")
    private BigDecimal temperatureMax;

    @Column(name = "temperature_trend")
    private BigDecimal temperatureTrend;

    // 电流特征
    @Column(name = "current_mean")
    private BigDecimal currentMean;

    @Column(name = "current_std")
    private BigDecimal currentStd;

    @Column(name = "current_max")
    private BigDecimal currentMax;

    @Column(name = "current_trend")
    private BigDecimal currentTrend;

    // 压力特征
    @Column(name = "pressure_mean")
    private BigDecimal pressureMean;

    @Column(name = "pressure_std")
    private BigDecimal pressureStd;

    // 设备特征
    @Column(name = "running_hours")
    private Integer runningHours;

    @Column(name = "historical_faults")
    private Integer historicalFaults;

    @Column(name = "days_since_maintenance")
    private Integer daysSinceMaintenance;

    // 标签
    @Column(name = "fault_occurred", nullable = false)
    private Boolean faultOccurred;

    @Column(name = "fault_type", length = 100)
    private String faultType;

    @Column(name = "time_to_fault_hours")
    private Integer timeToFaultHours;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

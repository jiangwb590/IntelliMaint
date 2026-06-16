package com.llmops.knowledge.repository;

import com.llmops.knowledge.entity.SensorData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SensorDataRepository extends JpaRepository<SensorData, UUID> {

    /**
     * 查询设备最新传感器数据
     */
    Optional<SensorData> findFirstByEquipmentIdOrderByTimestampDesc(UUID equipmentId);

    /**
     * 查询设备指定类型的最新数据
     */
    Optional<SensorData> findFirstByEquipmentIdAndSensorTypeOrderByTimestampDesc(
            UUID equipmentId, String sensorType);

    /**
     * 查询设备时间范围内的传感器数据
     */
    List<SensorData> findByEquipmentIdAndTimestampBetweenOrderByTimestampDesc(
            UUID equipmentId, LocalDateTime start, LocalDateTime end);

    /**
     * 查询工作空间下的异常数据
     */
    List<SensorData> findByWorkspaceIdAndIsAbnormalTrueOrderByTimestampDesc(UUID workspaceId);

    /**
     * 统计设备指定时间范围内的异常数据数量
     */
    @Query("SELECT COUNT(s) FROM SensorData s WHERE s.equipmentId = :equipmentId " +
            "AND s.timestamp >= :startTime AND s.isAbnormal = true")
    Integer countAbnormalByEquipmentIdAndTimeAfter(
            @Param("equipmentId") UUID equipmentId,
            @Param("startTime") LocalDateTime startTime);

    /**
     * 查询设备各类型传感器的最新数据
     */
    @Query("SELECT s FROM SensorData s WHERE s.equipmentId = :equipmentId " +
            "AND s.timestamp = (SELECT MAX(s2.timestamp) FROM SensorData s2 " +
            "WHERE s2.equipmentId = :equipmentId AND s2.sensorType = s.sensorType)")
    List<SensorData> findLatestByEquipmentIdGroupByType(@Param("equipmentId") UUID equipmentId);

    /**
     * 查询工作空间下的最新异常数据
     */
    @Query("SELECT s FROM SensorData s WHERE s.workspaceId = :workspaceId " +
            "AND s.isAbnormal = true AND s.timestamp >= :startTime " +
            "ORDER BY s.timestamp DESC")
    List<SensorData> findRecentAbnormalByWorkspaceId(
            @Param("workspaceId") UUID workspaceId,
            @Param("startTime") LocalDateTime startTime);

    /**
     * 查询设备指定类型时间范围内的传感器数据(升序)
     */
    List<SensorData> findByEquipmentIdAndSensorTypeAndTimestampBetweenOrderByTimestampAsc(
            UUID equipmentId, String sensorType, LocalDateTime start, LocalDateTime end);

    /**
     * 删除指定时间之前的数据（数据清理）
     */
    void deleteByTimestampBefore(LocalDateTime timestamp);
}

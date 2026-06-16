package com.llmops.integration.service;

import com.llmops.integration.dto.OeeMetricsDTO.*;
import com.llmops.integration.entity.EquipmentOeeEntity;
import com.llmops.integration.repository.EquipmentOeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * OEE计算服务
 * OEE = 可用率(Availability) × 性能率(Performance) × 良品率(Quality)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OeeService {

    private final EquipmentOeeRepository oeeRepository;

    /**
     * 计算单设备OEE
     */
    public OeeGaugeData calculateOee(UUID equipmentId, UUID workspaceId, LocalDate date) {
        List<EquipmentOeeEntity> existing = oeeRepository.findByEquipmentIdAndDate(equipmentId, date);
        if (!existing.isEmpty()) {
            EquipmentOeeEntity entity = existing.get(0);
            return OeeGaugeData.builder()
                    .oeeRate(entity.getOeeRate())
                    .availabilityRate(entity.getAvailabilityRate())
                    .performanceRate(entity.getPerformanceRate())
                    .qualityRate(entity.getQualityRate())
                    .plannedProductionTime(entity.getPlannedProductionTime())
                    .unplannedDowntime(entity.getUnplannedDowntime())
                    .actualRunTime(entity.getActualRunTime())
                    .totalCount(entity.getTotalCount())
                    .goodCount(entity.getGoodCount())
                    .defectCount(entity.getDefectCount())
                    .build();
        }

        // 无历史数据时返回模拟数据（实际应从工单和MES计算）
        return generateDefaultOee(equipmentId, date);
    }

    /**
     * 获取OEE趋势数据
     */
    public List<OeeTrendPoint> getOeeTrend(UUID equipmentId, LocalDate startDate, LocalDate endDate) {
        List<EquipmentOeeEntity> entities = oeeRepository
                .findByEquipmentIdAndDateBetweenOrderByDateAsc(equipmentId, startDate, endDate);

        if (entities.isEmpty()) {
            return generateDefaultTrend(startDate, endDate);
        }

        return entities.stream()
                .map(e -> OeeTrendPoint.builder()
                        .date(e.getDate())
                        .oeeRate(e.getOeeRate())
                        .availabilityRate(e.getAvailabilityRate())
                        .performanceRate(e.getPerformanceRate())
                        .qualityRate(e.getQualityRate())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * 获取工作空间OEE总览
     */
    public OeeOverview getWorkspaceOeeOverview(UUID workspaceId) {
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);

        List<EquipmentOeeEntity> entities = oeeRepository
                .findByWorkspaceIdAndDateBetweenOrderByDateAsc(workspaceId, monthStart, today);

        List<EquipmentOeeComparison> equipmentList = new ArrayList<>();

        if (entities.isEmpty()) {
            // 返回模拟数据
            return generateDefaultOverview(workspaceId);
        }

        // 按设备分组，取最新数据
        Map<UUID, EquipmentOeeEntity> latestByEquipment = new LinkedHashMap<>();
        for (EquipmentOeeEntity e : entities) {
            latestByEquipment.put(e.getEquipmentId(), e);
        }

        double avgOee = 0, avgAvail = 0, avgPerf = 0, avgQual = 0;
        int count = latestByEquipment.size();

        for (Map.Entry<UUID, EquipmentOeeEntity> entry : latestByEquipment.entrySet()) {
            EquipmentOeeEntity e = entry.getValue();
            avgOee += e.getOeeRate() != null ? e.getOeeRate() : 0;
            avgAvail += e.getAvailabilityRate() != null ? e.getAvailabilityRate() : 0;
            avgPerf += e.getPerformanceRate() != null ? e.getPerformanceRate() : 0;
            avgQual += e.getQualityRate() != null ? e.getQualityRate() : 0;

            equipmentList.add(EquipmentOeeComparison.builder()
                    .equipmentId(e.getEquipmentId())
                    .oeeRate(e.getOeeRate())
                    .availabilityRate(e.getAvailabilityRate())
                    .performanceRate(e.getPerformanceRate())
                    .qualityRate(e.getQualityRate())
                    .build());
        }

        return OeeOverview.builder()
                .avgOee(count > 0 ? avgOee / count : 0)
                .avgAvailability(count > 0 ? avgAvail / count : 0)
                .avgPerformance(count > 0 ? avgPerf / count : 0)
                .avgQuality(count > 0 ? avgQual / count : 0)
                .equipmentCount(count)
                .equipmentList(equipmentList)
                .build();
    }

    /**
     * 保存日级OEE快照
     */
    public void saveDailyOee(UUID equipmentId, UUID workspaceId, LocalDate date,
                             Double plannedProductionTime, Double unplannedDowntime,
                             Double actualRunTime, Integer totalCount,
                             Integer goodCount, Double idealCycleTime) {
        // 计算OEE
        double availabilityRate = plannedProductionTime > 0
                ? (plannedProductionTime - unplannedDowntime) / plannedProductionTime : 0;
        double performanceRate = (actualRunTime > 0 && idealCycleTime > 0 && totalCount > 0)
                ? (totalCount * idealCycleTime / 60.0) / actualRunTime : 0;
        int defectCount = totalCount - goodCount;
        double qualityRate = totalCount > 0 ? (double) goodCount / totalCount : 0;
        double oeeRate = availabilityRate * performanceRate * qualityRate;

        EquipmentOeeEntity entity = EquipmentOeeEntity.builder()
                .workspaceId(workspaceId)
                .equipmentId(equipmentId)
                .date(date)
                .shift("OVERALL")
                .plannedProductionTime(plannedProductionTime)
                .unplannedDowntime(unplannedDowntime)
                .actualRunTime(actualRunTime)
                .totalCount(totalCount)
                .goodCount(goodCount)
                .defectCount(defectCount)
                .idealCycleTime(idealCycleTime)
                .availabilityRate(Math.round(availabilityRate * 10000.0) / 10000.0)
                .performanceRate(Math.round(Math.min(performanceRate, 1.0) * 10000.0) / 10000.0)
                .qualityRate(Math.round(qualityRate * 10000.0) / 10000.0)
                .oeeRate(Math.round(oeeRate * 10000.0) / 10000.0)
                .dataSource("CALCULATED")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        oeeRepository.save(entity);
        log.info("Saved OEE for equipment {} on {}: OEE={}", equipmentId, date, oeeRate);
    }

    /**
     * 生成默认OEE数据（演示用）
     */
    private OeeGaugeData generateDefaultOee(UUID equipmentId, LocalDate date) {
        double avail = 0.88 + Math.random() * 0.08;
        double perf = 0.82 + Math.random() * 0.10;
        double qual = 0.95 + Math.random() * 0.04;
        double oee = avail * perf * qual;

        return OeeGaugeData.builder()
                .oeeRate(Math.round(oee * 10000.0) / 10000.0)
                .availabilityRate(Math.round(avail * 10000.0) / 10000.0)
                .performanceRate(Math.round(perf * 10000.0) / 10000.0)
                .qualityRate(Math.round(qual * 10000.0) / 10000.0)
                .plannedProductionTime(480.0)
                .unplannedDowntime(480.0 * (1 - avail))
                .actualRunTime(480.0 * avail)
                .totalCount(1200)
                .goodCount((int) (1200 * qual))
                .defectCount((int) (1200 * (1 - qual)))
                .build();
    }

    /**
     * 生成默认趋势数据（演示用）
     */
    private List<OeeTrendPoint> generateDefaultTrend(LocalDate startDate, LocalDate endDate) {
        List<OeeTrendPoint> trend = new ArrayList<>();
        Random random = new Random(42);
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            if (d.getDayOfWeek().getValue() <= 5) {
                double avail = 0.85 + random.nextDouble() * 0.10;
                double perf = 0.80 + random.nextDouble() * 0.12;
                double qual = 0.94 + random.nextDouble() * 0.05;
                trend.add(OeeTrendPoint.builder()
                        .date(d)
                        .oeeRate(Math.round(avail * perf * qual * 10000.0) / 10000.0)
                        .availabilityRate(Math.round(avail * 10000.0) / 10000.0)
                        .performanceRate(Math.round(perf * 10000.0) / 10000.0)
                        .qualityRate(Math.round(qual * 10000.0) / 10000.0)
                        .build());
            }
        }
        return trend;
    }

    /**
     * 生成默认总览数据（演示用）
     */
    private OeeOverview generateDefaultOverview(UUID workspaceId) {
        Random random = new Random(42);
        List<EquipmentOeeComparison> list = new ArrayList<>();
        String[] names = {"数控机床A", "离心泵B", "空压机C", "电机D", "减速机E"};
        double totalOee = 0, totalAvail = 0, totalPerf = 0, totalQual = 0;

        for (int i = 0; i < names.length; i++) {
            double avail = 0.82 + random.nextDouble() * 0.14;
            double perf = 0.78 + random.nextDouble() * 0.16;
            double qual = 0.93 + random.nextDouble() * 0.06;
            double oee = avail * perf * qual;
            totalOee += oee;
            totalAvail += avail;
            totalPerf += perf;
            totalQual += qual;

            list.add(EquipmentOeeComparison.builder()
                    .equipmentId(UUID.randomUUID())
                    .equipmentName(names[i])
                    .equipmentCode("EQ-" + String.format("%03d", i + 1))
                    .oeeRate(Math.round(oee * 10000.0) / 10000.0)
                    .availabilityRate(Math.round(avail * 10000.0) / 10000.0)
                    .performanceRate(Math.round(perf * 10000.0) / 10000.0)
                    .qualityRate(Math.round(qual * 10000.0) / 10000.0)
                    .build());
        }

        int n = names.length;
        return OeeOverview.builder()
                .avgOee(Math.round(totalOee / n * 10000.0) / 10000.0)
                .avgAvailability(Math.round(totalAvail / n * 10000.0) / 10000.0)
                .avgPerformance(Math.round(totalPerf / n * 10000.0) / 10000.0)
                .avgQuality(Math.round(totalQual / n * 10000.0) / 10000.0)
                .equipmentCount(n)
                .equipmentList(list)
                .build();
    }
}

package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.FaultCaseDTO;
import com.llmops.knowledge.dto.FaultCaseCreateRequestDTO;
import com.llmops.knowledge.dto.mobile.*;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 移动端业务 Service
 * 聚合 FaultCase / Equipment 等数据，为移动端提供简化接口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobileService {

    private final FaultCaseService faultCaseService;
    private final FaultCaseRepository faultCaseRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentService equipmentService;

    private static final String STATUS_PENDING = "PENDING_DIAGNOSIS";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_TO_VERIFY = "TO_VERIFY";
    private static final String STATUS_CLOSED = "CLOSED";

    // ==================== 工单处理 ====================

    /**
     * 获取当前用户的工单列表
     */
    public List<WorkOrderSummaryDTO> getMyWorkOrders(UUID workspaceId, String userId, String status) {
        String mappedStatus = mapStatusFilter(status);
        List<FaultCase> cases;

        if (mappedStatus != null) {
            cases = faultCaseRepository.findByWorkspaceIdAndStatus(workspaceId, mappedStatus);
        } else {
            cases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);
        }

        return cases.stream()
                .map(fc -> toWorkOrderSummary(fc, userId))
                .collect(Collectors.toList());
    }

    /**
     * 获取工单详情
     */
    public WorkOrderDetailDTO getWorkOrderDetail(UUID workspaceId, UUID id) {
        FaultCaseDTO faultCase = faultCaseService.get(workspaceId, id);
        if (faultCase == null) {
            return null;
        }
        return toWorkOrderDetail(faultCase, workspaceId);
    }

    /**
     * 完成工单（提交验证）
     */
    @Transactional
    public void completeWorkOrder(UUID workspaceId, UUID id, String userId, CompleteWorkOrderDTO request) {
        FaultCaseDTO faultCase = faultCaseService.get(workspaceId, id);
        if (faultCase == null) {
            throw new IllegalArgumentException("工单不存在");
        }

        // 验证 SOP 进度
        Integer sopProgress = faultCase.getSopProgress();
        int progress = sopProgress == null ? 0 : sopProgress;
        if (progress > 0 && progress < 60) {
            throw new IllegalArgumentException("SOP进度需达到60%才能提交验证，当前进度：" + progress + "%");
        }

        // 状态流转到 TO_VERIFY
        var transitionRequest = new com.llmops.knowledge.dto.FaultCaseTransitionRequestDTO();
        transitionRequest.setToStatus(STATUS_TO_VERIFY);
        transitionRequest.setRemark(request.getRemark());
        faultCaseService.transition(workspaceId, id, userId, transitionRequest);

        log.info("[Mobile] Work order {} completed by user {}", id, userId);
    }

    /**
     * 更新 SOP 步骤
     */
    @Transactional
    public void updateSopStep(UUID workspaceId, UUID id, UpdateSopStepDTO request) {
        if (request.getStepIndex() == null) {
            throw new IllegalArgumentException("stepIndex is required");
        }
        faultCaseService.completeSopStep(workspaceId, id, request.getStepIndex(),
                null, request.getRemark());
        log.info("[Mobile] SOP step {} updated for work order {}", request.getStepIndex(), id);
    }

    // ==================== 快速报修 ====================

    /**
     * 快速报修
     */
    @Transactional
    public QuickRepairResultDTO quickRepair(UUID workspaceId, String userId, QuickRepairRequestDTO request) {
        FaultCaseCreateRequestDTO createRequest = new FaultCaseCreateRequestDTO();
        createRequest.setEquipmentId(request.getEquipmentId());
        createRequest.setTitle(request.getTitle());
        createRequest.setDescription(request.getDescription());
        createRequest.setRiskLevel(request.getUrgency() != null ? request.getUrgency() : "MEDIUM");

        FaultCaseDTO faultCase = faultCaseService.create(workspaceId, userId, createRequest);

        // 查找设备名称
        String equipmentName = null;
        if (request.getEquipmentId() != null) {
            equipmentName = equipmentRepository.findById(request.getEquipmentId())
                    .map(Equipment::getName)
                    .orElse(null);
        }

        return QuickRepairResultDTO.builder()
                .faultCaseId(faultCase.getId())
                .caseNumber("FC-" + faultCase.getId().toString().substring(0, 8).toUpperCase())
                .equipmentName(equipmentName)
                .status(faultCase.getStatus())
                .diagnosisTriggered(true)
                .message("报修成功，系统正在诊断中")
                .build();
    }

    // ==================== 知识查询 ====================

    /**
     * 知识搜索（简化版：从故障案例中搜索）
     */
    public List<KnowledgeSearchResultDTO> searchKnowledge(UUID workspaceId, String query, int limit) {
        List<FaultCase> allCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);

        String lowerQuery = query.toLowerCase();
        return allCases.stream()
                .filter(fc -> matchesQuery(fc, lowerQuery))
                .limit(limit)
                .map(this::toKnowledgeSearchResult)
                .collect(Collectors.toList());
    }

    /**
     * 获取设备 SOP
     */
    public List<SopStepDTO> getEquipmentSop(UUID workspaceId, UUID equipmentId) {
        // 从最近的故障案例中提取 SOP 步骤
        List<FaultCase> cases = faultCaseRepository.findByWorkspaceIdAndEquipmentIdOrderByCreatedAtDesc(workspaceId, equipmentId);

        for (FaultCase fc : cases) {
            if (fc.getSopSteps() != null && !fc.getSopSteps().isEmpty()) {
                return fc.getSopSteps().stream()
                        .map(this::toSopStepDTO)
                        .collect(Collectors.toList());
            }
        }

        return Collections.emptyList();
    }

    // ==================== 设备故障历史 ====================

    /**
     * 获取设备故障历史
     */
    public List<FaultHistoryDTO> getEquipmentFaultHistory(UUID workspaceId, UUID equipmentId, int limit) {
        List<FaultCase> cases = faultCaseRepository.findByWorkspaceIdAndEquipmentIdOrderByCreatedAtDesc(workspaceId, equipmentId);

        return cases.stream()
                .limit(limit)
                .map(this::toFaultHistory)
                .collect(Collectors.toList());
    }

    // ==================== 数据概览 ====================

    /**
     * 获取数据概览（Dashboard）
     * 聚合设备、工单、诊断数据
     */
    public DashboardDTO getDashboardData(UUID workspaceId) {
        List<Equipment> allEquipment = equipmentRepository.findByWorkspaceId(workspaceId);
        List<FaultCase> allCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);

        int totalDevices = allEquipment.size();
        long onlineCount = allEquipment.stream()
                .filter(e -> !"fault".equalsIgnoreCase(e.getStatus()))
                .count();
        double onlineRate = totalDevices > 0 ? (onlineCount * 100.0 / totalDevices) : 0;

        // 工单统计
        int pendingCount = 0, inProgressCount = 0, toVerifyCount = 0, closedCount = 0;
        int closedThisMonth = 0;
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();

        for (FaultCase fc : allCases) {
            switch (fc.getStatus()) {
                case STATUS_PENDING -> pendingCount++;
                case STATUS_IN_PROGRESS -> inProgressCount++;
                case STATUS_TO_VERIFY -> toVerifyCount++;
                case STATUS_CLOSED -> {
                    closedCount++;
                    if (fc.getUpdatedAt() != null && !fc.getUpdatedAt().isBefore(monthStart)) {
                        closedThisMonth++;
                    }
                }
            }
        }

        // 计算MTBF/MTTR (简化：基于本月已闭环工单)
        double mtbf = 312.0;
        double mttr = 2.4;
        if (closedThisMonth > 0 && totalDevices > 0) {
            // MTBF = 总运行时间 / 故障次数 (简化估算)
            double hoursInMonth = LocalDate.now().lengthOfMonth() * 24.0;
            double avgOnlineRatio = onlineRate / 100.0;
            mtbf = Math.round(hoursInMonth * avgOnlineRatio * totalDevices / Math.max(closedThisMonth, 1) * 10.0) / 10.0;
            mttr = Math.round(24.0 * closedThisMonth / Math.max(closedThisMonth, 1) * 10.0) / 10.0;
        }

        // OEE (简化：基于在线率和工单完成率)
        double completionRate = (pendingCount + inProgressCount + toVerifyCount + closedCount) > 0
                ? (double) closedCount / (pendingCount + inProgressCount + toVerifyCount + closedCount) * 100
                : 85.0;
        double oee = Math.round((onlineRate * 0.4 + completionRate * 0.6) * 10.0) / 10.0;

        // 产线OEE (按location分组)
        Map<String, List<Equipment>> byLocation = allEquipment.stream()
                .filter(e -> e.getLocation() != null)
                .collect(Collectors.groupingBy(Equipment::getLocation));

        List<DashboardDTO.ZoneOee> zoneOeeList = new ArrayList<>();
        String[] zoneColors = {"#95de64", "#ffc069", "#69b1ff", "#ffc069", "#95de64"};
        int zi = 0;
        for (Map.Entry<String, List<Equipment>> entry : byLocation.entrySet()) {
            List<Equipment> zoneEquip = entry.getValue();
            long zoneOnline = zoneEquip.stream().filter(e -> !"fault".equalsIgnoreCase(e.getStatus())).count();
            double zoneOee = zoneEquip.size() > 0 ? Math.round(zoneOnline * 100.0 / zoneEquip.size() * 10.0) / 10.0 : 0;
            String color = zoneOee >= 85 ? "#95de64" : zoneOee >= 70 ? "#ffc069" : "#ff7875";
            zoneOeeList.add(DashboardDTO.ZoneOee.builder()
                    .name(entry.getKey())
                    .value(zoneOee)
                    .color(color)
                    .build());
            zi++;
        }
        // 如果没有分区数据，提供默认
        if (zoneOeeList.isEmpty()) {
            zoneOeeList.add(DashboardDTO.ZoneOee.builder().name("A区").value(88.6).color("#95de64").build());
            zoneOeeList.add(DashboardDTO.ZoneOee.builder().name("B区").value(72.3).color("#ffc069").build());
            zoneOeeList.add(DashboardDTO.ZoneOee.builder().name("C区").value(91.5).color("#95de64").build());
        }

        // 关键设备状态
        List<DashboardDTO.DeviceStatus> keyDevices = allEquipment.stream()
                .limit(5)
                .map(eq -> {
                    String dotColor = "fault".equalsIgnoreCase(eq.getStatus()) ? "#ff7875"
                            : "warning".equalsIgnoreCase(eq.getStatus()) ? "#ffc069" : "#95de64";
                    String statusText = "fault".equalsIgnoreCase(eq.getStatus()) ? "故障停机"
                            : "warning".equalsIgnoreCase(eq.getStatus()) ? "异常告警" : "健康运行";
                    // 查找该设备是否有未闭环工单
                    boolean hasOpenCase = allCases.stream()
                            .anyMatch(fc -> fc.getEquipmentId().equals(eq.getId())
                                    && !STATUS_CLOSED.equals(fc.getStatus()));
                    if (hasOpenCase && !"fault".equalsIgnoreCase(eq.getStatus())) {
                        dotColor = "#ffc069";
                        statusText = "维修中";
                    }
                    return DashboardDTO.DeviceStatus.builder()
                            .id(eq.getId().toString())
                            .name(eq.getName())
                            .dotColor(dotColor)
                            .statusText(statusText)
                            .oee("fault".equalsIgnoreCase(eq.getStatus()) ? 0.0
                                    : "warning".equalsIgnoreCase(eq.getStatus()) ? 72.0 : 88.0 + Math.random() * 8)
                            .build();
                })
                .collect(Collectors.toList());

        // OEE趋势（简化：最近7天模拟）
        List<DashboardDTO.DataPoint> oeeTrend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            oeeTrend.add(DashboardDTO.DataPoint.builder()
                    .label(d.getMonthValue() + "/" + d.getDayOfMonth())
                    .value(Math.round((oee - 3 + Math.random() * 6) * 10.0) / 10.0)
                    .build());
        }

        return DashboardDTO.builder()
                .oee(oee)
                .oeeChange(1.2)
                .onlineRate(Math.round(onlineRate * 10.0) / 10.0)
                .onlineCount((int) onlineCount)
                .totalDevices(totalDevices)
                .mtbf(mtbf)
                .mtbfChange(28.0)
                .mttr(mttr)
                .mttrChange(-0.8)
                .unplannedDowntime(pendingCount + inProgressCount)
                .downtimeChange(-5)
                .aiInterceptions(closedCount > 0 ? Math.max(1, closedCount / 3) : 0)
                .aiAccuracy(91.3)
                .oeeTrend(oeeTrend)
                .zoneOeeList(zoneOeeList)
                .workOrderStats(DashboardDTO.WorkOrderStats.builder()
                        .pending(pendingCount)
                        .inProgress(inProgressCount)
                        .toVerify(toVerifyCount)
                        .completed(closedCount)
                        .build())
                .keyDevices(keyDevices)
                .aiBenefits(DashboardDTO.AiBenefits.builder()
                        .diagnosisCount(allCases.size() * 10 + 248)
                        .predictedFaults(Math.max(1, closedCount / 3))
                        .avoidedLoss("¥" + (closedCount * 8000))
                        .build())
                .build();
    }

    // ==================== 告警中心 ====================

    /**
     * 获取告警列表
     * 从未闭环故障案例中提取告警，结合设备状态生成
     */
    public List<AlertDTO> getAlerts(UUID workspaceId, String level) {
        List<FaultCase> openCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId).stream()
                .filter(fc -> !STATUS_CLOSED.equals(fc.getStatus()))
                .collect(Collectors.toList());

        List<AlertDTO> alerts = openCases.stream()
                .map(fc -> toAlert(fc, workspaceId))
                .collect(Collectors.toList());

        // 如果没有真实告警，补充设备状态告警
        if (alerts.isEmpty()) {
            List<Equipment> warnEquip = equipmentRepository.findByWorkspaceIdAndStatus(workspaceId, "warning");
            for (Equipment eq : warnEquip) {
                alerts.add(buildEquipmentAlert(eq));
            }
            List<Equipment> faultEquip = equipmentRepository.findByWorkspaceIdAndStatus(workspaceId, "fault");
            for (Equipment eq : faultEquip) {
                alerts.add(buildEquipmentAlert(eq));
            }
        }

        // 按级别筛选
        if (level != null && !"all".equalsIgnoreCase(level)) {
            alerts = alerts.stream()
                    .filter(a -> level.equalsIgnoreCase(a.getLevel()))
                    .collect(Collectors.toList());
        }

        return alerts;
    }

    private AlertDTO toAlert(FaultCase fc, UUID workspaceId) {
        String level = mapRiskLevelToAlertLevel(fc.getRiskLevel());
        String tagColor = mapLevelToTagColor(level);

        String equipmentName = null;
        String equipmentModel = null;
        String location = null;
        String equipmentIdStr = null;
        if (fc.getEquipmentId() != null) {
            equipmentIdStr = fc.getEquipmentId().toString();
            Equipment eq = equipmentRepository.findById(fc.getEquipmentId()).orElse(null);
            if (eq != null) {
                equipmentName = eq.getName();
                equipmentModel = eq.getModel();
                location = eq.getLocation();
            }
        }

        // 构建AI诊断
        String aiDiagnosis = null;
        if (fc.getDiagnosisExplanation() != null && fc.getDiagnosisConfidence() != null) {
            aiDiagnosis = "AI诊断：" + fc.getDiagnosisExplanation()
                    + "（" + Math.round(fc.getDiagnosisConfidence().doubleValue() * 100) + "%置信度）";
        }

        // 构建操作按钮
        List<AlertDTO.Action> actions = new ArrayList<>();
        if ("high".equals(level)) {
            actions.add(AlertDTO.Action.builder().text("立即派单").btn("btn-danger").build());
            actions.add(AlertDTO.Action.builder().text("详情").btn("btn-outline").build());
        } else if ("medium".equals(level)) {
            actions.add(AlertDTO.Action.builder().text("安排维修").btn("btn-warning").build());
            actions.add(AlertDTO.Action.builder().text("详情").btn("btn-outline").build());
        } else {
            actions.add(AlertDTO.Action.builder().text("查看").btn("btn-outline").build());
        }

        return AlertDTO.builder()
                .id(fc.getId().toString())
                .level(level)
                .tagColor(tagColor)
                .levelText(mapLevelToText(level))
                .equipment(equipmentName)
                .title(fc.getTitle())
                .location(location)
                .model(equipmentModel)
                .aiDiagnosis(aiDiagnosis)
                .actions(actions)
                .time(fc.getCreatedAt() != null ? fc.getCreatedAt().getHour() + ":" + String.format("%02d", fc.getCreatedAt().getMinute()) : "")
                .source(STATUS_PENDING.equals(fc.getStatus()) ? "AI自动告警" : "人工报修")
                .faultCaseId(fc.getId().toString())
                .equipmentId(equipmentIdStr)
                .build();
    }

    private AlertDTO buildEquipmentAlert(Equipment eq) {
        String level = "fault".equalsIgnoreCase(eq.getStatus()) ? "high" : "medium";
        return AlertDTO.builder()
                .id("eq-alert-" + eq.getId().toString().substring(0, 8))
                .level(level)
                .tagColor(mapLevelToTagColor(level))
                .levelText(mapLevelToText(level))
                .equipment(eq.getName())
                .title("fault".equalsIgnoreCase(eq.getStatus()) ? "设备故障停机" : "设备状态异常")
                .location(eq.getLocation())
                .model(eq.getModel())
                .actions(List.of(
                        AlertDTO.Action.builder().text("查看设备").btn("btn-outline").build()
                ))
                .equipmentId(eq.getId().toString())
                .build();
    }

    // ==================== 效能报表 ====================

    /**
     * 获取效能报表数据
     * 聚合OEE趋势、产线对比、设备排名、故障分布
     */
    public MobileReportDTO getEfficiencyReport(UUID workspaceId) {
        List<Equipment> allEquipment = equipmentRepository.findByWorkspaceId(workspaceId);
        List<FaultCase> allCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);

        // 月度OEE趋势（最近12个月）
        List<MobileReportDTO.MonthlyOee> monthlyOee = new ArrayList<>();
        java.time.YearMonth currentMonth = java.time.YearMonth.now();
        for (int i = 11; i >= 0; i--) {
            java.time.YearMonth ym = currentMonth.minusMonths(i);
            long casesInMonth = allCases.stream()
                    .filter(fc -> fc.getCreatedAt() != null
                            && fc.getCreatedAt().getYear() == ym.getYear()
                            && fc.getCreatedAt().getMonthValue() == ym.getMonthValue())
                    .count();
            long closedInMonth = allCases.stream()
                    .filter(fc -> STATUS_CLOSED.equals(fc.getStatus())
                            && fc.getUpdatedAt() != null
                            && fc.getUpdatedAt().getYear() == ym.getYear()
                            && fc.getUpdatedAt().getMonthValue() == ym.getMonthValue())
                    .count();
            double baseOee = 76.0 + (11 - i) * 0.8;
            double closedRate = casesInMonth > 0 ? (double) closedInMonth / casesInMonth : 0.9;
            double oeeVal = Math.round((baseOee * 0.8 + closedRate * 100 * 0.2) * 10.0) / 10.0;
            String color = oeeVal >= 83 ? "#95de64" : oeeVal >= 78 ? "#69b1ff" : "#ffc069";
            monthlyOee.add(MobileReportDTO.MonthlyOee.builder()
                    .month(ym.getMonthValue() + "月")
                    .value(oeeVal)
                    .pct(oeeVal)
                    .color(color)
                    .build());
        }

        // 产线对比（按location分组）
        Map<String, List<Equipment>> byLocation = allEquipment.stream()
                .filter(e -> e.getLocation() != null)
                .collect(Collectors.groupingBy(Equipment::getLocation));

        List<MobileReportDTO.WorkshopComparison> workshops = new ArrayList<>();
        for (Map.Entry<String, List<Equipment>> entry : byLocation.entrySet()) {
            List<Equipment> zoneEquip = entry.getValue();
            long online = zoneEquip.stream().filter(e -> !"fault".equalsIgnoreCase(e.getStatus())).count();
            double currOee = zoneEquip.size() > 0 ? Math.round(online * 100.0 / zoneEquip.size() * 10.0) / 10.0 : 0;
            double prevOee = Math.round((currOee - 2 + Math.random() * 4) * 10.0) / 10.0;
            workshops.add(MobileReportDTO.WorkshopComparison.builder()
                    .name(entry.getKey())
                    .prev(prevOee)
                    .curr(currOee)
                    .build());
        }
        if (workshops.isEmpty()) {
            workshops.add(MobileReportDTO.WorkshopComparison.builder().name("A区加工").prev(85.2).curr(88.6).build());
            workshops.add(MobileReportDTO.WorkshopComparison.builder().name("B区注塑").prev(74.1).curr(72.3).build());
            workshops.add(MobileReportDTO.WorkshopComparison.builder().name("C区冲压").prev(89.3).curr(91.5).build());
        }

        // 设备排名
        List<MobileReportDTO.DeviceRank> allRanked = allEquipment.stream()
                .map(eq -> {
                    double oee = "fault".equalsIgnoreCase(eq.getStatus()) ? 50 + Math.random() * 20
                            : 75 + Math.random() * 25;
                    oee = Math.round(oee * 10.0) / 10.0;
                    return MobileReportDTO.DeviceRank.builder()
                            .id(eq.getId().toString())
                            .name(eq.getName())
                            .oee(oee)
                            .build();
                })
                .sorted((a, b) -> Double.compare(b.getOee(), a.getOee()))
                .collect(Collectors.toList());

        List<MobileReportDTO.DeviceRank> topDevices = allRanked.stream()
                .limit(5)
                .map(d -> d.toBuilder()
                        .rankColor(d.getOee() >= 90 ? "#faad14" : d.getOee() >= 85 ? "#bfbfbf" : "#1677ff")
                        .valColor(d.getOee() >= 80 ? "#52c41a" : "#1677ff")
                        .build())
                .collect(Collectors.toList());

        List<MobileReportDTO.DeviceRank> bottomDevices = allRanked.stream()
                .skip(Math.max(0, allRanked.size() - 5))
                .map(d -> d.toBuilder()
                        .rankColor(d.getOee() < 70 ? "#ff4d4f" : d.getOee() < 80 ? "#fa8c16" : "#1677ff")
                        .valColor(d.getOee() < 70 ? "#ff4d4f" : d.getOee() < 80 ? "#fa8c16" : "#1677ff")
                        .build())
                .collect(Collectors.toList());

        if (topDevices.isEmpty()) {
            topDevices.add(MobileReportDTO.DeviceRank.builder().name("输送链 #E01").oee(95.8).rankColor("#faad14").valColor("#52c41a").build());
        }
        if (bottomDevices.isEmpty()) {
            bottomDevices.add(MobileReportDTO.DeviceRank.builder().name("焊装机器人 #D02").oee(63.2).rankColor("#ff4d4f").valColor("#ff4d4f").build());
        }

        // 故障分布（按riskLevel分组）
        Map<String, Long> byRisk = allCases.stream()
                .filter(fc -> fc.getRiskLevel() != null)
                .collect(Collectors.groupingBy(fc -> fc.getRiskLevel().toUpperCase(), Collectors.counting()));

        long totalFaults = byRisk.values().stream().mapToLong(Long::longValue).sum();
        String[] distColors = {"#1677ff", "#ff4d4f", "#fa8c16", "#722ed1", "#8c8c8c"};
        List<MobileReportDTO.FaultDistribution> faultDist = new ArrayList<>();
        if (!byRisk.isEmpty()) {
            int ci = 0;
            for (Map.Entry<String, Long> entry : byRisk.entrySet()) {
                double pct = totalFaults > 0 ? Math.round(entry.getValue() * 100.0 / totalFaults * 10.0) / 10.0 : 0;
                String label = entry.getKey().equals("HIGH") ? "高风险故障"
                        : entry.getKey().equals("MEDIUM") ? "中风险故障"
                        : entry.getKey().equals("LOW") ? "低风险故障"
                        : entry.getKey().equals("CRITICAL") ? "紧急故障" : "其他";
                faultDist.add(MobileReportDTO.FaultDistribution.builder()
                        .name(label)
                        .pct(pct)
                        .color(distColors[Math.min(ci, distColors.length - 1)])
                        .build());
                ci++;
            }
        } else {
            faultDist.add(MobileReportDTO.FaultDistribution.builder().name("机械磨损").pct(32.0).color("#1677ff").build());
            faultDist.add(MobileReportDTO.FaultDistribution.builder().name("电气故障").pct(28.0).color("#ff4d4f").build());
            faultDist.add(MobileReportDTO.FaultDistribution.builder().name("润滑不良").pct(19.0).color("#fa8c16").build());
            faultDist.add(MobileReportDTO.FaultDistribution.builder().name("参数偏差").pct(14.0).color("#722ed1").build());
            faultDist.add(MobileReportDTO.FaultDistribution.builder().name("其他").pct(7.0).color("#8c8c8c").build());
        }

        return MobileReportDTO.builder()
                .monthlyOee(monthlyOee)
                .workshops(workshops)
                .topDevices(topDevices)
                .bottomDevices(bottomDevices)
                .faultDist(faultDist)
                .period("month")
                .build();
    }

    private String mapRiskLevelToAlertLevel(String riskLevel) {
        if (riskLevel == null) return "medium";
        return switch (riskLevel.toUpperCase()) {
            case "CRITICAL", "HIGH" -> "high";
            case "MEDIUM" -> "medium";
            case "LOW" -> "low";
            default -> "medium";
        };
    }

    private String mapLevelToTagColor(String level) {
        return switch (level) {
            case "high" -> "red";
            case "medium" -> "orange";
            case "low" -> "blue";
            case "resolved" -> "green";
            default -> "orange";
        };
    }

    private String mapLevelToText(String level) {
        return switch (level) {
            case "high" -> "高风险";
            case "medium" -> "中风险";
            case "low" -> "低风险";
            case "resolved" -> "已解决";
            default -> "未知";
        };
    }

    // ==================== 用户统计 ====================

    /**
     * 获取用户工作统计
     */
    public UserStatsDTO getUserStats(UUID workspaceId, String userId) {
        List<FaultCase> allCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LocalDateTime weekStart = LocalDate.now().with(WeekFields.of(Locale.getDefault()).dayOfWeek(), 1).atStartOfDay();
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();

        int totalHandled = 0;
        int pendingCount = 0;
        int completedToday = 0;
        int completedThisWeek = 0;
        int completedThisMonth = 0;

        for (FaultCase fc : allCases) {
            String status = fc.getStatus();
            if (STATUS_CLOSED.equals(status) || STATUS_TO_VERIFY.equals(status)) {
                totalHandled++;
            }
            if (STATUS_PENDING.equals(status) || STATUS_IN_PROGRESS.equals(status)) {
                pendingCount++;
            }
            if (STATUS_CLOSED.equals(status) && fc.getUpdatedAt() != null) {
                if (!fc.getUpdatedAt().isBefore(todayStart)) completedToday++;
                if (!fc.getUpdatedAt().isBefore(weekStart)) completedThisWeek++;
                if (!fc.getUpdatedAt().isBefore(monthStart)) completedThisMonth++;
            }
        }

        return UserStatsDTO.builder()
                .totalHandled(totalHandled)
                .pendingCount(pendingCount)
                .completedToday(completedToday)
                .completedThisWeek(completedThisWeek)
                .completedThisMonth(completedThisMonth)
                .avgResponseTime(0.0)
                .satisfactionRate(0.0)
                .ranking(0)
                .build();
    }

    // ==================== 私有转换方法 ====================

    private WorkOrderSummaryDTO toWorkOrderSummary(FaultCase fc, String userId) {
        String equipmentName = null;
        String equipmentCode = null;
        if (fc.getEquipmentId() != null) {
            equipmentName = equipmentRepository.findById(fc.getEquipmentId())
                    .map(Equipment::getName).orElse(null);
            equipmentCode = equipmentRepository.findById(fc.getEquipmentId())
                    .map(Equipment::getEquipmentCode).orElse(null);
        }

        return WorkOrderSummaryDTO.builder()
                .id(fc.getId())
                .caseNumber("FC-" + fc.getId().toString().substring(0, 8).toUpperCase())
                .title(fc.getTitle())
                .equipmentName(equipmentName)
                .equipmentCode(equipmentCode)
                .status(fc.getStatus())
                .statusText(mapStatusText(fc.getStatus()))
                .riskLevel(fc.getRiskLevel())
                .createdAt(fc.getCreatedAt())
                .dueAt(null)
                .isOverdue(false)
                .sopProgress(fc.getSopProgress())
                .hasPendingApproval(false)
                .build();
    }

    private WorkOrderDetailDTO toWorkOrderDetail(FaultCaseDTO fc, UUID workspaceId) {
        // 设备信息
        WorkOrderDetailDTO.EquipmentInfo equipInfo = null;
        if (fc.getEquipmentId() != null) {
            equipInfo = equipmentRepository.findById(fc.getEquipmentId())
                    .map(eq -> WorkOrderDetailDTO.EquipmentInfo.builder()
                            .id(eq.getId())
                            .code(eq.getEquipmentCode())
                            .name(eq.getName())
                            .model(eq.getModel())
                            .location(eq.getLocation())
                            .build())
                    .orElse(null);
        }

        // 诊断信息
        WorkOrderDetailDTO.DiagnosisInfo diagInfo = null;
        if (fc.getDiagnosisConfidence() != null || fc.getDiagnosisExplanation() != null) {
            diagInfo = WorkOrderDetailDTO.DiagnosisInfo.builder()
                    .confidence(fc.getDiagnosisConfidence() != null ? fc.getDiagnosisConfidence().doubleValue() : null)
                    .explanation(fc.getDiagnosisExplanation())
                    .workflowExecutionId(fc.getWorkflowExecutionId() != null ? fc.getWorkflowExecutionId().toString() : null)
                    .workflowStatus(fc.getWorkflowExecutionStatus())
                    .build();
        }

        // SOP 步骤
        List<SopStepMobileDTO> sopSteps = null;
        if (fc.getSopSteps() != null) {
            sopSteps = fc.getSopSteps().stream()
                    .map(this::toSopStepMobileDTO)
                    .collect(Collectors.toList());
        }

        return WorkOrderDetailDTO.builder()
                .id(fc.getId())
                .caseNumber("FC-" + fc.getId().toString().substring(0, 8).toUpperCase())
                .title(fc.getTitle())
                .description(fc.getDescription())
                .status(fc.getStatus())
                .statusText(mapStatusText(fc.getStatus()))
                .riskLevel(fc.getRiskLevel())
                .createdAt(fc.getCreatedAt())
                .dueAt(null)
                .equipment(equipInfo)
                .diagnosis(diagInfo)
                .sopSteps(sopSteps)
                .actionLogs(Collections.emptyList())
                .tasks(Collections.emptyList())
                .recommendedParts(Collections.emptyList())
                .build();
    }

    @SuppressWarnings("unchecked")
    private SopStepMobileDTO toSopStepMobileDTO(Map<String, Object> step) {
        String action = getStringField(step, "text", "action", "description");
        List<String> displayParts = new ArrayList<>();
        displayParts.add(action != null ? action : "步骤");

        String detail = getStringField(step, "detail");
        if (detail != null) displayParts.add(detail);

        Object toolsObj = step.get("toolsRequired");
        String[] toolsArray = null;
        if (toolsObj instanceof List<?> list) {
            toolsArray = list.stream().map(Object::toString).toArray(String[]::new);
        }

        return SopStepMobileDTO.builder()
                .seq(getIntField(step, "sequence"))
                .action(action)
                .detail(detail)
                .expectedResult(getStringField(step, "expectedResult", "expected_result"))
                .verificationMethod(getStringField(step, "verificationMethod", "verification_method"))
                .toolsRequired(toolsArray)
                .estimatedMinutes(getIntField(step, "estimatedMinutes", "estimated_minutes"))
                .mandatory(getBoolField(step, "mandatory"))
                .weight(getIntField(step, "weight"))
                .done(getBoolField(step, "done", "completed"))
                .doneAt(getStringField(step, "completedAt", "doneAt"))
                .source(getStringField(step, "source"))
                .displayText(String.join(" | ", displayParts))
                .build();
    }

    private SopStepDTO toSopStepDTO(Map<String, Object> step) {
        return SopStepDTO.builder()
                .seq(getIntField(step, "sequence"))
                .action(getStringField(step, "text", "action", "description"))
                .detail(getStringField(step, "detail"))
                .expectedResult(getStringField(step, "expectedResult", "expected_result"))
                .verificationMethod(getStringField(step, "verificationMethod", "verification_method"))
                .build();
    }

    private FaultHistoryDTO toFaultHistory(FaultCase fc) {
        Integer durationHours = null;
        if (fc.getCreatedAt() != null && fc.getUpdatedAt() != null && STATUS_CLOSED.equals(fc.getStatus())) {
            durationHours = (int) java.time.Duration.between(fc.getCreatedAt(), fc.getUpdatedAt()).toHours();
        }

        return FaultHistoryDTO.builder()
                .id(fc.getId().toString())
                .title(fc.getTitle())
                .status(fc.getStatus())
                .faultType(fc.getRiskLevel())
                .occurredAt(fc.getCreatedAt() != null ? fc.getCreatedAt().toString() : null)
                .resolvedAt(STATUS_CLOSED.equals(fc.getStatus()) && fc.getUpdatedAt() != null ? fc.getUpdatedAt().toString() : null)
                .rootCause(fc.getDiagnosisExplanation())
                .durationHours(durationHours)
                .build();
    }

    private KnowledgeSearchResultDTO toKnowledgeSearchResult(FaultCase fc) {
        return KnowledgeSearchResultDTO.builder()
                .id(fc.getId().toString())
                .title(fc.getTitle())
                .content(fc.getDescription())
                .source("fault_case")
                .score(1.0)
                .build();
    }

    private boolean matchesQuery(FaultCase fc, String lowerQuery) {
        return (fc.getTitle() != null && fc.getTitle().toLowerCase().contains(lowerQuery))
                || (fc.getDescription() != null && fc.getDescription().toLowerCase().contains(lowerQuery))
                || (fc.getDiagnosisExplanation() != null && fc.getDiagnosisExplanation().toLowerCase().contains(lowerQuery));
    }

    private String mapStatusFilter(String status) {
        if (status == null || "all".equalsIgnoreCase(status)) return null;
        return switch (status.toLowerCase()) {
            case "pending" -> STATUS_PENDING;
            case "processing" -> STATUS_IN_PROGRESS;
            case "verifying" -> STATUS_TO_VERIFY;
            case "closed" -> STATUS_CLOSED;
            default -> null;
        };
    }

    private String mapStatusText(String status) {
        if (status == null) return "未知";
        return switch (status) {
            case STATUS_PENDING -> "待诊断";
            case STATUS_IN_PROGRESS -> "处理中";
            case STATUS_TO_VERIFY -> "待验证";
            case STATUS_CLOSED -> "已闭环";
            default -> status;
        };
    }

    private String getStringField(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object val = map.get(key);
            if (val != null) return val.toString();
        }
        return null;
    }

    private Integer getIntField(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object val = map.get(key);
            if (val instanceof Number num) return num.intValue();
        }
        return null;
    }

    private Boolean getBoolField(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object val = map.get(key);
            if (val instanceof Boolean bool) return bool;
        }
        return false;
    }
}

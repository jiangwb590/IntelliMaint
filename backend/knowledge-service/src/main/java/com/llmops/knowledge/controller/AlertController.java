package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.entity.AlertGroup;
import com.llmops.knowledge.entity.AlertRecord;
import com.llmops.knowledge.entity.AlertRule;
import com.llmops.knowledge.entity.AlertSuppressionConfig;
import com.llmops.knowledge.entity.PredictionResult;
import com.llmops.knowledge.repository.AlertGroupRepository;
import com.llmops.knowledge.repository.AlertRecordRepository;
import com.llmops.knowledge.repository.AlertRuleRepository;
import com.llmops.knowledge.repository.PredictionResultRepository;
import com.llmops.knowledge.service.AlertAggregationService;
import com.llmops.knowledge.service.AlertSuppressionService;
import com.llmops.knowledge.service.AlertTriggerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 预警管理接口
 */
@RestController
@RequestMapping("/alerts")
@RequiredArgsConstructor
@Tag(name = "预警管理", description = "预警规则配置与预警记录查询")
public class AlertController {

    private final AlertRecordRepository alertRecordRepository;
    private final AlertRuleRepository alertRuleRepository;
    private final AlertGroupRepository alertGroupRepository;
    private final PredictionResultRepository predictionResultRepository;
    private final AlertTriggerService alertTriggerService;
    private final AlertSuppressionService alertSuppressionService;
    private final AlertAggregationService alertAggregationService;

    // ================== 预警记录接口 ==================

    /**
     * 获取预警记录列表
     */
    @GetMapping
    @Operation(summary = "获取预警记录列表")
    public Result<List<Map<String, Object>>> listAlerts(
            @RequestParam(required = false) String level,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) Boolean suppressed
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        List<AlertRecord> records;
        if (start != null && end != null) {
            records = alertRecordRepository.findRecentAlerts(workspaceId, start);
        } else {
            records = alertRecordRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        }

        // 按级别过滤
        if (StringUtils.hasText(level)) {
            records = records.stream()
                    .filter(r -> level.equals(r.getAlertLevel()))
                    .toList();
        }

        // 按抑制状态过滤
        if (suppressed != null) {
            records = records.stream()
                    .filter(r -> suppressed.equals(r.getSuppressed()))
                    .toList();
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertRecord record : records) {
            result.add(toAlertMap(record));
        }

        return Result.success(result);
    }

    /**
     * 获取未确认的预警
     */
    @GetMapping("/unacknowledged")
    @Operation(summary = "获取未确认预警")
    public Result<List<Map<String, Object>>> getUnacknowledgedAlerts() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        List<AlertRecord> records = alertRecordRepository.findUnacknowledged(workspaceId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertRecord record : records) {
            result.add(toAlertMap(record));
        }

        return Result.success(result);
    }

    /**
     * 获取预警详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取预警详情")
    public Result<Map<String, Object>> getAlert(@PathVariable UUID id) {
        AlertRecord record = alertRecordRepository.findById(id).orElse(null);
        if (record == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "预警记录不存在");
        }
        return Result.success(toAlertMap(record));
    }

    /**
     * 确认预警
     */
    @PostMapping("/{id}/acknowledge")
    @Operation(summary = "确认预警")
    public Result<Void> acknowledgeAlert(
            @PathVariable UUID id,
            @RequestBody(required = false) Map<String, String> body
    ) {
        AlertRecord record = alertRecordRepository.findById(id).orElse(null);
        if (record == null) {
            return Result.error("预警记录不存在");
        }

        record.setAcknowledged(true);
        record.setAcknowledgedAt(LocalDateTime.now());
        if (body != null && body.containsKey("acknowledgedBy")) {
            record.setAcknowledgedBy(body.get("acknowledgedBy"));
        } else if (StringUtils.hasText(AppRequestContextHolder.getUsername())) {
            record.setAcknowledgedBy(AppRequestContextHolder.getUsername());
        } else {
            record.setAcknowledgedBy(AppRequestContextHolder.getUserId());
        }

        alertRecordRepository.save(record);
        return Result.success();
    }

    /**
     * 批量确认预警
     */
    @PostMapping("/batch-acknowledge")
    @Operation(summary = "批量确认预警")
    public Result<Void> batchAcknowledge(@RequestBody List<UUID> ids) {
        for (UUID id : ids) {
            AlertRecord record = alertRecordRepository.findById(id).orElse(null);
            if (record != null && !Boolean.TRUE.equals(record.getAcknowledged())) {
                record.setAcknowledged(true);
                record.setAcknowledgedAt(LocalDateTime.now());
                alertRecordRepository.save(record);
            }
        }
        return Result.success();
    }

    /**
     * 预警统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "预警统计")
    public Result<Map<String, Object>> getStatistics(
            @RequestParam(required = false, defaultValue = "7") Integer days
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<Object[]> counts = alertRecordRepository.countByAlertLevel(workspaceId, since);

        Map<String, Long> levelCounts = new LinkedHashMap<>();
        levelCounts.put("info", 0L);
        levelCounts.put("warning", 0L);
        levelCounts.put("critical", 0L);
        levelCounts.put("emergency", 0L);

        for (Object[] row : counts) {
            String level = (String) row[0];
            Long count = (Long) row[1];
            levelCounts.put(level, count);
        }

        // 统计未确认数量
        List<AlertRecord> unacknowledged = alertRecordRepository.findUnacknowledged(workspaceId);

        return Result.success(Map.of(
                "levelDistribution", levelCounts,
                "total", levelCounts.values().stream().mapToLong(Long::longValue).sum(),
                "unacknowledgedCount", unacknowledged.size()
        ));
    }

    // ================== 告警抑制策略接口 ==================

    /**
     * 获取抑制策略列表
     */
    @GetMapping("/suppression-configs")
    @Operation(summary = "获取抑制策略列表")
    public Result<List<Map<String, Object>>> listSuppressionConfigs() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        List<AlertSuppressionConfig> configs = alertSuppressionService.getSuppressionConfigs(workspaceId);

        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertSuppressionConfig config : configs) {
            result.add(toSuppressionConfigMap(config));
        }

        return Result.success(result);
    }

    /**
     * 创建抑制策略
     */
    @PostMapping("/suppression-configs")
    @Operation(summary = "创建抑制策略")
    public Result<Map<String, Object>> createSuppressionConfig(@RequestBody Map<String, Object> body) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        AlertSuppressionConfig.SuppressionType type = AlertSuppressionConfig.SuppressionType
                .valueOf((String) body.get("suppressionType"));

        AlertSuppressionConfig config = alertSuppressionService.createSuppressionConfig(
                workspaceId,
                (String) body.get("name"),
                type,
                toJson(body.get("configJson") instanceof String ? body.get("configJson") : body.get("configJson")),
                body.containsKey("enabled") ? (Boolean) body.get("enabled") : true,
                body.containsKey("priority") ? ((Number) body.get("priority")).intValue() : 100
        );

        return Result.success(toSuppressionConfigMap(config));
    }

    /**
     * 更新抑制策略
     */
    @PutMapping("/suppression-configs/{id}")
    @Operation(summary = "更新抑制策略")
    public Result<Map<String, Object>> updateSuppressionConfig(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body
    ) {
        String name = (String) body.get("name");
        String configJson = body.containsKey("configJson")
                ? toJson(body.get("configJson") instanceof String ? body.get("configJson") : body.get("configJson"))
                : null;
        Boolean enabled = body.containsKey("enabled") ? (Boolean) body.get("enabled") : null;
        Integer priority = body.containsKey("priority") ? ((Number) body.get("priority")).intValue() : null;

        AlertSuppressionConfig config = alertSuppressionService.updateSuppressionConfig(
                id, name, configJson, enabled, priority);

        return Result.success(toSuppressionConfigMap(config));
    }

    /**
     * 删除抑制策略
     */
    @DeleteMapping("/suppression-configs/{id}")
    @Operation(summary = "删除抑制策略")
    public Result<Void> deleteSuppressionConfig(@PathVariable UUID id) {
        alertSuppressionService.deleteSuppressionConfig(id);
        return Result.success();
    }

    /**
     * 获取被抑制告警列表
     */
    @GetMapping("/suppressed")
    @Operation(summary = "获取被抑制告警列表")
    public Result<List<Map<String, Object>>> getSuppressedAlerts() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        List<AlertRecord> records = alertRecordRepository
                .findByWorkspaceIdAndSuppressedTrueOrderByCreatedAtDesc(workspaceId);

        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertRecord record : records) {
            result.add(toAlertMap(record));
        }

        return Result.success(result);
    }

    /**
     * 手动升级告警
     */
    @PostMapping("/{id}/escalate")
    @Operation(summary = "手动升级告警")
    public Result<Map<String, Object>> escalateAlert(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body
    ) {
        String toLevel = body.get("toLevel");
        if (!StringUtils.hasText(toLevel)) {
            return Result.error("必须指定升级目标级别");
        }

        AlertRecord escalated = alertSuppressionService.escalateAlert(id, toLevel);
        return Result.success(toAlertMap(escalated));
    }

    // ================== 告警聚合组接口 ==================

    /**
     * 获取告警组列表
     */
    @GetMapping("/groups")
    @Operation(summary = "获取告警组列表")
    public Result<List<Map<String, Object>>> listAlertGroups(
            @RequestParam(required = false, defaultValue = "false") Boolean activeOnly
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        List<AlertGroup> groups = Boolean.TRUE.equals(activeOnly)
                ? alertAggregationService.getActiveAlertGroups(workspaceId)
                : alertAggregationService.getAlertGroups(workspaceId);

        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertGroup group : groups) {
            result.add(toAlertGroupMap(group));
        }

        return Result.success(result);
    }

    /**
     * 获取告警组详情（含子告警）
     */
    @GetMapping("/groups/{id}")
    @Operation(summary = "获取告警组详情")
    public Result<Map<String, Object>> getAlertGroupDetail(@PathVariable UUID id) {
        AlertAggregationService.AlertGroupDetail detail = alertAggregationService.getGroupDetail(id);

        Map<String, Object> result = new LinkedHashMap<>(toAlertGroupMap(detail.group()));
        List<Map<String, Object>> alertMaps = new ArrayList<>();
        for (AlertRecord alert : detail.alerts()) {
            alertMaps.add(toAlertMap(alert));
        }
        result.put("alerts", alertMaps);

        return Result.success(result);
    }

    /**
     * 处理告警组
     */
    @PostMapping("/groups/{id}/resolve")
    @Operation(summary = "处理告警组")
    public Result<Map<String, Object>> resolveAlertGroup(@PathVariable UUID id) {
        AlertGroup group = alertAggregationService.resolveGroup(id);
        return Result.success(toAlertGroupMap(group));
    }

    // ================== 风险矩阵接口 ==================

    /**
     * 获取风险矩阵数据
     */
    @GetMapping("/risk-matrix")
    @Operation(summary = "获取风险矩阵")
    public Result<Map<String, Object>> getRiskMatrix(
            @RequestParam(required = false, defaultValue = "7") Integer days
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        LocalDateTime since = LocalDateTime.now().minusDays(days);

        // 查询活跃（非抑制）告警
        List<AlertRecord> alerts = alertRecordRepository.findActiveAlerts(workspaceId, since);

        // 查询预测结果
        List<PredictionResult> predictions = predictionResultRepository
                .findByWorkspaceIdAndCreatedAtAfter(workspaceId, since);

        // 构建 5x5 矩阵: X=Impact(1-5), Y=Probability区间
        String[] probRanges = {"0-20", "20-40", "40-60", "60-80", "80-100"};
        String[] probRangeLabels = {"0-20", "20-40", "40-60", "60-80", "80-100"};

        // 矩阵数据
        List<Map<String, Object>> matrix = new ArrayList<>();
        // equipmentId -> 最新预测结果
        Map<UUID, PredictionResult> latestPrediction = new HashMap<>();
        for (PredictionResult p : predictions) {
            latestPrediction.merge(p.getEquipmentId(), p,
                    (existing, newVal) -> newVal.getCreatedAt().isAfter(existing.getCreatedAt()) ? newVal : existing);
        }

        // 设备级别告警映射
        Map<UUID, Integer> equipmentMaxImpact = new HashMap<>();
        for (AlertRecord alert : alerts) {
            int impact = getImpactLevel(alert.getAlertLevel());
            equipmentMaxImpact.merge(alert.getEquipmentId(), impact, Math::max);
        }

        // 按设备构建矩阵
        Map<String, Set<UUID>> matrixEquipment = new LinkedHashMap<>();
        Map<String, Integer> matrixAlertCount = new LinkedHashMap<>();

        for (AlertRecord alert : alerts) {
            int impact = getImpactLevel(alert.getAlertLevel());
            PredictionResult pred = latestPrediction.get(alert.getEquipmentId());
            int probBucket = getProbabilityBucket(pred);

            String key = impact + "-" + probRangeLabels[probBucket];
            matrixEquipment.computeIfAbsent(key, k -> new HashSet<>()).add(alert.getEquipmentId());
            matrixAlertCount.merge(key, 1, Integer::sum);
        }

        for (int impact = 1; impact <= 5; impact++) {
            for (int probIdx = 0; probIdx < 5; probIdx++) {
                String key = impact + "-" + probRangeLabels[probIdx];
                Set<UUID> equipIds = matrixEquipment.getOrDefault(key, Collections.emptySet());
                int alertCount = matrixAlertCount.getOrDefault(key, 0);

                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("impact", impact);
                cell.put("probabilityRange", probRangeLabels[probIdx]);
                cell.put("equipmentCount", equipIds.size());
                cell.put("alertCount", alertCount);
                cell.put("equipmentIds", equipIds.stream().map(UUID::toString).toList());
                matrix.add(cell);
            }
        }

        // 高风险设备列表
        List<Map<String, Object>> highRiskEquipment = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : equipmentMaxImpact.entrySet()) {
            PredictionResult pred = latestPrediction.get(entry.getKey());
            double probability = pred != null && pred.getFaultProbability() != null
                    ? pred.getFaultProbability().doubleValue() : 0;
            int impact = entry.getValue();
            double riskScore = (probability / 100.0) * impact;

            if (riskScore >= 2.0) { // 风险分数 >= 2.0 为高风险
                Map<String, Object> equip = new LinkedHashMap<>();
                equip.put("equipmentId", entry.getKey().toString());
                equip.put("faultProbability", probability);
                equip.put("impactLevel", impact);
                equip.put("riskScore", Math.round(riskScore * 100.0) / 100.0);
                highRiskEquipment.add(equip);
            }
        }

        highRiskEquipment.sort((a, b) -> ((Double) b.get("riskScore")).compareTo((Double) a.get("riskScore")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("matrix", matrix);
        result.put("highRiskEquipment", highRiskEquipment);

        return Result.success(result);
    }

    // ================== 增强统计接口 ==================

    /**
     * 增强预警统计
     */
    @GetMapping("/statistics/enhanced")
    @Operation(summary = "增强预警统计")
    public Result<Map<String, Object>> getEnhancedStatistics(
            @RequestParam(required = false, defaultValue = "7") Integer days
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        LocalDateTime since = LocalDateTime.now().minusDays(days);

        // 基本级别分布
        List<Object[]> counts = alertRecordRepository.countByAlertLevel(workspaceId, since);
        Map<String, Long> levelCounts = new LinkedHashMap<>();
        levelCounts.put("info", 0L);
        levelCounts.put("warning", 0L);
        levelCounts.put("critical", 0L);
        levelCounts.put("emergency", 0L);
        for (Object[] row : counts) {
            String level = (String) row[0];
            Long count = (Long) row[1];
            levelCounts.put(level, count);
        }
        long total = levelCounts.values().stream().mapToLong(Long::longValue).sum();

        // 未确认数
        long unacknowledgedCount = alertRecordRepository.findUnacknowledged(workspaceId).size();

        // 被抑制数
        long suppressedCount = alertRecordRepository.countByWorkspaceIdAndSuppressed(workspaceId, true);

        // 活跃告警组数
        long activeGroupCount = alertGroupRepository
                .findByWorkspaceIdAndResolvedFalseOrderByCreatedAtDesc(workspaceId).size();

        // 平均确认时间
        Double avgAckTime = alertRecordRepository.avgAckTimeMinutes(workspaceId, since);
        double avgAckTimeMinutes = avgAckTime != null ? avgAckTime : 0;

        // 告警风暴检测（最近1小时>10条）
        long lastHourCount = alertRecordRepository.countRecentAlerts(workspaceId, LocalDateTime.now().minusHours(1));
        boolean stormDetected = lastHourCount > 10;

        // Top5 告警设备
        List<Object[]> topEquipment = alertRecordRepository.countByEquipment(workspaceId, since);
        List<Map<String, Object>> topEquipmentList = new ArrayList<>();
        int limit = Math.min(topEquipment.size(), 5);
        for (int i = 0; i < limit; i++) {
            Object[] row = topEquipment.get(i);
            Map<String, Object> equip = new LinkedHashMap<>();
            equip.put("equipmentId", row[0].toString());
            equip.put("alertCount", row[1]);
            topEquipmentList.add(equip);
        }

        // 按日按级别趋势
        List<Object[]> dayLevelCounts = alertRecordRepository.countByDayAndLevel(workspaceId, since);
        Map<String, Map<String, Long>> levelTrend = new LinkedHashMap<>();
        for (Object[] row : dayLevelCounts) {
            String date = row[0].toString();
            String level = (String) row[1];
            Long count = (Long) row[2];
            levelTrend.computeIfAbsent(date, k -> new LinkedHashMap<>()).put(level, count);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("levelDistribution", levelCounts);
        result.put("total", total);
        result.put("unacknowledgedCount", unacknowledgedCount);
        result.put("suppressedCount", suppressedCount);
        result.put("activeGroupCount", activeGroupCount);
        result.put("avgAckTimeMinutes", Math.round(avgAckTimeMinutes * 10.0) / 10.0);
        result.put("stormDetected", stormDetected);
        result.put("topEquipmentByAlerts", topEquipmentList);
        result.put("levelTrend", levelTrend);

        return Result.success(result);
    }

    /**
     * 告警趋势
     */
    @GetMapping("/trend")
    @Operation(summary = "告警趋势")
    public Result<List<Map<String, Object>>> getAlertTrend(
            @RequestParam(required = false, defaultValue = "7") Integer days
    ) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();
        LocalDateTime since = LocalDateTime.now().minusDays(days);

        List<Object[]> dayLevelCounts = alertRecordRepository.countByDayAndLevel(workspaceId, since);

        // 按日聚合
        Map<LocalDate, Map<String, Long>> trendMap = new TreeMap<>();
        for (Object[] row : dayLevelCounts) {
            LocalDate date;
            if (row[0] instanceof java.sql.Date sqlDate) {
                date = sqlDate.toLocalDate();
            } else if (row[0] instanceof LocalDate ld) {
                date = ld;
            } else {
                date = LocalDate.parse(row[0].toString());
            }
            String level = (String) row[1];
            Long count = (Long) row[2];
            trendMap.computeIfAbsent(date, k -> new LinkedHashMap<>()).put(level, count);
        }

        // 填充空日期
        LocalDate start = since.toLocalDate();
        LocalDate end = LocalDate.now();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            trendMap.putIfAbsent(d, new LinkedHashMap<>());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<LocalDate, Map<String, Long>> entry : trendMap.entrySet()) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", entry.getKey().toString());
            Map<String, Long> levels = entry.getValue();
            point.put("info", levels.getOrDefault("info", 0L));
            point.put("warning", levels.getOrDefault("warning", 0L));
            point.put("critical", levels.getOrDefault("critical", 0L));
            point.put("emergency", levels.getOrDefault("emergency", 0L));
            result.add(point);
        }

        return Result.success(result);
    }

    // ================== 预警规则接口 ==================

    /**
     * 获取预警规则列表
     */
    @GetMapping("/rules")
    @Operation(summary = "获取预警规则列表")
    public Result<List<Map<String, Object>>> listRules() {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        List<AlertRule> rules = alertRuleRepository.findByWorkspaceId(workspaceId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (AlertRule rule : rules) {
            result.add(toRuleMap(rule));
        }

        return Result.success(result);
    }

    /**
     * 创建预警规则
     */
    @PostMapping("/rules")
    @Operation(summary = "创建预警规则")
    public Result<Map<String, Object>> createRule(@RequestBody Map<String, Object> body) {
        UUID workspaceId = AppRequestContextHolder.requireWorkspaceId();

        AlertRule rule = new AlertRule();
        rule.setWorkspaceId(workspaceId);
        rule.setName((String) body.get("name"));
        rule.setDescription((String) body.get("description"));
        rule.setRuleType((String) body.get("ruleType"));
        
        if (body.get("equipmentId") != null) {
            rule.setEquipmentId(UUID.fromString((String) body.get("equipmentId")));
        }

        rule.setConditionConfig(toJson(body.get("conditionConfig")));
        rule.setAlertLevel((String) body.get("alertLevel"));
        rule.setEnabled((Boolean) body.getOrDefault("enabled", true));
        rule.setCooldownMinutes((Integer) body.getOrDefault("cooldownMinutes", 60));

        if (body.get("sensorTypes") != null) {
            @SuppressWarnings("unchecked")
            List<String> types = (List<String>) body.get("sensorTypes");
            rule.setSensorTypes(types.toArray(new String[0]));
        }

        if (body.get("notificationChannels") != null) {
            @SuppressWarnings("unchecked")
            List<String> channels = (List<String>) body.get("notificationChannels");
            rule.setNotificationChannels(channels.toArray(new String[0]));
        }

        if (body.get("recipients") != null) {
            @SuppressWarnings("unchecked")
            List<String> recipients = (List<String>) body.get("recipients");
            rule.setRecipients(recipients.toArray(new String[0]));
        }

        rule = alertRuleRepository.save(rule);
        return Result.success(toRuleMap(rule));
    }

    /**
     * 更新预警规则
     */
    @PutMapping("/rules/{id}")
    @Operation(summary = "更新预警规则")
    public Result<Map<String, Object>> updateRule(
            @PathVariable UUID id,
            @RequestBody Map<String, Object> body
    ) {
        AlertRule rule = alertRuleRepository.findById(id).orElse(null);
        if (rule == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "预警规则不存在");
        }

        if (body.containsKey("name")) rule.setName((String) body.get("name"));
        if (body.containsKey("description")) rule.setDescription((String) body.get("description"));
        if (body.containsKey("conditionConfig")) rule.setConditionConfig(toJson(body.get("conditionConfig")));
        if (body.containsKey("alertLevel")) rule.setAlertLevel((String) body.get("alertLevel"));
        if (body.containsKey("enabled")) rule.setEnabled((Boolean) body.get("enabled"));
        if (body.containsKey("cooldownMinutes")) rule.setCooldownMinutes((Integer) body.get("cooldownMinutes"));

        if (body.get("sensorTypes") != null) {
            @SuppressWarnings("unchecked")
            List<String> types = (List<String>) body.get("sensorTypes");
            rule.setSensorTypes(types.toArray(new String[0]));
        }

        if (body.get("notificationChannels") != null) {
            @SuppressWarnings("unchecked")
            List<String> channels = (List<String>) body.get("notificationChannels");
            rule.setNotificationChannels(channels.toArray(new String[0]));
        }

        if (body.get("recipients") != null) {
            @SuppressWarnings("unchecked")
            List<String> recipients = (List<String>) body.get("recipients");
            rule.setRecipients(recipients.toArray(new String[0]));
        }

        rule = alertRuleRepository.save(rule);
        return Result.success(toRuleMap(rule));
    }

    /**
     * 删除预警规则
     */
    @DeleteMapping("/rules/{id}")
    @Operation(summary = "删除预警规则")
    public Result<Void> deleteRule(@PathVariable UUID id) {
        alertRuleRepository.deleteById(id);
        return Result.success();
    }

    // ================== 辅助方法 ==================

    private Map<String, Object> toAlertMap(AlertRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId().toString());
        map.put("equipmentId", record.getEquipmentId().toString());
        map.put("alertLevel", record.getAlertLevel());
        map.put("alertType", record.getAlertType());
        map.put("title", record.getTitle());
        map.put("message", record.getMessage());
        map.put("notificationStatus", record.getNotificationStatus());
        map.put("acknowledged", record.getAcknowledged());
        map.put("acknowledgedBy", record.getAcknowledgedBy());
        map.put("suppressed", record.getSuppressed());
        map.put("createdAt", record.getCreatedAt().toString());
        
        if (record.getAcknowledgedAt() != null) {
            map.put("acknowledgedAt", record.getAcknowledgedAt().toString());
        }
        if (record.getRuleId() != null) {
            map.put("ruleId", record.getRuleId().toString());
        }
        if (record.getPredictionResultId() != null) {
            map.put("predictionResultId", record.getPredictionResultId().toString());
        }
        if (record.getWorkOrderId() != null) {
            map.put("workOrderId", record.getWorkOrderId().toString());
        }
        if (record.getSuppressedReason() != null) {
            map.put("suppressedReason", record.getSuppressedReason());
        }
        if (record.getSuppressedByAlertId() != null) {
            map.put("suppressedByAlertId", record.getSuppressedByAlertId().toString());
        }
        if (record.getAlertGroupId() != null) {
            map.put("alertGroupId", record.getAlertGroupId().toString());
        }
        if (record.getEscalatedFromId() != null) {
            map.put("escalatedFromId", record.getEscalatedFromId().toString());
        }
        if (record.getEscalatedAt() != null) {
            map.put("escalatedAt", record.getEscalatedAt().toString());
        }
        if (record.getCorrelationId() != null) {
            map.put("correlationId", record.getCorrelationId());
        }
        
        return map;
    }

    private Map<String, Object> toAlertGroupMap(AlertGroup group) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", group.getId().toString());
        map.put("equipmentId", group.getEquipmentId().toString());
        map.put("groupKey", group.getGroupKey());
        map.put("alertCount", group.getAlertCount());
        map.put("highestLevel", group.getHighestLevel());
        map.put("alertTypes", group.getAlertTypes());
        map.put("summary", group.getSummary());
        map.put("resolved", group.getResolved());
        map.put("createdAt", group.getCreatedAt().toString());

        if (group.getTimeWindowStart() != null) {
            map.put("timeWindowStart", group.getTimeWindowStart().toString());
        }
        if (group.getTimeWindowEnd() != null) {
            map.put("timeWindowEnd", group.getTimeWindowEnd().toString());
        }
        if (group.getUpdatedAt() != null) {
            map.put("updatedAt", group.getUpdatedAt().toString());
        }

        return map;
    }

    private Map<String, Object> toSuppressionConfigMap(AlertSuppressionConfig config) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", config.getId().toString());
        map.put("name", config.getName());
        map.put("suppressionType", config.getSuppressionType().name());
        map.put("configJson", config.getConfigJson());
        map.put("enabled", config.getEnabled());
        map.put("priority", config.getPriority());
        map.put("createdAt", config.getCreatedAt().toString());

        if (config.getUpdatedAt() != null) {
            map.put("updatedAt", config.getUpdatedAt().toString());
        }

        return map;
    }

    private Map<String, Object> toRuleMap(AlertRule rule) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", rule.getId().toString());
        map.put("name", rule.getName());
        map.put("description", rule.getDescription());
        map.put("ruleType", rule.getRuleType());
        map.put("alertLevel", rule.getAlertLevel());
        map.put("enabled", rule.getEnabled());
        map.put("cooldownMinutes", rule.getCooldownMinutes());
        map.put("createdAt", rule.getCreatedAt().toString());

        if (rule.getEquipmentId() != null) {
            map.put("equipmentId", rule.getEquipmentId().toString());
        }
        if (rule.getSensorTypes() != null) {
            map.put("sensorTypes", Arrays.asList(rule.getSensorTypes()));
        }
        if (rule.getNotificationChannels() != null) {
            map.put("notificationChannels", Arrays.asList(rule.getNotificationChannels()));
        }
        if (rule.getRecipients() != null) {
            map.put("recipients", Arrays.asList(rule.getRecipients()));
        }

        return map;
    }

    private int getImpactLevel(String alertLevel) {
        if (alertLevel == null) return 1;
        return switch (alertLevel) {
            case "emergency" -> 5;
            case "critical" -> 4;
            case "warning" -> 2;
            case "info" -> 1;
            default -> 1;
        };
    }

    private int getProbabilityBucket(PredictionResult pred) {
        if (pred == null || pred.getFaultProbability() == null) return 0;
        double prob = pred.getFaultProbability().doubleValue();
        if (prob < 20) return 0;
        if (prob < 40) return 1;
        if (prob < 60) return 2;
        if (prob < 80) return 3;
        return 4;
    }

    private String toJson(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String s) return s;
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }
}

package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.repository.FaultCaseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CaseAnalysisService {
    private final FaultCaseRepository faultCaseRepository;

    public Map<String, Object> analyzeSimilarCases(UUID workspaceId, LocalDateTime startAt, LocalDateTime endAt) {
        // 获取workspace下所有案例
        List<FaultCase> allCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId);

        // 结束时间加1天，确保包含当天的所有数据
        LocalDateTime endAtInclusive = endAt.plusDays(1);

        // 在内存中过滤时间范围
        List<FaultCase> cases = allCases.stream()
            .filter(c -> c.getCreatedAt() != null)
            .filter(c -> {
                LocalDateTime createdAt = c.getCreatedAt();
                return !createdAt.isBefore(startAt) && createdAt.isBefore(endAtInclusive);
            })
            .collect(Collectors.toList());

        Map<UUID, Long> equipmentFrequency = cases.stream()
            .collect(Collectors.groupingBy(FaultCase::getEquipmentId, Collectors.counting()));

        Map<String, Long> riskLevelDistribution = cases.stream()
            .collect(Collectors.groupingBy(c -> c.getRiskLevel() == null ? "UNKNOWN" : c.getRiskLevel(), Collectors.counting()));

        List<Map<String, Object>> hotspots = equipmentFrequency.entrySet().stream()
            .filter(e -> e.getValue() >= 3)
            .map(e -> {
                Map<String, Object> map = new HashMap<>();
                map.put("equipmentId", e.getKey().toString());
                map.put("count", e.getValue());
                return map;
            })
            .collect(Collectors.toList());

        return Map.of(
            "totalCases", cases.size(),
            "equipmentFrequency", equipmentFrequency,
            "riskLevelDistribution", riskLevelDistribution,
            "hotspots", hotspots
        );
    }
}

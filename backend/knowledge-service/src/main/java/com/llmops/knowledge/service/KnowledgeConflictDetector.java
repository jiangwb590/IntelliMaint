package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.FaultKnowledgeChunk;
import com.llmops.knowledge.repository.FaultKnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeConflictDetector {

    private final FaultKnowledgeChunkRepository faultKnowledgeChunkRepository;

    // 匹配数值区间，如 "3-5%"、"40-60℃"、"1.5-2.0MPa"
    private static final Pattern RANGE_PATTERN =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*[-~～]\\s*(\\d+(?:\\.\\d+)?)\\s*([%℃°CMPakgNms]+)");

    // 匹配单个数值带单位，如 "50%"、"80℃"
    private static final Pattern VALUE_WITH_UNIT_PATTERN =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*([%℃°CMPakgNms]+)");

    /**
     * 检测新内容与已有知识的数值范围冲突
     */
    public List<String> detectConflicts(UUID workspaceId, String faultType, String newContent) {
        List<String> conflicts = new ArrayList<>();
        try {
            // 查询同workspace已有的知识
            List<FaultKnowledgeChunk> existingChunks = faultKnowledgeChunkRepository
                    .findByWorkspaceIdAndSourceTypeIn(workspaceId, List.of("maintenance_doc", "case_review"));

            if (existingChunks.isEmpty()) {
                return conflicts;
            }

            // 提取新内容中的数值区间
            List<NumericRange> newRanges = extractRanges(newContent);
            if (newRanges.isEmpty()) {
                return conflicts;
            }

            for (FaultKnowledgeChunk chunk : existingChunks) {
                if (chunk.getContent() == null) {
                    continue;
                }
                List<NumericRange> existingRanges = extractRanges(chunk.getContent());
                for (NumericRange newRange : newRanges) {
                    for (NumericRange existingRange : existingRanges) {
                        if (newRange.unit.equals(existingRange.unit) && isConflicting(newRange, existingRange)) {
                            String conflictMsg = String.format(
                                    "与已有知识冲突：新内容中[%s%s~%s%s]与已有内容[%s%s~%s%s]数值范围不一致（来源：%s）",
                                    newRange.min, newRange.unit, newRange.max, newRange.unit,
                                    existingRange.min, existingRange.unit, existingRange.max, existingRange.unit,
                                    chunk.getTitle() != null ? chunk.getTitle() : chunk.getId().toString()
                            );
                            conflicts.add(conflictMsg);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("detectConflicts failed, skip conflict check: {}", e.getMessage());
        }
        return conflicts;
    }

    private List<NumericRange> extractRanges(String content) {
        List<NumericRange> ranges = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return ranges;
        }
        Matcher matcher = RANGE_PATTERN.matcher(content);
        while (matcher.find()) {
            try {
                double min = Double.parseDouble(matcher.group(1));
                double max = Double.parseDouble(matcher.group(2));
                String unit = matcher.group(3).trim();
                ranges.add(new NumericRange(min, max, unit));
            } catch (NumberFormatException ignored) {
            }
        }
        // 若没有区间，则尝试提取单值（视为 min==max 的退化区间）
        if (ranges.isEmpty()) {
            Matcher vm = VALUE_WITH_UNIT_PATTERN.matcher(content);
            while (vm.find()) {
                try {
                    double val = Double.parseDouble(vm.group(1));
                    String unit = vm.group(2).trim();
                    ranges.add(new NumericRange(val, val, unit));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return ranges;
    }

    /**
     * 判断两个区间是否冲突（不重叠且单位相同）
     */
    private boolean isConflicting(NumericRange a, NumericRange b) {
        // 如果区间完全不重叠，认为存在冲突
        return a.max < b.min || b.max < a.min;
    }

    private static class NumericRange {
        final double min;
        final double max;
        final String unit;

        NumericRange(double min, double max, String unit) {
            this.min = min;
            this.max = max;
            this.unit = unit;
        }
    }
}

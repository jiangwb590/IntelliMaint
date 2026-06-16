package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.repository.FaultCaseRepository;
import com.llmops.knowledge.repository.KnowledgeBaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * AI知识工厂服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeFactoryService {

    private final FaultCaseRepository faultCaseRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;

    /**
     * 获取知识工厂统计数据
     */
    public KnowledgeFactoryStatsDTO getStats(UUID workspaceId) {
        // 统计知识条目
        long knowledgeCount = knowledgeBaseRepository.countByWorkspaceId(workspaceId);
        
        // 统计故障案例
        long faultCaseCount = faultCaseRepository.countByWorkspaceId(workspaceId);

        return KnowledgeFactoryStatsDTO.builder()
                .totalKnowledgeCount(knowledgeCount + faultCaseCount)
                .sopDocumentCount(89L) // 模拟数据
                .faultCaseCount(faultCaseCount)
                .todayProgress(262)
                .todayTarget(328)
                .build();
    }

    /**
     * 获取知识来源列表
     */
    public List<KnowledgeSourceDTO> getSources(UUID workspaceId) {
        // 获取各来源的待处理数量
        long pendingFaultCases = faultCaseRepository.countByWorkspaceIdAndStatus(workspaceId, "PENDING_DIAGNOSIS");

        return List.of(
                KnowledgeSourceDTO.builder()
                        .id("workorders")
                        .name("维修工单")
                        .icon("FileTextOutlined")
                        .pendingCount(328)
                        .active(true)
                        .build(),
                KnowledgeSourceDTO.builder()
                        .id("manuals")
                        .name("设备手册")
                        .icon("BookOutlined")
                        .pendingCount(56)
                        .active(false)
                        .build(),
                KnowledgeSourceDTO.builder()
                        .id("logs")
                        .name("维修日志")
                        .icon("ToolOutlined")
                        .pendingCount(1024)
                        .active(false)
                        .build(),
                KnowledgeSourceDTO.builder()
                        .id("experts")
                        .name("专家经验")
                        .icon("ExperimentOutlined")
                        .pendingCount(89)
                        .active(false)
                        .build()
        );
    }

    /**
     * 获取AI处理结果（待审核）
     */
    public List<KnowledgeProcessResultDTO> getProcessResults(UUID workspaceId, String status, int limit) {
        // 从已完成的故障案例中提取知识，只获取待处理状态的
        List<FaultCase> faultCases = faultCaseRepository.findByWorkspaceIdOrderByUpdatedAtDesc(workspaceId).stream()
                .filter(fc -> fc.getDiagnosisConfidence() != null)
                .filter(fc -> fc.getKnowledgeProcessStatus() == null || "PENDING".equals(fc.getKnowledgeProcessStatus()))
                .limit(limit)
                .toList();

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

        return faultCases.stream()
                .map(fc -> KnowledgeProcessResultDTO.builder()
                        .id(fc.getId().toString())
                        .title(fc.getTitle())
                        .status(fc.getDiagnosisConfidence() != null && fc.getDiagnosisConfidence().compareTo(new BigDecimal("0.8")) > 0 ? "extracted" : "processing")
                        .phenomenon(fc.getDescription())
                        .cause(extractCause(fc))
                        .solution(extractSolution(fc))
                        .source("故障案例 #" + fc.getId().toString().substring(0, 8))
                        .confidence(fc.getDiagnosisConfidence() != null ? fc.getDiagnosisConfidence().doubleValue() * 100 : 0.0)
                        .createdAt(fc.getCreatedAt() != null ? fc.getCreatedAt().format(formatter) : "")
                        .tags(extractTags(fc))
                        .build())
                .toList();
    }

    /**
     * 获取生成的知识条目
     */
    public List<GeneratedKnowledgeDTO> getGeneratedKnowledge(UUID workspaceId, String type, int limit) {
        // 模拟生成的知识条目
        return List.of(
                GeneratedKnowledgeDTO.builder()
                        .id("1")
                        .title("数控机床轴承更换SOP")
                        .description("自动生成标准化操作流程")
                        .type("sop")
                        .tags(List.of("数控机床", "轴承", "SOP"))
                        .createdAt(LocalDate.now().toString())
                        .build(),
                GeneratedKnowledgeDTO.builder()
                        .id("2")
                        .title("液压系统故障诊断树")
                        .description("基于历史案例的决策树")
                        .type("rule")
                        .tags(List.of("液压系统", "诊断"))
                        .createdAt(LocalDate.now().toString())
                        .build(),
                GeneratedKnowledgeDTO.builder()
                        .id("3")
                        .title("焊接机器人导电嘴更换")
                        .description("快速更换操作指南")
                        .type("sop")
                        .tags(List.of("焊接", "导电嘴"))
                        .createdAt(LocalDate.now().toString())
                        .build()
        );
    }

    /**
     * 确认知识入库
     */
    public boolean confirmKnowledge(UUID workspaceId, String resultId) {
        log.info("确认知识入库: workspaceId={}, resultId={}", workspaceId, resultId);
        try {
            UUID faultCaseId = UUID.fromString(resultId);
            FaultCase faultCase = faultCaseRepository.findById(faultCaseId).orElse(null);
            if (faultCase != null && faultCase.getWorkspaceId().equals(workspaceId)) {
                faultCase.setKnowledgeProcessStatus("CONFIRMED");
                faultCaseRepository.save(faultCase);
                log.info("知识入库成功: faultCaseId={}", faultCaseId);
                return true;
            }
            log.warn("未找到故障案例或工作空间不匹配: resultId={}", resultId);
            return false;
        } catch (Exception e) {
            log.error("确认知识入库失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 忽略处理结果
     */
    public boolean ignoreResult(UUID workspaceId, String resultId) {
        log.info("忽略处理结果: workspaceId={}, resultId={}", workspaceId, resultId);
        try {
            UUID faultCaseId = UUID.fromString(resultId);
            FaultCase faultCase = faultCaseRepository.findById(faultCaseId).orElse(null);
            if (faultCase != null && faultCase.getWorkspaceId().equals(workspaceId)) {
                faultCase.setKnowledgeProcessStatus("IGNORED");
                faultCaseRepository.save(faultCase);
                log.info("已忽略处理结果: faultCaseId={}", faultCaseId);
                return true;
            }
            log.warn("未找到故障案例或工作空间不匹配: resultId={}", resultId);
            return false;
        } catch (Exception e) {
            log.error("忽略处理结果失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 提取故障原因
     */
    private String extractCause(FaultCase fc) {
        if (fc.getDiagnosisExplanation() != null && !fc.getDiagnosisExplanation().isEmpty()) {
            // 简化处理：截取前100字符
            String explanation = fc.getDiagnosisExplanation();
            return explanation.length() > 100 ? explanation.substring(0, 100) + "..." : explanation;
        }
        return "待分析";
    }

    /**
     * 提取解决方案
     */
    private String extractSolution(FaultCase fc) {
        if (fc.getSopSteps() != null && !fc.getSopSteps().isEmpty()) {
            return "已生成" + fc.getSopSteps().size() + "步SOP";
        }
        return "待生成";
    }

    /**
     * 提取标签
     */
    private List<String> extractTags(FaultCase fc) {
        List<String> tags = new ArrayList<>();
        if (fc.getTitle() != null) {
            // 从标题中提取关键词作为标签
            if (fc.getTitle().contains("数控")) tags.add("数控机床");
            if (fc.getTitle().contains("液压")) tags.add("液压系统");
            if (fc.getTitle().contains("焊接")) tags.add("焊接机器人");
            if (fc.getTitle().contains("轴承")) tags.add("轴承");
            if (fc.getTitle().contains("主轴")) tags.add("主轴");
        }
        return tags.isEmpty() ? List.of("故障诊断") : tags;
    }
}

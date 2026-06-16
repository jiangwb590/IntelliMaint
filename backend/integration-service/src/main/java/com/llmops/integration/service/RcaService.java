package com.llmops.integration.service;

import com.llmops.integration.dto.RcaDTO;
import com.llmops.integration.entity.FiveWhyNodeEntity;
import com.llmops.integration.entity.FtaNodeEntity;
import com.llmops.integration.entity.RootCauseAnalysisEntity;
import com.llmops.integration.repository.FiveWhyNodeRepository;
import com.llmops.integration.repository.FtaNodeRepository;
import com.llmops.integration.repository.RootCauseAnalysisRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 根因分析(RCA)服务
 * 支持FTA故障树分析和5-Why分析法
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RcaService {

    private final RootCauseAnalysisRepository rcaRepository;
    private final FtaNodeRepository ftaNodeRepository;
    private final FiveWhyNodeRepository fiveWhyNodeRepository;

    // ==================== RCA CRUD ====================

    /**
     * 创建RCA分析
     */
    @Transactional
    public RcaDTO.RcaDetail createRca(UUID workspaceId, RcaDTO.CreateRcaRequest request) {
        RootCauseAnalysisEntity entity = RootCauseAnalysisEntity.builder()
                .workspaceId(workspaceId)
                .faultCaseId(request.getFaultCaseId())
                .equipmentId(request.getEquipmentId())
                .title(request.getTitle())
                .analysisMethod(request.getAnalysisMethod())
                .topEvent(request.getTopEvent())
                .status("DRAFT")
                .build();
        entity = rcaRepository.save(entity);

        // 初始化默认结构
        if ("FTA".equals(request.getAnalysisMethod())) {
            createDefaultFtaTree(entity.getId(), request.getTopEvent());
        } else if ("FIVE_WHY".equals(request.getAnalysisMethod())) {
            createDefaultFiveWhyChain(entity.getId(), request.getTopEvent());
        }

        return getRcaDetail(entity.getId());
    }

    /**
     * 获取工作空间下的RCA列表
     */
    public List<RcaDTO.RcaSummary> getRcaList(UUID workspaceId) {
        return rcaRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId)
                .stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * 获取故障案例关联的RCA列表
     */
    public List<RcaDTO.RcaSummary> getRcaByFaultCase(UUID faultCaseId) {
        return rcaRepository.findByFaultCaseIdOrderByCreatedAtDesc(faultCaseId)
                .stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    /**
     * 获取RCA详情（包含FTA树或5-Why链）
     */
    public RcaDTO.RcaDetail getRcaDetail(UUID rcaId) {
        RootCauseAnalysisEntity entity = rcaRepository.findById(rcaId)
                .orElseThrow(() -> new RuntimeException("RCA不存在: " + rcaId));

        RcaDTO.RcaDetail detail = RcaDTO.RcaDetail.builder()
                .id(entity.getId())
                .faultCaseId(entity.getFaultCaseId())
                .equipmentId(entity.getEquipmentId())
                .title(entity.getTitle())
                .analysisMethod(entity.getAnalysisMethod())
                .status(entity.getStatus())
                .topEvent(entity.getTopEvent())
                .rootCause(entity.getRootCause())
                .correctiveAction(entity.getCorrectiveAction())
                .preventiveAction(entity.getPreventiveAction())
                .analyst(entity.getAnalyst())
                .reviewer(entity.getReviewer())
                .reviewedAt(entity.getReviewedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();

        if ("FTA".equals(entity.getAnalysisMethod())) {
            detail.setFtaTree(buildFtaTree(entity.getId()));
        } else if ("FIVE_WHY".equals(entity.getAnalysisMethod())) {
            detail.setFiveWhyChain(buildFiveWhyChain(entity.getId()));
        }

        return detail;
    }

    /**
     * 更新FTA故障树
     */
    @Transactional
    public RcaDTO.RcaDetail updateFtaTree(UUID rcaId, RcaDTO.UpdateFtaNodeRequest request) {
        RootCauseAnalysisEntity entity = rcaRepository.findById(rcaId)
                .orElseThrow(() -> new RuntimeException("RCA不存在: " + rcaId));

        if (!"FTA".equals(entity.getAnalysisMethod())) {
            throw new RuntimeException("该RCA不是FTA分析方法");
        }

        // 删除旧节点并重建
        ftaNodeRepository.deleteByRcaId(rcaId);
        if (request.getRootNode() != null) {
            saveFtaNodeTree(rcaId, null, request.getRootNode(), 0);
        }

        // 更新RCA状态为进行中
        if ("DRAFT".equals(entity.getStatus())) {
            entity.setStatus("IN_PROGRESS");
            rcaRepository.save(entity);
        }

        return getRcaDetail(rcaId);
    }

    /**
     * 更新5-Why分析链
     */
    @Transactional
    public RcaDTO.RcaDetail updateFiveWhyChain(UUID rcaId, RcaDTO.UpdateFiveWhyRequest request) {
        RootCauseAnalysisEntity entity = rcaRepository.findById(rcaId)
                .orElseThrow(() -> new RuntimeException("RCA不存在: " + rcaId));

        if (!"FIVE_WHY".equals(entity.getAnalysisMethod())) {
            throw new RuntimeException("该RCA不是5-Why分析方法");
        }

        // 删除旧节点并重建
        fiveWhyNodeRepository.deleteByRcaId(rcaId);
        if (request.getChain() != null) {
            for (RcaDTO.FiveWhyNodeData nodeData : request.getChain()) {
                FiveWhyNodeEntity node = FiveWhyNodeEntity.builder()
                        .rcaId(rcaId)
                        .whyLevel(nodeData.getWhyLevel())
                        .question(nodeData.getQuestion())
                        .answer(nodeData.getAnswer())
                        .evidence(nodeData.getEvidence())
                        .isRootCause(nodeData.getIsRootCause())
                        .correctiveAction(nodeData.getCorrectiveAction())
                        .build();
                fiveWhyNodeRepository.save(node);
            }
        }

        // 更新RCA状态
        if ("DRAFT".equals(entity.getStatus())) {
            entity.setStatus("IN_PROGRESS");
            rcaRepository.save(entity);
        }

        return getRcaDetail(rcaId);
    }

    /**
     * 完成RCA分析
     */
    @Transactional
    public RcaDTO.RcaDetail completeRca(UUID rcaId, RcaDTO.CompleteRcaRequest request) {
        RootCauseAnalysisEntity entity = rcaRepository.findById(rcaId)
                .orElseThrow(() -> new RuntimeException("RCA不存在: " + rcaId));

        entity.setStatus("COMPLETED");
        entity.setRootCause(request.getRootCause());
        entity.setCorrectiveAction(request.getCorrectiveAction());
        entity.setPreventiveAction(request.getPreventiveAction());
        rcaRepository.save(entity);

        return getRcaDetail(rcaId);
    }

    /**
     * 审核RCA
     */
    @Transactional
    public RcaDTO.RcaDetail verifyRca(UUID rcaId, String reviewer) {
        RootCauseAnalysisEntity entity = rcaRepository.findById(rcaId)
                .orElseThrow(() -> new RuntimeException("RCA不存在: " + rcaId));

        entity.setStatus("VERIFIED");
        entity.setReviewer(reviewer);
        entity.setReviewedAt(LocalDateTime.now());
        rcaRepository.save(entity);

        return getRcaDetail(rcaId);
    }

    /**
     * 删除RCA
     */
    @Transactional
    public void deleteRca(UUID rcaId) {
        ftaNodeRepository.deleteByRcaId(rcaId);
        fiveWhyNodeRepository.deleteByRcaId(rcaId);
        rcaRepository.deleteById(rcaId);
    }

    // ==================== 私有方法 ====================

    /**
     * 创建默认FTA故障树（只有顶事件节点）
     */
    private void createDefaultFtaTree(UUID rcaId, String topEvent) {
        FtaNodeEntity rootNode = FtaNodeEntity.builder()
                .rcaId(rcaId)
                .parentId(null)
                .nodeType("EVENT")
                .eventType("TOP_EVENT")
                .description(topEvent != null ? topEvent : "未定义顶事件")
                .probability(null)
                .isConfirmed(false)
                .sortOrder(0)
                .build();
        ftaNodeRepository.save(rootNode);
    }

    /**
     * 创建默认5-Why链（5个空白层级）
     */
    private void createDefaultFiveWhyChain(UUID rcaId, String topEvent) {
        for (int i = 1; i <= 5; i++) {
            FiveWhyNodeEntity node = FiveWhyNodeEntity.builder()
                    .rcaId(rcaId)
                    .whyLevel(i)
                    .question(i == 1 ? "为什么发生: " + (topEvent != null ? topEvent : "?") : "为什么?")
                    .answer("")
                    .evidence("")
                    .isRootCause(i == 5)
                    .correctiveAction("")
                    .build();
            fiveWhyNodeRepository.save(node);
        }
    }

    /**
     * 递归构建FTA树
     */
    private RcaDTO.FtaNodeData buildFtaTree(UUID rcaId) {
        List<FtaNodeEntity> allNodes = ftaNodeRepository.findByRcaIdOrderBySortOrderAsc(rcaId);

        // 找根节点
        FtaNodeEntity root = allNodes.stream()
                .filter(n -> n.getParentId() == null)
                .findFirst()
                .orElse(null);

        if (root == null) return null;

        // 构建parentId -> children映射
        Map<UUID, List<FtaNodeEntity>> childrenMap = allNodes.stream()
                .filter(n -> n.getParentId() != null)
                .collect(Collectors.groupingBy(FtaNodeEntity::getParentId));

        return convertFtaNode(root, childrenMap);
    }

    /**
     * 递归转换FTA节点
     */
    private RcaDTO.FtaNodeData convertFtaNode(FtaNodeEntity entity, Map<UUID, List<FtaNodeEntity>> childrenMap) {
        List<RcaDTO.FtaNodeData> children = childrenMap.getOrDefault(entity.getId(), Collections.emptyList())
                .stream()
                .map(child -> convertFtaNode(child, childrenMap))
                .collect(Collectors.toList());

        return RcaDTO.FtaNodeData.builder()
                .id(entity.getId())
                .parentId(entity.getParentId())
                .nodeType(entity.getNodeType())
                .eventType(entity.getEventType())
                .description(entity.getDescription())
                .probability(entity.getProbability())
                .isConfirmed(entity.getIsConfirmed())
                .evidence(entity.getEvidence())
                .sortOrder(entity.getSortOrder())
                .children(children)
                .build();
    }

    /**
     * 构建5-Why链
     */
    private List<RcaDTO.FiveWhyNodeData> buildFiveWhyChain(UUID rcaId) {
        return fiveWhyNodeRepository.findByRcaIdOrderByWhyLevelAsc(rcaId)
                .stream()
                .map(entity -> RcaDTO.FiveWhyNodeData.builder()
                        .whyLevel(entity.getWhyLevel())
                        .question(entity.getQuestion())
                        .answer(entity.getAnswer())
                        .evidence(entity.getEvidence())
                        .isRootCause(entity.getIsRootCause())
                        .correctiveAction(entity.getCorrectiveAction())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * 递归保存FTA节点树
     */
    private void saveFtaNodeTree(UUID rcaId, UUID parentId, RcaDTO.FtaNodeData nodeData, int sortOrder) {
        FtaNodeEntity entity = FtaNodeEntity.builder()
                .rcaId(rcaId)
                .parentId(parentId)
                .nodeType(nodeData.getNodeType())
                .eventType(nodeData.getEventType())
                .description(nodeData.getDescription())
                .probability(nodeData.getProbability())
                .isConfirmed(nodeData.getIsConfirmed())
                .evidence(nodeData.getEvidence())
                .sortOrder(sortOrder)
                .build();
        entity = ftaNodeRepository.save(entity);

        if (nodeData.getChildren() != null) {
            for (int i = 0; i < nodeData.getChildren().size(); i++) {
                saveFtaNodeTree(rcaId, entity.getId(), nodeData.getChildren().get(i), i);
            }
        }
    }

    /**
     * Entity转Summary
     */
    private RcaDTO.RcaSummary toSummary(RootCauseAnalysisEntity entity) {
        return RcaDTO.RcaSummary.builder()
                .id(entity.getId())
                .faultCaseId(entity.getFaultCaseId())
                .equipmentId(entity.getEquipmentId())
                .title(entity.getTitle())
                .analysisMethod(entity.getAnalysisMethod())
                .status(entity.getStatus())
                .topEvent(entity.getTopEvent())
                .rootCause(entity.getRootCause())
                .analyst(entity.getAnalyst())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

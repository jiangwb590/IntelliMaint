package com.llmops.workflow.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowVersionDTO;
import com.llmops.workflow.entity.Workflow;
import com.llmops.workflow.entity.WorkflowVersion;
import com.llmops.workflow.repository.WorkflowRepository;
import com.llmops.workflow.repository.WorkflowVersionRepository;
import com.llmops.workflow.service.WorkflowVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 工作流版本服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowVersionServiceImpl implements WorkflowVersionService {

    private final WorkflowVersionRepository versionRepository;
    private final WorkflowRepository workflowRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public WorkflowVersionDTO createVersion(UUID workflowId, String description, UUID userId, String userName) {
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));

        // 获取当前最大版本号
        Integer maxVersion = versionRepository.getMaxVersionNumber(workflowId);
        int newVersionNumber = (maxVersion != null ? maxVersion : 0) + 1;

        // 创建新版本
        WorkflowVersion version = new WorkflowVersion();
        version.setWorkflowId(workflowId);
        version.setVersionNumber(newVersionNumber);
        version.setDescription(description);
        version.setDefinition(workflow.getDefinition());
        version.setPublishedBy(userId);
        version.setPublishedByName(userName);
        version.setStatus("published");
        version.setIsCurrent(true);
        version.setNodeCount(workflow.getNodeCount());
        version.setCreatedAt(LocalDateTime.now());
        version.setUpdatedAt(LocalDateTime.now());

        // 清除之前的当前版本标记
        versionRepository.clearCurrentVersion(workflowId);

        version = versionRepository.save(version);

        log.info("创建工作流版本成功: workflowId={}, versionNumber={}, userId={}", 
                workflowId, newVersionNumber, userId);

        return convertToDTO(version);
    }

    @Override
    @Transactional
    public WorkflowVersionDTO publishVersion(UUID workflowId, String description, UUID userId, String userName) {
        return createVersion(workflowId, description, userId, userName);
    }

    @Override
    public List<WorkflowVersionDTO> getVersions(UUID workflowId) {
        List<WorkflowVersion> versions = versionRepository.findByWorkflowIdOrderByVersionNumberDesc(workflowId);
        return versions.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public WorkflowVersionDTO getVersion(UUID workflowId, Integer versionNumber) {
        WorkflowVersion version = versionRepository.findByWorkflowIdAndVersionNumber(workflowId, versionNumber)
                .orElseThrow(() -> new BusinessException("版本不存在"));
        return convertToDTO(version);
    }

    @Override
    @Transactional
    public WorkflowVersionDTO rollbackToVersion(UUID workflowId, Integer versionNumber, UUID userId, String userName) {
        // 获取要回滚的版本
        WorkflowVersion targetVersion = versionRepository.findByWorkflowIdAndVersionNumber(workflowId, versionNumber)
                .orElseThrow(() -> new BusinessException("目标版本不存在"));

        // 更新工作流定义
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在"));
        workflow.setDefinition(targetVersion.getDefinition());
        workflow.setNodeCount(targetVersion.getNodeCount());
        workflow.setUpdatedBy(userId);
        workflowRepository.save(workflow);

        // 创建新版本记录（作为回滚操作）
        Integer maxVersion = versionRepository.getMaxVersionNumber(workflowId);
        int newVersionNumber = (maxVersion != null ? maxVersion : 0) + 1;

        WorkflowVersion rollbackVersion = new WorkflowVersion();
        rollbackVersion.setWorkflowId(workflowId);
        rollbackVersion.setVersionNumber(newVersionNumber);
        rollbackVersion.setDescription(String.format("回滚到版本 %d: %s", versionNumber, targetVersion.getDescription()));
        rollbackVersion.setDefinition(targetVersion.getDefinition());
        rollbackVersion.setPublishedBy(userId);
        rollbackVersion.setPublishedByName(userName);
        rollbackVersion.setStatus("published");
        rollbackVersion.setIsCurrent(true);
        rollbackVersion.setNodeCount(targetVersion.getNodeCount());
        rollbackVersion.setCreatedAt(LocalDateTime.now());
        rollbackVersion.setUpdatedAt(LocalDateTime.now());

        // 清除之前的当前版本标记
        versionRepository.clearCurrentVersion(workflowId);

        rollbackVersion = versionRepository.save(rollbackVersion);

        log.info("回滚工作流版本成功: workflowId={}, fromVersion={}, toVersion={}, userId={}", 
                workflowId, maxVersion, versionNumber, userId);

        return convertToDTO(rollbackVersion);
    }

    @Override
    @Transactional
    public void deleteVersion(UUID versionId) {
        WorkflowVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new BusinessException("版本不存在"));

        if (version.getIsCurrent()) {
            throw new BusinessException("不能删除当前版本");
        }

        versionRepository.delete(version);
        log.info("删除工作流版本成功: versionId={}", versionId);
    }

    @Override
    public WorkflowVersionDTO getCurrentVersion(UUID workflowId) {
        WorkflowVersion version = versionRepository.findByWorkflowIdAndIsCurrentTrue(workflowId)
                .orElseThrow(() -> new BusinessException("当前版本不存在"));
        return convertToDTO(version);
    }

    @Override
    @Transactional
    public void setCurrentVersion(UUID versionId, UUID userId) {
        WorkflowVersion version = versionRepository.findById(versionId)
                .orElseThrow(() -> new BusinessException("版本不存在"));

        // 清除该工作流的所有当前版本标记
        versionRepository.clearCurrentVersion(version.getWorkflowId());

        // 设置为当前版本
        version.setIsCurrent(true);
        versionRepository.save(version);

        log.info("设置当前版本成功: versionId={}, userId={}", versionId, userId);
    }

    /**
     * 转换为 DTO
     */
    private WorkflowVersionDTO convertToDTO(WorkflowVersion version) {
        WorkflowVersionDTO.WorkflowVersionDTOBuilder builder = WorkflowVersionDTO.builder()
                .id(version.getId())
                .workflowId(version.getWorkflowId())
                .versionNumber(version.getVersionNumber())
                .description(version.getDescription())
                .publishedBy(version.getPublishedBy())
                .publishedByName(version.getPublishedByName())
                .isCurrent(version.getIsCurrent())
                .status(version.getStatus())
                .createdAt(version.getCreatedAt())
                .updatedAt(version.getUpdatedAt())
                .nodeCount(version.getNodeCount())
                .notes(version.getNotes());

        // 解析工作流定义
        if (version.getDefinition() != null && !version.getDefinition().isEmpty()) {
            try {
                WorkflowDefinition definition = objectMapper.readValue(version.getDefinition(), WorkflowDefinition.class);
                builder.definition(definition);
            } catch (JsonProcessingException e) {
                log.error("解析工作流定义失败", e);
            }
        }

        return builder.build();
    }
}
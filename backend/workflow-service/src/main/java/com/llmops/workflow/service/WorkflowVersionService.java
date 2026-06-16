package com.llmops.workflow.service;

import com.llmops.workflow.dto.WorkflowVersionDTO;

import java.util.List;
import java.util.UUID;

/**
 * 工作流版本服务接口
 */
public interface WorkflowVersionService {

    /**
     * 创建新版本
     */
    WorkflowVersionDTO createVersion(UUID workflowId, String description, UUID userId, String userName);

    /**
     * 发布新版本
     */
    WorkflowVersionDTO publishVersion(UUID workflowId, String description, UUID userId, String userName);

    /**
     * 获取工作流的所有版本
     */
    List<WorkflowVersionDTO> getVersions(UUID workflowId);

    /**
     * 获取指定版本
     */
    WorkflowVersionDTO getVersion(UUID workflowId, Integer versionNumber);

    /**
     * 回滚到指定版本
     */
    WorkflowVersionDTO rollbackToVersion(UUID workflowId, Integer versionNumber, UUID userId, String userName);

    /**
     * 删除版本
     */
    void deleteVersion(UUID versionId);

    /**
     * 获取当前版本
     */
    WorkflowVersionDTO getCurrentVersion(UUID workflowId);

    /**
     * 设置为当前版本
     */
    void setCurrentVersion(UUID versionId, UUID userId);
}
package com.llmops.workflow.service;

import com.llmops.workflow.dto.WorkflowTemplateDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

/**
 * 工作流模板服务接口
 */
public interface WorkflowTemplateService {

    /**
     * 获取公开模板列表
     */
    Page<WorkflowTemplateDTO> getPublicTemplates(String category, String keyword, Pageable pageable);

    /**
     * 获取热门模板
     */
    List<WorkflowTemplateDTO> getHotTemplates(int limit);

    /**
     * 获取模板详情
     */
    WorkflowTemplateDTO getTemplateDetail(UUID templateId);

    /**
     * 从模板创建工作流
     */
    UUID createWorkflowFromTemplate(UUID templateId, String name, UUID workspaceId, UUID userId);

    /**
     * 创建模板
     */
    WorkflowTemplateDTO createTemplate(WorkflowTemplateDTO dto, UUID userId, String userName);

    /**
     * 创建模板（从工作流）
     */
    WorkflowTemplateDTO createTemplateFromWorkflow(UUID workflowId, String name, String description, 
            String category, String[] tags, Boolean isPublic, UUID userId, String userName);

    /**
     * 更新模板
     */
    WorkflowTemplateDTO updateTemplate(UUID templateId, String name, String description,
            String category, String[] tags, Boolean isPublic);

    /**
     * 删除模板
     */
    void deleteTemplate(UUID templateId);

    /**
     * 增加使用次数
     */
    void incrementUseCount(UUID templateId);

    /**
     * 点赞模板
     */
    void likeTemplate(UUID templateId);

    /**
     * 获取所有分类
     */
    List<String> getAllCategories();

    /**
     * 获取用户创建的模板
     */
    Page<WorkflowTemplateDTO> getUserTemplates(UUID userId, Pageable pageable);

    /**
     * 按故障条件查询已启用的工作空间模板
     */
    List<WorkflowTemplateDTO> getFaultTemplates(UUID workspaceId, String faultType, String severity);

    /**
     * 创建故障工作流模板
     */
    WorkflowTemplateDTO createFaultTemplate(WorkflowTemplateDTO dto, UUID workspaceId, UUID userId, String userName);

    /**
     * 更新故障工作流模板（version 自动 +1）
     */
    WorkflowTemplateDTO updateFaultTemplate(UUID templateId, WorkflowTemplateDTO dto);

    /**
     * 软删除模板（enabled=false）
     */
    void disableTemplate(UUID templateId);
}

package com.llmops.workflow.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.common.exception.BusinessException;
import com.llmops.workflow.dto.WorkflowDefinition;
import com.llmops.workflow.dto.WorkflowDTO;
import com.llmops.workflow.dto.WorkflowTemplateDTO;
import com.llmops.workflow.entity.Workflow;
import com.llmops.workflow.entity.WorkflowTemplate;
import com.llmops.workflow.repository.WorkflowRepository;
import com.llmops.workflow.repository.WorkflowTemplateRepository;
import com.llmops.workflow.service.WorkflowTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 工作流模板服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowTemplateServiceImpl implements WorkflowTemplateService {

    private final WorkflowTemplateRepository templateRepository;
    private final WorkflowRepository workflowRepository;
    private final ObjectMapper objectMapper;

    @Override
    public Page<WorkflowTemplateDTO> getPublicTemplates(String category, String keyword, Pageable pageable) {
        Page<WorkflowTemplate> templates;
        
        if (keyword != null && !keyword.isEmpty()) {
            templates = templateRepository.searchPublicTemplates(keyword, pageable);
        } else if (category != null && !category.isEmpty()) {
            templates = templateRepository.findByIsPublicTrueAndCategoryAndStatus(
                    category, "published", pageable);
        } else {
            templates = templateRepository.findByIsPublicTrueAndStatus("published", pageable);
        }
        
        return templates.map(this::convertToDTO);
    }

    @Override
    public List<WorkflowTemplateDTO> getHotTemplates(int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        List<WorkflowTemplate> templates = templateRepository.findTopTemplates(pageable);
        return templates.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public WorkflowTemplateDTO getTemplateDetail(UUID templateId) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        
        WorkflowTemplateDTO dto = convertToDTO(template);
        
        // 解析工作流定义
        if (template.getDefinition() != null && !template.getDefinition().isEmpty()) {
            try {
                WorkflowDefinition definition = objectMapper.readValue(
                        template.getDefinition(), WorkflowDefinition.class);
                dto.setDefinition(definition);
            } catch (JsonProcessingException e) {
                log.error("解析模板定义失败", e);
            }
        }
        
        return dto;
    }

    @Override
    @Transactional
    public WorkflowTemplateDTO createTemplate(WorkflowTemplateDTO dto, UUID userId, String userName) {
        WorkflowTemplate template = new WorkflowTemplate();
        template.setName(dto.getName());
        template.setDescription(dto.getDescription());
        template.setIcon(dto.getIcon());
        template.setCategory(dto.getCategory() != null ? dto.getCategory() : "custom");
        template.setTags(dto.getTags());
        template.setIsPublic(dto.getIsPublic() != null ? dto.getIsPublic() : true);
        template.setCreatedBy(userId);
        template.setCreatedByName(userName);
        template.setStatus("published");
        
        // 处理工作流定义
        if (dto.getDefinition() != null) {
            try {
                String definitionJson = objectMapper.writeValueAsString(dto.getDefinition());
                template.setDefinition(definitionJson);
                if (dto.getDefinition().getNodes() != null) {
                    template.setNodeCount(dto.getDefinition().getNodes().size());
                }
            } catch (JsonProcessingException e) {
                log.error("序列化模板定义失败", e);
            }
        }
        
        template = templateRepository.save(template);
        log.info("创建模板成功: templateId={}, name={}", template.getId(), template.getName());
        
        return convertToDTO(template);
    }

    @Override
    @Transactional
    public UUID createWorkflowFromTemplate(UUID templateId, String name, UUID workspaceId, UUID userId) {
        // 获取模板
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        
        // 创建工作流
        Workflow workflow = new Workflow();
        workflow.setName(name != null ? name : template.getName() + " (副本)");
        workflow.setNameEn(generateNameEn(name != null ? name : template.getName()));
        workflow.setDescription(template.getDescription());
        workflow.setDefinition(template.getDefinition());
        workflow.setNodeCount(template.getNodeCount());
        workflow.setStatus("draft");
        workflow.setWorkspaceId(workspaceId != null ? workspaceId : UUID.randomUUID());
        workflow.setCreatedBy(userId);
        workflow.setUpdatedBy(userId);
        
        workflow = workflowRepository.save(workflow);
        
        // 增加模板使用次数
        template.setUseCount(template.getUseCount() + 1);
        templateRepository.save(template);
        
        log.info("从模板创建工作流成功: templateId={}, workflowId={}", templateId, workflow.getId());
        
        return workflow.getId();
    }

    @Override
    @Transactional
    public WorkflowTemplateDTO createTemplateFromWorkflow(UUID workflowId, String name, String description,
            String category, String[] tags, Boolean isPublic, UUID userId, String userName) {
        
        // 获取工作流
        Workflow workflow = workflowRepository.findById(workflowId)
                .orElseThrow(() -> new BusinessException("工作流不存在: " + workflowId));
        
        if (workflow.getDefinition() == null || workflow.getDefinition().isEmpty()) {
            throw new BusinessException("工作流定义为空，无法创建模板");
        }
        
        // 创建模板
        WorkflowTemplate template = new WorkflowTemplate();
        template.setName(name);
        template.setDescription(description);
        template.setCategory(category != null ? category : "custom");
        template.setTags(tags);
        template.setDefinition(workflow.getDefinition());
        template.setNodeCount(workflow.getNodeCount());
        template.setIsPublic(isPublic != null ? isPublic : false);
        template.setCreatedBy(userId);
        template.setCreatedByName(userName);
        template.setStatus("published");
        
        template = templateRepository.save(template);
        
        log.info("从工作流创建模板成功: workflowId={}, templateId={}", workflowId, template.getId());
        
        return convertToDTO(template);
    }

    @Override
    @Transactional
    public WorkflowTemplateDTO updateTemplate(UUID templateId, String name, String description,
            String category, String[] tags, Boolean isPublic) {
        
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        
        if (name != null) template.setName(name);
        if (description != null) template.setDescription(description);
        if (category != null) template.setCategory(category);
        if (tags != null) template.setTags(tags);
        if (isPublic != null) template.setIsPublic(isPublic);
        
        template = templateRepository.save(template);
        
        return convertToDTO(template);
    }

    @Override
    @Transactional
    public void deleteTemplate(UUID templateId) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        
        templateRepository.delete(template);
        log.info("删除模板成功: templateId={}", templateId);
    }

    @Override
    @Transactional
    public void incrementUseCount(UUID templateId) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        template.setUseCount(template.getUseCount() + 1);
        templateRepository.save(template);
    }

    @Override
    @Transactional
    public void likeTemplate(UUID templateId) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        template.setLikeCount(template.getLikeCount() + 1);
        templateRepository.save(template);
    }

    @Override
    public List<String> getAllCategories() {
        return templateRepository.findAllCategories();
    }

    @Override
    public Page<WorkflowTemplateDTO> getUserTemplates(UUID userId, Pageable pageable) {
        Page<WorkflowTemplate> templates = templateRepository.findByCreatedBy(userId, pageable);
        return templates.map(this::convertToDTO);
    }

    @Override
    public List<WorkflowTemplateDTO> getFaultTemplates(UUID workspaceId, String faultType, String severity) {
        List<WorkflowTemplate> templates;
        if (faultType != null && !faultType.isBlank() && severity != null && !severity.isBlank()) {
            templates = templateRepository.findByWorkspaceIdAndFaultTypeAndSeverityAndEnabledTrue(
                    workspaceId, faultType, severity);
        } else if (faultType != null && !faultType.isBlank()) {
            templates = templateRepository.findByWorkspaceIdAndFaultTypeAndEnabledTrue(
                    workspaceId, faultType);
        } else {
            templates = templateRepository.findByWorkspaceIdAndEnabledTrue(workspaceId);
        }
        return templates.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WorkflowTemplateDTO createFaultTemplate(WorkflowTemplateDTO dto, UUID workspaceId,
            UUID userId, String userName) {
        WorkflowTemplate template = new WorkflowTemplate();
        template.setName(dto.getName());
        template.setDescription(dto.getDescription());
        template.setIcon(dto.getIcon());
        template.setCategory(dto.getCategory() != null ? dto.getCategory() : "fault");
        template.setTags(dto.getTags());
        template.setIsPublic(dto.getIsPublic() != null ? dto.getIsPublic() : false);
        template.setCreatedBy(userId);
        template.setCreatedByName(userName);
        template.setStatus("published");
        template.setWorkspaceId(workspaceId);
        template.setFaultType(dto.getFaultType());
        template.setSeverity(dto.getSeverity());
        template.setAutoTrigger(dto.getAutoTrigger() != null ? dto.getAutoTrigger() : false);
        template.setVersion(1);
        template.setEnabled(true);

        if (dto.getDefinition() != null) {
            try {
                String definitionJson = objectMapper.writeValueAsString(dto.getDefinition());
                template.setDefinition(definitionJson);
                if (dto.getDefinition().getNodes() != null) {
                    template.setNodeCount(dto.getDefinition().getNodes().size());
                }
            } catch (JsonProcessingException e) {
                log.error("序列化故障模板定义失败", e);
            }
        }

        template = templateRepository.save(template);
        log.info("创建故障工作流模板成功: templateId={}, name={}", template.getId(), template.getName());
        return convertToDTO(template);
    }

    @Override
    @Transactional
    public WorkflowTemplateDTO updateFaultTemplate(UUID templateId, WorkflowTemplateDTO dto) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));

        if (dto.getName() != null) template.setName(dto.getName());
        if (dto.getDescription() != null) template.setDescription(dto.getDescription());
        if (dto.getIcon() != null) template.setIcon(dto.getIcon());
        if (dto.getCategory() != null) template.setCategory(dto.getCategory());
        if (dto.getTags() != null) template.setTags(dto.getTags());
        if (dto.getIsPublic() != null) template.setIsPublic(dto.getIsPublic());
        if (dto.getFaultType() != null) template.setFaultType(dto.getFaultType());
        if (dto.getSeverity() != null) template.setSeverity(dto.getSeverity());
        if (dto.getAutoTrigger() != null) template.setAutoTrigger(dto.getAutoTrigger());
        if (dto.getDefinition() != null) {
            try {
                String definitionJson = objectMapper.writeValueAsString(dto.getDefinition());
                template.setDefinition(definitionJson);
                if (dto.getDefinition().getNodes() != null) {
                    template.setNodeCount(dto.getDefinition().getNodes().size());
                }
            } catch (JsonProcessingException e) {
                log.error("序列化故障模板定义失败", e);
            }
        }

        // version 自动 +1
        template.setVersion(template.getVersion() == null ? 1 : template.getVersion() + 1);

        template = templateRepository.save(template);
        log.info("更新故障工作流模板成功: templateId={}, version={}", template.getId(), template.getVersion());
        return convertToDTO(template);
    }

    @Override
    @Transactional
    public void disableTemplate(UUID templateId) {
        WorkflowTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("模板不存在: " + templateId));
        template.setEnabled(false);
        templateRepository.save(template);
        log.info("软删除模板成功: templateId={}", templateId);
    }

    /**
     * 转换为 DTO
     */
    private WorkflowTemplateDTO convertToDTO(WorkflowTemplate template) {
        return WorkflowTemplateDTO.builder()
                .id(template.getId())
                .name(template.getName())
                .description(template.getDescription())
                .icon(template.getIcon())
                .category(template.getCategory())
                .tags(template.getTags())
                .nodeCount(template.getNodeCount())
                .isPublic(template.getIsPublic())
                .createdBy(template.getCreatedBy())
                .createdByName(template.getCreatedByName())
                .useCount(template.getUseCount())
                .likeCount(template.getLikeCount())
                .sortOrder(template.getSortOrder())
                .status(template.getStatus())
                .metadata(template.getMetadata())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .faultType(template.getFaultType())
                .severity(template.getSeverity())
                .autoTrigger(template.getAutoTrigger())
                .version(template.getVersion())
                .enabled(template.getEnabled())
                .workspaceId(template.getWorkspaceId())
                .definition(parseDefinition(template.getDefinition()))
                .build();
    }

    /**
     * 解析 definition JSON 字符串为 WorkflowDefinition 对象，失败返回 null
     */
    private WorkflowDefinition parseDefinition(String definitionJson) {
        if (definitionJson == null || definitionJson.isBlank()) return null;
        try {
            return objectMapper.readValue(definitionJson, WorkflowDefinition.class);
        } catch (Exception e) {
            log.warn("解析模板 definition 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 生成英文名称
     */
    private String generateNameEn(String name) {
        if (name == null) return "workflow-" + System.currentTimeMillis();
        String nameEn = name.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-");
        return nameEn + "-" + System.currentTimeMillis();
    }
}

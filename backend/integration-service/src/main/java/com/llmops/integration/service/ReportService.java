package com.llmops.integration.service;

import com.llmops.integration.dto.ReportDTO;
import com.llmops.integration.entity.ReportInstanceEntity;
import com.llmops.integration.entity.ReportScheduleEntity;
import com.llmops.integration.entity.ReportTemplateEntity;
import com.llmops.integration.repository.ReportInstanceRepository;
import com.llmops.integration.repository.ReportScheduleRepository;
import com.llmops.integration.repository.ReportTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 报表引擎服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportTemplateRepository templateRepository;
    private final ReportInstanceRepository instanceRepository;
    private final ReportScheduleRepository scheduleRepository;
    private final DataSourceResolver dataSourceResolver;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 模板管理 ====================

    @Transactional
    public ReportDTO.TemplateDetail createTemplate(UUID workspaceId, ReportDTO.CreateTemplateRequest request) {
        // Check unique template code
        templateRepository.findByTemplateCode(request.getTemplateCode()).ifPresent(t -> {
            throw new IllegalArgumentException("Template code already exists: " + request.getTemplateCode());
        });

        ReportTemplateEntity entity = ReportTemplateEntity.builder()
                .workspaceId(workspaceId)
                .name(request.getName())
                .templateCode(request.getTemplateCode())
                .category(request.getCategory())
                .description(request.getDescription())
                .dataSource(request.getDataSource())
                .parametersSchema(request.getParametersSchema())
                .layoutConfig(request.getLayoutConfig())
                .format(request.getFormat() != null ? request.getFormat() : "PDF")
                .isSystem(false)
                .build();
        entity = templateRepository.save(entity);
        return toTemplateDetail(entity);
    }

    public List<ReportDTO.TemplateSummary> getTemplates(UUID workspaceId, String category) {
        List<ReportTemplateEntity> templates = category != null
                ? templateRepository.findByWorkspaceIdAndCategoryOrderByCreatedAtDesc(workspaceId, category)
                : templateRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        return templates.stream().map(this::toTemplateSummary).collect(Collectors.toList());
    }

    public ReportDTO.TemplateDetail getTemplateDetail(UUID workspaceId, UUID templateId) {
        ReportTemplateEntity entity = findTemplateOrFail(templateId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Template does not belong to this workspace");
        }
        return toTemplateDetail(entity);
    }

    @Transactional
    public ReportDTO.TemplateDetail updateTemplate(UUID workspaceId, UUID templateId, ReportDTO.UpdateTemplateRequest request) {
        ReportTemplateEntity entity = findTemplateOrFail(templateId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Template does not belong to this workspace");
        }
        if (entity.getIsSystem()) {
            throw new IllegalArgumentException("System template cannot be modified");
        }
        if (request.getName() != null) entity.setName(request.getName());
        if (request.getCategory() != null) entity.setCategory(request.getCategory());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getDataSource() != null) entity.setDataSource(request.getDataSource());
        if (request.getParametersSchema() != null) entity.setParametersSchema(request.getParametersSchema());
        if (request.getLayoutConfig() != null) entity.setLayoutConfig(request.getLayoutConfig());
        if (request.getFormat() != null) entity.setFormat(request.getFormat());
        entity = templateRepository.save(entity);
        return toTemplateDetail(entity);
    }

    @Transactional
    public void deleteTemplate(UUID workspaceId, UUID templateId) {
        ReportTemplateEntity entity = findTemplateOrFail(templateId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Template does not belong to this workspace");
        }
        if (entity.getIsSystem()) {
            throw new IllegalArgumentException("System template cannot be deleted");
        }
        // Check no active schedules
        List<ReportScheduleEntity> schedules = scheduleRepository.findByTemplateIdOrderByCreatedAtDesc(templateId);
        if (!schedules.isEmpty()) {
            throw new IllegalArgumentException("Cannot delete template with active schedules");
        }
        templateRepository.delete(entity);
    }

    // ==================== 报表生成 ====================

    @Transactional
    public ReportDTO.InstanceDetail generateReport(UUID workspaceId, UUID userId, String userName,
                                                    ReportDTO.GenerateReportRequest request) {
        ReportTemplateEntity template = findTemplateOrFail(request.getTemplateId());
        if (!template.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Template does not belong to this workspace");
        }

        String format = request.getFormat() != null ? request.getFormat() : template.getFormat();
        String title = request.getTitle() != null ? request.getTitle()
                : template.getName() + " - " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));

        // Create instance in GENERATING status
        ReportInstanceEntity instance = ReportInstanceEntity.builder()
                .workspaceId(workspaceId)
                .templateId(template.getId())
                .title(title)
                .parameters(request.getParameters())
                .status("GENERATING")
                .format(format)
                .generatedBy(userId)
                .generatedByName(userName)
                .build();
        instance = instanceRepository.save(instance);

        // Resolve data source and generate report (wrapped to prevent transaction pollution)
        try {
            long startTime = System.currentTimeMillis();
            Map<String, Object> queryParams = new HashMap<>();
            if (request.getParameters() != null) {
                queryParams.putAll(request.getParameters());
            }
            queryParams.put("workspaceId", workspaceId);

            List<Map<String, Object>> data = dataSourceResolver.resolve(template.getDataSource(), queryParams);

            // Generate report file (simplified - in production would use openhtmltopdf / Apache POI)
            String fileUrl = generateReportFile(template, data, format, title);
            long elapsed = System.currentTimeMillis() - startTime;

            instance.setStatus("COMPLETED");
            instance.setFileUrl(fileUrl);
            instance.setFileSize((long) fileUrl.length()); // Placeholder
            instance.setGenerationTimeMs((int) elapsed);
            instance = instanceRepository.save(instance);

            log.info("Report generated successfully: {} ({}ms, {} rows)", title, elapsed, data.size());
        } catch (Exception e) {
            log.error("Report generation failed: {}", title, e);
            // Save failure in a separate call to avoid transaction abort issues
            try {
                instance.setStatus("FAILED");
                instance.setErrorMessage(truncate(e.getMessage(), 500));
                instance = instanceRepository.save(instance);
            } catch (Exception ex) {
                log.error("Failed to update report instance status: {}", ex.getMessage());
            }
        }

        return toInstanceDetail(instance);
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() > maxLen ? s.substring(0, maxLen) : s;
    }

    public List<ReportDTO.InstanceSummary> getInstances(UUID workspaceId, UUID templateId, String status) {
        List<ReportInstanceEntity> instances;
        if (templateId != null) {
            instances = instanceRepository.findByWorkspaceIdAndTemplateIdOrderByCreatedAtDesc(workspaceId, templateId);
        } else if (status != null) {
            instances = instanceRepository.findByWorkspaceIdAndStatusOrderByCreatedAtDesc(workspaceId, status);
        } else {
            instances = instanceRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        }
        // Batch load template names to avoid N+1
        Map<UUID, String> templateNames = batchLoadTemplateNames(instances);
        return instances.stream().map(e -> toInstanceSummary(e, templateNames)).collect(Collectors.toList());
    }

    public ReportDTO.InstanceDetail getInstanceDetail(UUID workspaceId, UUID instanceId) {
        ReportInstanceEntity entity = findInstanceOrFail(instanceId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Report instance does not belong to this workspace");
        }
        return toInstanceDetail(entity);
    }

    @Transactional
    public void deleteInstance(UUID workspaceId, UUID instanceId) {
        ReportInstanceEntity entity = findInstanceOrFail(instanceId);
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Report instance does not belong to this workspace");
        }
        instanceRepository.delete(entity);
    }

    // ==================== 调度管理 ====================

    @Transactional
    public ReportDTO.ScheduleSummary createSchedule(UUID workspaceId, ReportDTO.CreateScheduleRequest request) {
        ReportTemplateEntity template = findTemplateOrFail(request.getTemplateId());
        if (!template.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Template does not belong to this workspace");
        }

        ReportScheduleEntity entity = ReportScheduleEntity.builder()
                .workspaceId(workspaceId)
                .templateId(request.getTemplateId())
                .name(request.getName())
                .cronExpression(request.getCronExpression())
                .parameters(request.getParameters())
                .recipients(request.getRecipients())
                .format(request.getFormat() != null ? request.getFormat() : template.getFormat())
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .build();
        entity = scheduleRepository.save(entity);
        return toScheduleSummary(entity, template.getName());
    }

    public List<ReportDTO.ScheduleSummary> getSchedules(UUID workspaceId) {
        List<ReportScheduleEntity> schedules = scheduleRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId);
        Map<UUID, String> templateNames = batchLoadTemplateNamesForSchedules(schedules);
        return schedules.stream().map(s -> {
            String templateName = templateNames.getOrDefault(s.getTemplateId(),
                    templateRepository.findById(s.getTemplateId()).map(ReportTemplateEntity::getName).orElse("Unknown"));
            return toScheduleSummary(s, templateName);
        }).collect(Collectors.toList());
    }

    @Transactional
    public ReportDTO.ScheduleSummary updateSchedule(UUID workspaceId, UUID scheduleId,
                                                     ReportDTO.UpdateScheduleRequest request) {
        ReportScheduleEntity entity = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleId));
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Schedule does not belong to this workspace");
        }
        if (request.getName() != null) entity.setName(request.getName());
        if (request.getCronExpression() != null) entity.setCronExpression(request.getCronExpression());
        if (request.getParameters() != null) entity.setParameters(request.getParameters());
        if (request.getRecipients() != null) entity.setRecipients(request.getRecipients());
        if (request.getFormat() != null) entity.setFormat(request.getFormat());
        if (request.getEnabled() != null) entity.setEnabled(request.getEnabled());
        entity = scheduleRepository.save(entity);

        String templateName = templateRepository.findById(entity.getTemplateId())
                .map(ReportTemplateEntity::getName).orElse("Unknown");
        return toScheduleSummary(entity, templateName);
    }

    @Transactional
    public void deleteSchedule(UUID workspaceId, UUID scheduleId) {
        ReportScheduleEntity entity = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new IllegalArgumentException("Schedule not found: " + scheduleId));
        if (!entity.getWorkspaceId().equals(workspaceId)) {
            throw new IllegalArgumentException("Schedule does not belong to this workspace");
        }
        scheduleRepository.delete(entity);
    }

    // ==================== Private Helpers ====================

    private Map<UUID, String> batchLoadTemplateNames(List<ReportInstanceEntity> instances) {
        Set<UUID> templateIds = instances.stream()
                .map(ReportInstanceEntity::getTemplateId).collect(Collectors.toSet());
        if (templateIds.isEmpty()) return Collections.emptyMap();
        return templateRepository.findAllById(templateIds).stream()
                .collect(Collectors.toMap(ReportTemplateEntity::getId, ReportTemplateEntity::getName));
    }

    private Map<UUID, String> batchLoadTemplateNamesForSchedules(List<ReportScheduleEntity> schedules) {
        Set<UUID> templateIds = schedules.stream()
                .map(ReportScheduleEntity::getTemplateId).collect(Collectors.toSet());
        if (templateIds.isEmpty()) return Collections.emptyMap();
        return templateRepository.findAllById(templateIds).stream()
                .collect(Collectors.toMap(ReportTemplateEntity::getId, ReportTemplateEntity::getName));
    }

    private ReportTemplateEntity findTemplateOrFail(UUID templateId) {
        return templateRepository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Template not found: " + templateId));
    }

    private ReportInstanceEntity findInstanceOrFail(UUID instanceId) {
        return instanceRepository.findById(instanceId)
                .orElseThrow(() -> new IllegalArgumentException("Report instance not found: " + instanceId));
    }

    private String generateReportFile(ReportTemplateEntity template, List<Map<String, Object>> data,
                                       String format, String title) {
        // Simplified report generation - in production, use openhtmltopdf for PDF, Apache POI for XLSX
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        return "/reports/" + template.getTemplateCode() + "/" + timestamp + "." + format.toLowerCase();
    }

    private ReportDTO.TemplateSummary toTemplateSummary(ReportTemplateEntity e) {
        return ReportDTO.TemplateSummary.builder()
                .id(e.getId())
                .name(e.getName())
                .templateCode(e.getTemplateCode())
                .category(e.getCategory())
                .description(e.getDescription())
                .dataSource(e.getDataSource())
                .format(e.getFormat())
                .isSystem(e.getIsSystem())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private ReportDTO.TemplateDetail toTemplateDetail(ReportTemplateEntity e) {
        return ReportDTO.TemplateDetail.builder()
                .id(e.getId())
                .name(e.getName())
                .templateCode(e.getTemplateCode())
                .category(e.getCategory())
                .description(e.getDescription())
                .dataSource(e.getDataSource())
                .parametersSchema(e.getParametersSchema())
                .layoutConfig(e.getLayoutConfig())
                .format(e.getFormat())
                .isSystem(e.getIsSystem())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .updatedAt(e.getUpdatedAt() != null ? e.getUpdatedAt().format(FMT) : null)
                .build();
    }

    private ReportDTO.InstanceSummary toInstanceSummary(ReportInstanceEntity e, Map<UUID, String> templateNames) {
        return ReportDTO.InstanceSummary.builder()
                .id(e.getId())
                .templateId(e.getTemplateId())
                .templateName(templateNames.getOrDefault(e.getTemplateId(), "Unknown"))
                .title(e.getTitle())
                .status(e.getStatus())
                .format(e.getFormat())
                .fileUrl(e.getFileUrl())
                .fileSize(e.getFileSize())
                .generatedByName(e.getGeneratedByName())
                .generationTimeMs(e.getGenerationTimeMs())
                .errorMessage(e.getErrorMessage())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private ReportDTO.InstanceDetail toInstanceDetail(ReportInstanceEntity e) {
        String templateName = templateRepository.findById(e.getTemplateId())
                .map(ReportTemplateEntity::getName).orElse("Unknown");
        return ReportDTO.InstanceDetail.builder()
                .id(e.getId())
                .templateId(e.getTemplateId())
                .templateName(templateName)
                .title(e.getTitle())
                .parameters(e.getParameters())
                .status(e.getStatus())
                .format(e.getFormat())
                .fileUrl(e.getFileUrl())
                .fileSize(e.getFileSize())
                .generatedByName(e.getGeneratedByName())
                .generationTimeMs(e.getGenerationTimeMs())
                .errorMessage(e.getErrorMessage())
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }

    private ReportDTO.ScheduleSummary toScheduleSummary(ReportScheduleEntity e, String templateName) {
        return ReportDTO.ScheduleSummary.builder()
                .id(e.getId())
                .templateId(e.getTemplateId())
                .templateName(templateName)
                .name(e.getName())
                .cronExpression(e.getCronExpression())
                .format(e.getFormat())
                .enabled(e.getEnabled())
                .lastRunAt(e.getLastRunAt() != null ? e.getLastRunAt().format(FMT) : null)
                .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : null)
                .build();
    }
}

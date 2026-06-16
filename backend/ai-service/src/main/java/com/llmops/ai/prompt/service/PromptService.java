package com.llmops.ai.prompt.service;

import com.llmops.ai.prompt.dto.*;
import com.llmops.ai.prompt.entity.PromptTemplate;
import com.llmops.ai.prompt.entity.PromptVersion;
import com.llmops.ai.prompt.repository.PromptTemplateRepository;
import com.llmops.ai.prompt.repository.PromptVersionRepository;
import com.llmops.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Prompt管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromptService {

    private final PromptTemplateRepository templateRepository;
    private final PromptVersionRepository versionRepository;

    /**
     * 创建Prompt模板
     */
    @Transactional
    public PromptTemplateDTO createPrompt(CreatePromptRequest request, UUID workspaceId, UUID userId) {
        // 检查key是否已存在
        if (templateRepository.existsByWorkspaceIdAndPromptKey(workspaceId, request.getPromptKey())) {
            throw new BusinessException("Prompt key已存在: " + request.getPromptKey());
        }

        // 创建模板
        PromptTemplate template = new PromptTemplate();
        template.setWorkspaceId(workspaceId);
        template.setAppId(request.getAppId());
        template.setPromptKey(request.getPromptKey());
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setCategory(request.getCategory());
        template.setTags(request.getTags());
        template.setStatus("active");
        template.setCurrentVersion("1.0.0");
        template.setCreatedBy(userId.toString());

        template = templateRepository.save(template);

        // 创建初始版本
        PromptVersion version = new PromptVersion();
        version.setTemplateId(template.getId());
        version.setVersion("1.0.0");
        version.setContent(request.getContent());
        version.setSystemPrompt(request.getSystemPrompt());
        version.setVariables(request.getVariables());
        version.setFewShotExamples(request.getFewShotExamples());
        version.setModelConfig(request.getModelConfig());
        version.setChangeLog(request.getChangeLog());
        version.setStatus("active");
        version.setIsDefault(true);
        version.setTrafficPercentage(100);
        version.setCreatedBy(userId.toString());

        versionRepository.save(version);

        log.info("Created prompt template: {} with version 1.0.0", template.getId());

        return convertToTemplateDTO(template);
    }

    /**
     * 获取Prompt列表
     */
    public Page<PromptTemplateDTO> listPrompts(UUID workspaceId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<PromptTemplate> templates = templateRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId, pageable);

        List<PromptTemplateDTO> dtos = templates.getContent().stream()
                .map(this::convertToTemplateDTO)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, templates.getTotalElements());
    }

    /**
     * 获取Prompt详情
     */
    public PromptTemplateDTO getPrompt(UUID templateId) {
        PromptTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("Prompt模板不存在"));
        return convertToTemplateDTO(template);
    }

    /**
     * 创建新版本
     */
    @Transactional
    public PromptVersionDTO createVersion(UUID templateId, CreateVersionRequest request, UUID userId) {
        PromptTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("Prompt模板不存在"));

        // 生成新版本号
        String newVersion = versionRepository.getNextVersion(templateId);

        // 创建新版本
        PromptVersion version = new PromptVersion();
        version.setTemplateId(templateId);
        version.setVersion(newVersion);
        version.setContent(request.getContent());
        version.setSystemPrompt(request.getSystemPrompt());
        version.setVariables(request.getVariables());
        version.setFewShotExamples(request.getFewShotExamples());
        version.setModelConfig(request.getModelConfig());
        version.setChangeLog(request.getChangeLog());
        version.setStatus("active");
        version.setIsDefault(request.getSetAsDefault() != null ? request.getSetAsDefault() : false);
        version.setTrafficPercentage(0); // 新版本初始流量为0
        version.setCreatedBy(userId.toString());

        version = versionRepository.save(version);

        // 如果设置为默认版本，更新其他版本
        if (Boolean.TRUE.equals(request.getSetAsDefault())) {
            versionRepository.clearDefaultVersion(templateId);
            versionRepository.setDefaultVersion(version.getId());
            templateRepository.updateCurrentVersion(templateId, newVersion);
        }

        log.info("Created new version {} for template: {}", newVersion, templateId);

        return convertToVersionDTO(version);
    }

    /**
     * 获取所有版本
     */
    public List<PromptVersionDTO> getVersions(UUID templateId) {
        // 检查模板是否存在
        if (!templateRepository.existsById(templateId)) {
            throw new BusinessException("Prompt模板不存在");
        }

        List<PromptVersion> versions = versionRepository.findByTemplateIdOrderByCreatedAtDesc(templateId);
        return versions.stream()
                .map(this::convertToVersionDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取指定版本
     */
    public PromptVersionDTO getVersion(UUID templateId, String version) {
        PromptVersion promptVersion = versionRepository.findByTemplateIdAndVersion(templateId, version)
                .orElseThrow(() -> new BusinessException("版本不存在"));
        return convertToVersionDTO(promptVersion);
    }

    /**
     * 设置默认版本
     */
    @Transactional
    public void setDefaultVersion(UUID templateId, String version) {
        PromptTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("Prompt模板不存在"));

        PromptVersion promptVersion = versionRepository.findByTemplateIdAndVersion(templateId, version)
                .orElseThrow(() -> new BusinessException("版本不存在"));

        // 清除所有默认版本
        versionRepository.clearDefaultVersion(templateId);

        // 设置新的默认版本
        versionRepository.setDefaultVersion(promptVersion.getId());

        // 更新模板当前版本
        templateRepository.updateCurrentVersion(templateId, version);

        log.info("Set default version {} for template: {}", version, templateId);
    }

    /**
     * 对比两个版本
     */
    public PromptDiffDTO compareVersions(UUID templateId, String v1, String v2) {
        PromptVersion version1 = versionRepository.findByTemplateIdAndVersion(templateId, v1)
                .orElseThrow(() -> new BusinessException("版本 " + v1 + " 不存在"));
        PromptVersion version2 = versionRepository.findByTemplateIdAndVersion(templateId, v2)
                .orElseThrow(() -> new BusinessException("版本 " + v2 + " 不存在"));

        return PromptDiffDTO.builder()
                .version1(v1)
                .version2(v2)
                .content1(version1.getContent())
                .content2(version2.getContent())
                .contentDiff(calculateDiff(version1.getContent(), version2.getContent()))
                .systemPrompt1(version1.getSystemPrompt())
                .systemPrompt2(version2.getSystemPrompt())
                .systemPromptDiff(calculateDiff(version1.getSystemPrompt(), version2.getSystemPrompt()))
                .build();
    }

    /**
     * 渲染Prompt
     */
    public RenderPromptResponse renderPrompt(RenderPromptRequest request) {
        try {
            // 获取模板
            PromptTemplate template = templateRepository.findById(request.getTemplateId())
                    .orElseThrow(() -> new BusinessException("Prompt模板不存在"));

            // 获取版本
            PromptVersion version;
            if (request.getVersion() != null && !request.getVersion().isEmpty()) {
                version = versionRepository.findByTemplateIdAndVersion(request.getTemplateId(), request.getVersion())
                        .orElseThrow(() -> new BusinessException("版本不存在"));
            } else {
                version = versionRepository.findByTemplateIdAndIsDefaultTrue(request.getTemplateId())
                        .orElseThrow(() -> new BusinessException("没有默认版本"));
            }

            // 渲染内容
            String renderedContent = renderTemplate(version.getContent(), request.getVariables());
            String renderedSystemPrompt = null;
            if (request.getIncludeSystemPrompt() != null && request.getIncludeSystemPrompt() && version.getSystemPrompt() != null) {
                renderedSystemPrompt = renderTemplate(version.getSystemPrompt(), request.getVariables());
            }

            return RenderPromptResponse.builder()
                    .templateId(template.getId())
                    .templateName(template.getName())
                    .version(version.getVersion())
                    .renderedContent(renderedContent)
                    .systemPrompt(renderedSystemPrompt)
                    .modelConfig(version.getModelConfig())
                    .usedVariables(request.getVariables())
                    .success(true)
                    .build();

        } catch (BusinessException e) {
            return RenderPromptResponse.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        } catch (Exception e) {
            log.error("Render prompt failed", e);
            return RenderPromptResponse.builder()
                    .success(false)
                    .errorMessage("渲染失败: " + e.getMessage())
                    .build();
        }
    }

    /**
     * 更新流量分配（A/B测试）
     */
    @Transactional
    public void updateTrafficAllocation(UUID templateId, Map<String, Integer> versionPercentages) {
        // 检查模板是否存在
        PromptTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new BusinessException("Prompt模板不存在"));

        // 验证总和为100
        int total = versionPercentages.values().stream().mapToInt(Integer::intValue).sum();
        if (total != 100) {
            throw new BusinessException("流量分配总和必须等于100%");
        }

        // 更新各版本流量
        for (Map.Entry<String, Integer> entry : versionPercentages.entrySet()) {
            String version = entry.getKey();
            Integer percentage = entry.getValue();

            PromptVersion promptVersion = versionRepository.findByTemplateIdAndVersion(templateId, version)
                    .orElseThrow(() -> new BusinessException("版本 " + version + " 不存在"));

            versionRepository.updateTrafficPercentage(promptVersion.getId(), percentage);
        }

        log.info("Updated traffic allocation for template: {}", templateId);
    }

    /**
     * 根据流量分配获取版本（用于A/B测试）
     */
    public PromptVersionDTO getVersionByTraffic(UUID templateId) {
        List<PromptVersion> versions = versionRepository.findByTemplateIdAndStatus(templateId, "active");

        if (versions.isEmpty()) {
            throw new BusinessException("没有可用的版本");
        }

        // 如果没有多个版本有流量分配，返回默认版本
        long versionsWithTraffic = versions.stream()
                .filter(v -> v.getTrafficPercentage() != null && v.getTrafficPercentage() > 0)
                .count();

        if (versionsWithTraffic <= 1) {
            return versions.stream()
                    .filter(v -> Boolean.TRUE.equals(v.getIsDefault()))
                    .findFirst()
                    .map(this::convertToVersionDTO)
                    .orElseGet(() -> convertToVersionDTO(versions.get(0)));
        }

        // 根据流量比例随机选择
        int random = new Random().nextInt(100);
        int cumulative = 0;

        for (PromptVersion version : versions) {
            int percentage = version.getTrafficPercentage() != null ? version.getTrafficPercentage() : 0;
            cumulative += percentage;
            if (random < cumulative) {
                return convertToVersionDTO(version);
            }
        }

        // 兜底返回最后一个
        return convertToVersionDTO(versions.get(versions.size() - 1));
    }

    // ==================== 私有方法 ====================

    private PromptTemplateDTO convertToTemplateDTO(PromptTemplate template) {
        Integer versionCount = versionRepository.countByTemplateId(template.getId()).intValue();

        return PromptTemplateDTO.builder()
                .id(template.getId())
                .workspaceId(template.getWorkspaceId())
                .appId(template.getAppId())
                .promptKey(template.getPromptKey())
                .name(template.getName())
                .description(template.getDescription())
                .currentVersion(template.getCurrentVersion())
                .status(template.getStatus())
                .tags(template.getTags())
                .category(template.getCategory())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .versionCount(versionCount)
                .build();
    }

    private PromptVersionDTO convertToVersionDTO(PromptVersion version) {
        return PromptVersionDTO.builder()
                .id(version.getId())
                .templateId(version.getTemplateId())
                .version(version.getVersion())
                .content(version.getContent())
                .systemPrompt(version.getSystemPrompt())
                .variables(version.getVariables())
                .fewShotExamples(version.getFewShotExamples())
                .modelConfig(version.getModelConfig())
                .status(version.getStatus())
                .isDefault(version.getIsDefault())
                .trafficPercentage(version.getTrafficPercentage())
                .changeLog(version.getChangeLog())
                .metrics(version.getMetrics())
                .createdAt(version.getCreatedAt())
                .build();
    }

    /**
     * 渲染模板（替换变量）
     */
    private String renderTemplate(String template, Map<String, Object> variables) {
        if (template == null || variables == null) {
            return template;
        }

        String result = template;
        Pattern pattern = Pattern.compile("\\{\\{(\\w+)\\}\\}");
        Matcher matcher = pattern.matcher(result);

        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String varName = matcher.group(1);
            Object varValue = variables.get(varName);
            if (varValue != null) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(varValue.toString()));
            }
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    /**
     * 计算文本差异
     */
    private List<PromptDiffDTO.DiffLine> calculateDiff(String text1, String text2) {
        List<PromptDiffDTO.DiffLine> diff = new ArrayList<>();

        if (text1 == null) text1 = "";
        if (text2 == null) text2 = "";

        String[] lines1 = text1.split("\\n");
        String[] lines2 = text2.split("\\n");

        int i = 0, j = 0;
        int lineNum1 = 1, lineNum2 = 1;

        while (i < lines1.length || j < lines2.length) {
            if (i < lines1.length && j < lines2.length && lines1[i].equals(lines2[j])) {
                // 相同的行
                diff.add(PromptDiffDTO.DiffLine.builder()
                        .type("unchanged")
                        .content(lines1[i])
                        .lineNumber1(lineNum1++)
                        .lineNumber2(lineNum2++)
                        .build());
                i++;
                j++;
            } else if (i < lines1.length) {
                // 删除的行
                diff.add(PromptDiffDTO.DiffLine.builder()
                        .type("removed")
                        .content(lines1[i])
                        .lineNumber1(lineNum1++)
                        .build());
                i++;
            } else if (j < lines2.length) {
                // 新增的行
                diff.add(PromptDiffDTO.DiffLine.builder()
                        .type("added")
                        .content(lines2[j])
                        .lineNumber2(lineNum2++)
                        .build());
                j++;
            }
        }

        return diff;
    }
}

package com.llmops.workflow.service;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.ResultCode;
import com.llmops.workflow.agent.MultiAgentOrchestrator;
import com.llmops.workflow.agent.MultiAgentOrchestrator.AgentConfig;
import com.llmops.workflow.dto.MultiAgentOrchestrationDTO;
import com.llmops.workflow.entity.MultiAgentOrchestration;
import com.llmops.workflow.repository.MultiAgentOrchestrationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 多智能体编排服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentOrchestrationService {

    private final MultiAgentOrchestrationRepository repository;
    private final ChatModel chatModel;

    /**
     * 创建编排
     */
    @Transactional
    public MultiAgentOrchestrationDTO create(MultiAgentOrchestrationDTO dto, String userId) {
        MultiAgentOrchestration entity = new MultiAgentOrchestration();
        entity.setWorkspaceId(dto.getWorkspaceId());
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription());
        entity.setMode(dto.getMode() != null ? dto.getMode() : "sequential");
        entity.setAgents(convertToEntityAgents(dto.getAgents()));
        entity.setLoopConfig(dto.getLoopConfig());
        entity.setSystemPrompt(dto.getSystemPrompt());
        entity.setWelcomeMessage(dto.getWelcomeMessage());
        entity.setStatus("draft");
        entity.setCreatedBy(userId);
        entity.setMetadata(dto.getMetadata());

        entity = repository.save(entity);
        log.info("[Orchestration] 创建编排成功: id={}, name={}", entity.getId(), entity.getName());
        return convertToDTO(entity);
    }

    /**
     * 更新编排
     */
    @Transactional
    public MultiAgentOrchestrationDTO update(UUID id, MultiAgentOrchestrationDTO dto) {
        MultiAgentOrchestration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在"));

        if (!"draft".equals(entity.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只有草稿状态的编排可以编辑");
        }

        if (dto.getName() != null) {
            entity.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            entity.setDescription(dto.getDescription());
        }
        if (dto.getMode() != null) {
            entity.setMode(dto.getMode());
        }
        if (dto.getAgents() != null) {
            entity.setAgents(convertToEntityAgents(dto.getAgents()));
        }
        if (dto.getLoopConfig() != null) {
            entity.setLoopConfig(dto.getLoopConfig());
        }
        if (dto.getSystemPrompt() != null) {
            entity.setSystemPrompt(dto.getSystemPrompt());
        }
        if (dto.getWelcomeMessage() != null) {
            entity.setWelcomeMessage(dto.getWelcomeMessage());
        }

        entity = repository.save(entity);
        log.info("[Orchestration] 更新编排成功: id={}", id);
        return convertToDTO(entity);
    }

    /**
     * 发布编排
     */
    @Transactional
    public MultiAgentOrchestrationDTO publish(UUID id, UUID appId) {
        MultiAgentOrchestration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在"));

        // 生成发布令牌
        String publishToken = generatePublishToken();
        entity.setPublishToken(publishToken);
        entity.setAppId(appId);
        entity.setStatus("published");
        entity.setPublishedAt(LocalDateTime.now());

        entity = repository.save(entity);
        log.info("[Orchestration] 发布编排成功: id={}, publishToken={}", id, publishToken);
        return convertToDTO(entity);
    }

    /**
     * 取消发布
     */
    @Transactional
    public MultiAgentOrchestrationDTO unpublish(UUID id) {
        MultiAgentOrchestration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在"));

        entity.setStatus("draft");
        entity.setPublishedAt(null);
        // 保留 publishToken 以便重新发布

        entity = repository.save(entity);
        log.info("[Orchestration] 取消发布: id={}", id);
        return convertToDTO(entity);
    }

    /**
     * 删除编排
     */
    @Transactional
    public void delete(UUID id) {
        MultiAgentOrchestration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在"));

        if ("published".equals(entity.getStatus())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "已发布的编排不能删除，请先取消发布");
        }

        repository.delete(entity);
        log.info("[Orchestration] 删除编排成功: id={}", id);
    }

    /**
     * 获取编排详情
     */
    public MultiAgentOrchestrationDTO getById(UUID id) {
        MultiAgentOrchestration entity = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在"));
        return convertToDTO(entity);
    }

    /**
     * 按发布令牌获取
     */
    public MultiAgentOrchestrationDTO getByPublishToken(String publishToken) {
        MultiAgentOrchestration entity = repository.findByPublishToken(publishToken)
                .orElseThrow(() -> new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "编排不存在或未发布"));
        return convertToDTO(entity);
    }

    /**
     * 获取工作空间的编排列表
     */
    public Page<MultiAgentOrchestrationDTO> listByWorkspace(UUID workspaceId, Pageable pageable) {
        return repository.findByWorkspaceId(workspaceId, pageable)
                .map(this::convertToDTO);
    }

    /**
     * 获取所有已发布的编排列表
     */
    public List<MultiAgentOrchestrationDTO> listPublished() {
        return repository.findByStatus("published").stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 执行编排
     */
    public String execute(UUID id, String input) {
        MultiAgentOrchestrationDTO orchestration = getById(id);
        return executeInternal(orchestration, input);
    }

    /**
     * 通过发布令牌执行（公开API）
     */
    public String executeByToken(String publishToken, String input) {
        MultiAgentOrchestrationDTO orchestration = getByPublishToken(publishToken);
        return executeInternal(orchestration, input);
    }

    /**
     * 内部执行逻辑
     */
    private String executeInternal(MultiAgentOrchestrationDTO orchestration, String input) {
        MultiAgentOrchestrator orchestrator = new MultiAgentOrchestrator(chatModel, null);
        
        List<AgentConfig> configs = orchestration.getAgents().stream()
                .map(a -> AgentConfig.builder()
                        .name(a.getName())
                        .instruction(a.getInstruction())
                        .build())
                .collect(Collectors.toList());

        try {
            String mode = orchestration.getMode();
            String result;

            switch (mode) {
                case "sequential":
                    result = orchestrator.sequentialExecute(configs, input, UUID.randomUUID().toString()).block();
                    break;
                case "parallel":
                    Map<String, String> parallelResults = orchestrator.parallelExecute(configs, input, UUID.randomUUID().toString()).block();
                    result = parallelResults.entrySet().stream()
                            .map(e -> "【" + e.getKey() + "】\n" + e.getValue())
                            .collect(Collectors.joining("\n\n---\n\n"));
                    break;
                case "routing":
                    // 路由模式需要路由函数
                    MultiAgentOrchestrator.RoutingFunction routingFunction = (query, agents) -> {
                        // 简单实现：选择第一个 Agent
                        return agents.get(0).getName();
                    };
                    result = orchestrator.routingExecute(configs, input, UUID.randomUUID().toString(), routingFunction).block();
                    break;
                case "loop":
                    Map<String, Object> loopConfig = orchestration.getLoopConfig();
                    int maxIterations = loopConfig != null && loopConfig.get("maxIterations") != null 
                            ? ((Number) loopConfig.get("maxIterations")).intValue() : 5;
                    String exitKeyword = loopConfig != null ? (String) loopConfig.get("exitKeyword") : null;
                    
                    MultiAgentOrchestrator.LoopCondition exitCondition = (lastResult, iteration) -> {
                        if (exitKeyword != null && lastResult.contains(exitKeyword)) {
                            return true;
                        }
                        return iteration >= maxIterations;
                    };
                    
                    result = orchestrator.loopExecute(configs.get(0), input, UUID.randomUUID().toString(), exitCondition, maxIterations).block();
                    break;
                default:
                    throw new BusinessException(ResultCode.PARAM_ERROR, "不支持的编排模式: " + mode);
            }

            log.info("[Orchestration] 执行完成: id={}, mode={}, outputLength={}", 
                    orchestration.getId(), mode, result != null ? result.length() : 0);
            return result;

        } catch (Exception e) {
            log.error("[Orchestration] 执行失败: id={}", orchestration.getId(), e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "编排执行失败: " + e.getMessage());
        } finally {
            orchestrator.shutdown();
        }
    }

    // ========== 辅助方法 ==========

    private String generatePublishToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    private List<MultiAgentOrchestration.AgentConfig> convertToEntityAgents(List<MultiAgentOrchestrationDTO.AgentConfigDTO> dtoAgents) {
        if (dtoAgents == null) return null;
        return dtoAgents.stream()
                .map(dto -> {
                    MultiAgentOrchestration.AgentConfig config = new MultiAgentOrchestration.AgentConfig();
                    config.setName(dto.getName());
                    config.setInstruction(dto.getInstruction());
                    config.setTools(dto.getTools());
                    config.setMetadata(dto.getMetadata());
                    return config;
                })
                .collect(Collectors.toList());
    }

    private List<MultiAgentOrchestrationDTO.AgentConfigDTO> convertToDTOAgents(List<MultiAgentOrchestration.AgentConfig> entityAgents) {
        if (entityAgents == null) return null;
        return entityAgents.stream()
                .map(e -> MultiAgentOrchestrationDTO.AgentConfigDTO.builder()
                        .name(e.getName())
                        .instruction(e.getInstruction())
                        .tools(e.getTools())
                        .metadata(e.getMetadata())
                        .build())
                .collect(Collectors.toList());
    }

    private MultiAgentOrchestrationDTO convertToDTO(MultiAgentOrchestration entity) {
        return MultiAgentOrchestrationDTO.builder()
                .id(entity.getId())
                .workspaceId(entity.getWorkspaceId())
                .name(entity.getName())
                .description(entity.getDescription())
                .mode(entity.getMode())
                .agents(convertToDTOAgents(entity.getAgents()))
                .loopConfig(entity.getLoopConfig())
                .systemPrompt(entity.getSystemPrompt())
                .welcomeMessage(entity.getWelcomeMessage())
                .appId(entity.getAppId())
                .publishToken(entity.getPublishToken())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .publishedAt(entity.getPublishedAt())
                .metadata(entity.getMetadata())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

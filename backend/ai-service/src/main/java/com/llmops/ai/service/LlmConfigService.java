package com.llmops.ai.service;

import com.llmops.ai.dto.CreateLlmConfigRequest;
import com.llmops.ai.dto.LlmConfigDTO;
import com.llmops.ai.entity.LlmConfig;
import com.llmops.ai.repository.LlmConfigRepository;
import com.llmops.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * LLM 配置服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmConfigService {

    private final LlmConfigRepository llmConfigRepository;

    // API Key 加密密钥（生产环境应从配置读取）
    private static final String MASK = "********";

    /**
     * 获取工作空间的所有 LLM 配置
     */
    public List<LlmConfigDTO> listConfigs(UUID workspaceId) {
        return llmConfigRepository.findByWorkspaceIdOrderByIsDefaultDescCreatedAtDesc(workspaceId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取工作空间的启用的 LLM 配置
     */
    public List<LlmConfigDTO> listEnabledConfigs(UUID workspaceId) {
        return llmConfigRepository.findByWorkspaceIdAndEnabledTrueOrderByIsDefaultDesc(workspaceId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取 LLM 配置详情
     */
    public LlmConfigDTO getConfig(UUID id) {
        LlmConfig config = llmConfigRepository.findById(id)
                .orElseThrow(() -> new BusinessException("LLM 配置不存在"));
        return convertToDTO(config);
    }

    /**
     * 获取工作空间的默认 LLM 配置
     */
    public LlmConfigDTO getDefaultConfig(UUID workspaceId) {
        return llmConfigRepository.findByWorkspaceIdAndIsDefaultTrue(workspaceId)
                .map(this::convertToDTO)
                .orElse(null);
    }

    /**
     * 创建 LLM 配置
     */
    @Transactional
    public LlmConfigDTO createConfig(UUID workspaceId, CreateLlmConfigRequest request, String userId) {
        log.info("创建 LLM 配置: workspaceId={}, provider={}, userId={}", workspaceId, request.getProvider(), userId);

        // 验证提供商
        validateProvider(request.getProvider());

        // 检查同一提供商是否已配置
        if (llmConfigRepository.findByWorkspaceIdAndProvider(workspaceId, request.getProvider()).isPresent()) {
            throw new BusinessException("该提供商已配置，请修改现有配置");
        }

        LlmConfig config = new LlmConfig();
        config.setWorkspaceId(workspaceId);
        config.setProvider(request.getProvider());
        config.setProviderName(getProviderName(request.getProvider()));
        config.setName(request.getName());
        config.setDescription(request.getDescription());
        config.setApiKey(encryptApiKey(request.getApiKey()));
        config.setBaseUrl(request.getBaseUrl() != null ? request.getBaseUrl() : getDefaultBaseUrl(request.getProvider()));
        config.setDefaultModel(request.getDefaultModel() != null ? request.getDefaultModel() : getDefaultModel(request.getProvider()));
        config.setDefaultEmbeddingModel(request.getDefaultEmbeddingModel());
        config.setExtraConfig(request.getExtraConfig());
        config.setEnabled(request.getEnabled());
        config.setIsDefault(request.getIsDefault());
        config.setCreatedBy(userId);

        // 如果设为默认，清除其他默认标记
        if (Boolean.TRUE.equals(request.getIsDefault())) {
            llmConfigRepository.clearDefaultFlag(workspaceId);
        }

        config = llmConfigRepository.save(config);
        log.info("LLM 配置创建成功: id={}", config.getId());

        return convertToDTO(config);
    }

    /**
     * 更新 LLM 配置
     */
    @Transactional
    public LlmConfigDTO updateConfig(UUID id, CreateLlmConfigRequest request) {
        LlmConfig config = llmConfigRepository.findById(id)
                .orElseThrow(() -> new BusinessException("LLM 配置不存在"));

        if (request.getName() != null) {
            config.setName(request.getName());
        }
        if (request.getDescription() != null) {
            config.setDescription(request.getDescription());
        }
        if (request.getApiKey() != null && !request.getApiKey().isEmpty()) {
            config.setApiKey(encryptApiKey(request.getApiKey()));
        }
        if (request.getBaseUrl() != null) {
            config.setBaseUrl(request.getBaseUrl());
        }
        if (request.getDefaultModel() != null) {
            config.setDefaultModel(request.getDefaultModel());
        }
        if (request.getDefaultEmbeddingModel() != null) {
            config.setDefaultEmbeddingModel(request.getDefaultEmbeddingModel());
        }
        if (request.getExtraConfig() != null) {
            config.setExtraConfig(request.getExtraConfig());
        }
        if (request.getEnabled() != null) {
            config.setEnabled(request.getEnabled());
        }
        if (Boolean.TRUE.equals(request.getIsDefault()) && !Boolean.TRUE.equals(config.getIsDefault())) {
            llmConfigRepository.clearDefaultFlag(config.getWorkspaceId());
            config.setIsDefault(true);
        }

        config = llmConfigRepository.save(config);
        log.info("LLM 配置更新成功: id={}", config.getId());

        return convertToDTO(config);
    }

    /**
     * 删除 LLM 配置
     */
    @Transactional
    public void deleteConfig(UUID id) {
        LlmConfig config = llmConfigRepository.findById(id)
                .orElseThrow(() -> new BusinessException("LLM 配置不存在"));

        llmConfigRepository.delete(config);
        log.info("LLM 配置删除成功: id={}", id);
    }

    /**
     * 设置默认配置
     */
    @Transactional
    public void setDefaultConfig(UUID workspaceId, UUID configId) {
        LlmConfig config = llmConfigRepository.findById(configId)
                .orElseThrow(() -> new BusinessException("LLM 配置不存在"));

        if (!config.getWorkspaceId().equals(workspaceId)) {
            throw new BusinessException("无权操作此配置");
        }

        if (!config.getEnabled()) {
            throw new BusinessException("无法将已禁用的配置设为默认");
        }

        llmConfigRepository.clearDefaultFlag(workspaceId);
        config.setIsDefault(true);
        llmConfigRepository.save(config);

        log.info("设置默认 LLM 配置: workspaceId={}, configId={}", workspaceId, configId);
    }

    /**
     * 获取原始配置（用于调用 LLM，包含解密后的 API Key）
     */
    public LlmConfig getRawConfig(UUID workspaceId, String provider) {
        return llmConfigRepository.findByWorkspaceIdAndProviderAndEnabledTrue(workspaceId, provider)
                .orElse(null);
    }

    /**
     * 获取工作空间的默认原始配置
     */
    public LlmConfig getDefaultRawConfig(UUID workspaceId) {
        return llmConfigRepository.findByWorkspaceIdAndIsDefaultTrue(workspaceId)
                .orElse(null);
    }

    /**
     * 获取解密后的 API Key
     */
    public String getDecryptedApiKey(LlmConfig config) {
        if (config == null || config.getApiKey() == null) {
            return null;
        }
        return decryptApiKey(config.getApiKey());
    }

    /**
     * 获取支持的提供商列表
     */
    public List<LlmConfigDTO.ProviderInfo> getSupportedProviders() {
        return List.of(
                LlmConfigDTO.ProviderInfo.builder()
                        .id("dashscope")
                        .name("阿里云 DashScope")
                        .description("阿里云通义千问系列模型")
                        .requiresApiKey(true)
                        .requiresBaseUrl(false)
                        .defaultBaseUrl("https://dashscope.aliyuncs.com")
                        .defaultModel("qwen-max")
                        .defaultEmbeddingModel("text-embedding-v2")
                        .supportedModels(List.of(
                                "qwen-max",
                                "qwen-max-longcontext",
                                "qwen-plus",
                                "qwen-turbo",
                                "qwen-long",
                                "qwen-vl-max",
                                "qwen-vl-plus"
                        ))
                        .supportedEmbeddingModels(List.of(
                                "text-embedding-v1",
                                "text-embedding-v2",
                                "text-embedding-v3"
                        ))
                        .build(),
                LlmConfigDTO.ProviderInfo.builder()
                        .id("openai")
                        .name("OpenAI")
                        .description("GPT-4、GPT-3.5 等模型")
                        .requiresApiKey(true)
                        .requiresBaseUrl(false)
                        .defaultBaseUrl("https://api.openai.com/v1")
                        .defaultModel("gpt-4-turbo")
                        .defaultEmbeddingModel("text-embedding-3-small")
                        .supportedModels(List.of(
                                "gpt-4o",
                                "gpt-4o-mini",
                                "gpt-4-turbo",
                                "gpt-4",
                                "gpt-3.5-turbo",
                                "gpt-3.5-turbo-16k"
                        ))
                        .supportedEmbeddingModels(List.of(
                                "text-embedding-3-small",
                                "text-embedding-3-large",
                                "text-embedding-ada-002"
                        ))
                        .build(),
                LlmConfigDTO.ProviderInfo.builder()
                        .id("azure")
                        .name("Azure OpenAI")
                        .description("微软 Azure OpenAI 服务")
                        .requiresApiKey(true)
                        .requiresBaseUrl(true)
                        .defaultBaseUrl("")
                        .defaultModel("")
                        .defaultEmbeddingModel("")
                        .supportedModels(List.of(
                                "gpt-4o",
                                "gpt-4-turbo",
                                "gpt-4",
                                "gpt-35-turbo"
                        ))
                        .supportedEmbeddingModels(List.of(
                                "text-embedding-ada-002",
                                "text-embedding-3-small"
                        ))
                        .build(),
                LlmConfigDTO.ProviderInfo.builder()
                        .id("ollama")
                        .name("Ollama")
                        .description("本地部署的开源模型")
                        .requiresApiKey(false)
                        .requiresBaseUrl(true)
                        .defaultBaseUrl("http://localhost:11434")
                        .defaultModel("llama2")
                        .defaultEmbeddingModel("nomic-embed-text")
                        .supportedModels(List.of(
                                "llama3",
                                "llama3:70b",
                                "llama2",
                                "mistral",
                                "mixtral",
                                "qwen2",
                                "qwen2:72b",
                                "deepseek-coder",
                                "codellama"
                        ))
                        .supportedEmbeddingModels(List.of(
                                "nomic-embed-text",
                                "mxbai-embed-large",
                                "all-minilm"
                        ))
                        .build(),
                LlmConfigDTO.ProviderInfo.builder()
                        .id("anthropic")
                        .name("Anthropic")
                        .description("Claude 3.5 Sonnet, Opus 等模型")
                        .requiresApiKey(true)
                        .requiresBaseUrl(false)
                        .defaultBaseUrl("https://api.anthropic.com/v1")
                        .defaultModel("claude-3-5-sonnet-20241022")
                        .supportedModels(List.of(
                                "claude-3-5-sonnet-20241022",
                                "claude-3-opus-20240229",
                                "claude-3-sonnet-20240229",
                                "claude-3-haiku-20240307"
                        ))
                        .supportedEmbeddingModels(List.of())
                        .build(),
                LlmConfigDTO.ProviderInfo.builder()
                        .id("deepseek")
                        .name("DeepSeek")
                        .description("超低成本大模型")
                        .requiresApiKey(true)
                        .requiresBaseUrl(false)
                        .defaultBaseUrl("https://api.deepseek.com/v1")
                        .defaultModel("deepseek-chat")
                        .supportedModels(List.of(
                                "deepseek-chat",
                                "deepseek-coder"
                        ))
                        .supportedEmbeddingModels(List.of())
                        .build()
        );
    }

    // ============ 私有方法 ============

    private void validateProvider(String provider) {
        if (provider == null || provider.isEmpty()) {
            throw new BusinessException("提供商不能为空");
        }
        List<String> validProviders = List.of("dashscope", "openai", "azure", "ollama", "anthropic", "deepseek");
        if (!validProviders.contains(provider.toLowerCase())) {
            throw new BusinessException("不支持的提供商: " + provider);
        }
    }

    private String getProviderName(String provider) {
        return switch (provider.toLowerCase()) {
            case "dashscope" -> "阿里云 DashScope";
            case "openai" -> "OpenAI";
            case "azure" -> "Azure OpenAI";
            case "ollama" -> "Ollama";
            default -> provider;
        };
    }

    private String getDefaultBaseUrl(String provider) {
        return switch (provider.toLowerCase()) {
            case "dashscope" -> "https://dashscope.aliyuncs.com";
            case "openai" -> "https://api.openai.com/v1";
            case "ollama" -> "http://localhost:11434";
            default -> null;
        };
    }

    private String getDefaultModel(String provider) {
        return switch (provider.toLowerCase()) {
            case "dashscope" -> "qwen-max";
            case "openai" -> "gpt-4-turbo";
            case "ollama" -> "llama2";
            default -> null;
        };
    }

    private LlmConfigDTO convertToDTO(LlmConfig config) {
        return LlmConfigDTO.builder()
                .id(config.getId())
                .workspaceId(config.getWorkspaceId())
                .provider(config.getProvider())
                .providerName(config.getProviderName())
                .name(config.getName())
                .description(config.getDescription())
                .apiKey(null) // 不返回 API Key
                .hasApiKey(config.getApiKey() != null && !config.getApiKey().isEmpty())
                .baseUrl(config.getBaseUrl())
                .defaultModel(config.getDefaultModel())
                .defaultEmbeddingModel(config.getDefaultEmbeddingModel())
                .extraConfig(config.getExtraConfig())
                .enabled(config.getEnabled())
                .isDefault(config.getIsDefault())
                .createdBy(config.getCreatedBy())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .build();
    }

    /**
     * 加密 API Key（简单实现，生产环境应使用专业加密库）
     */
    private String encryptApiKey(String apiKey) {
        if (apiKey == null || apiKey.isEmpty()) {
            return null;
        }
        // TODO: 使用 AES 加密
        // 这里使用 Base64 编码作为简单实现
        return "enc:" + java.util.Base64.getEncoder().encodeToString(apiKey.getBytes());
    }

    /**
     * 解密 API Key
     */
    private String decryptApiKey(String encryptedKey) {
        if (encryptedKey == null || encryptedKey.isEmpty()) {
            return null;
        }
        if (encryptedKey.startsWith("enc:")) {
            return new String(java.util.Base64.getDecoder().decode(encryptedKey.substring(4)));
        }
        return encryptedKey;
    }
}

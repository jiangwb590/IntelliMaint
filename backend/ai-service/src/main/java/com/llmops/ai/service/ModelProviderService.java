package com.llmops.ai.service;

import com.llmops.ai.entity.ModelProvider;
import com.llmops.ai.provider.*;
import com.llmops.ai.repository.ModelProviderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ModelProviderService {

    private final ModelProviderRepository modelProviderRepository;
    private final OpenAIProvider openAIProvider;
    private final QwenProvider qwenProvider;
    private final AnthropicProvider anthropicProvider;
    private final DeepSeekProvider deepSeekProvider;
    private final OllamaProvider ollamaProvider;

    private final Map<String, ModelProviderAdapter> providerMap = new HashMap<>();

    public void initProviders() {
        providerMap.put("openai", openAIProvider);
        providerMap.put("qwen", qwenProvider);
        providerMap.put("anthropic", anthropicProvider);
        providerMap.put("deepseek", deepSeekProvider);
        providerMap.put("ollama", ollamaProvider);
    }

    public ModelProviderAdapter getProvider(String providerName) {
        return providerMap.get(providerName);
    }

    public List<ModelProvider> getEnabledProviders(UUID workspaceId) {
        return modelProviderRepository.findByWorkspaceIdAndIsEnabledTrue(workspaceId);
    }

    public ModelProvider saveProvider(ModelProvider provider) {
        return modelProviderRepository.save(provider);
    }
}

package com.llmops.ai.factory;

import com.llmops.ai.dto.ModelInfo;
import com.llmops.ai.service.LLMService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 大模型服务工厂
 * 用于管理所有模型提供商的服务实例
 */
@Slf4j
@Component
public class LLMServiceFactory {

    private final Map<String, LLMService> serviceMap;

    @Autowired
    public LLMServiceFactory(Map<String, LLMService> serviceMap) {
        this.serviceMap = serviceMap;
        log.info("已加载 {} 个模型提供商: {}", serviceMap.size(), serviceMap.keySet());
    }

    /**
     * 根据提供商获取服务
     */
    public LLMService getService(String provider) {
        // 处理命名差异，例如 "dashScope" -> "dashScopeLLMService"
        String serviceName = provider.toLowerCase() + "LLMService";
        LLMService service = serviceMap.get(serviceName);
        if (service == null) {
            throw new IllegalArgumentException("不支持的模型提供商: " + provider);
        }
        return service;
    }

    /**
     * 获取默认服务 (DashScope优先)
     */
    public LLMService getDefaultService() {
        // 优先返回DashScope
        LLMService dashScope = serviceMap.get("dashscopeLLMService");
        if (dashScope != null && dashScope.validateConfig()) {
            return dashScope;
        }
        // 返回第一个可用的服务
        return serviceMap.values().stream()
                .filter(LLMService::validateConfig)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("没有可用的AI模型服务"));
    }

    /**
     * 获取所有可用服务
     */
    public List<ModelInfo> getAvailableModels() {
        return serviceMap.values().stream()
                .filter(LLMService::validateConfig)
                .map(LLMService::getModelInfo)
                .collect(Collectors.toList());
    }

    /**
     * 检查提供商是否可用
     */
    public boolean isProviderAvailable(String provider) {
        try {
            LLMService service = getService(provider);
            return service.validateConfig();
        } catch (Exception e) {
            return false;
        }
    }
}

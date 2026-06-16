package com.llmops.ai.service;

import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.dto.EmbeddingRequest;
import com.llmops.ai.dto.EmbeddingResponse;
import com.llmops.ai.dto.ModelInfo;
import reactor.core.publisher.Flux;

/**
 * 统一大模型服务接口
 * 所有模型提供商实现此接口
 */
public interface LLMService {

    /**
     * 获取提供商名称
     */
    String getProvider();

    /**
     * 同步对话
     */
    ChatResponse chat(ChatRequest request);

    /**
     * 流式对话
     */
    Flux<String> chatStream(ChatRequest request);

    /**
     * 文本向量化
     */
    EmbeddingResponse embed(EmbeddingRequest request);

    /**
     * 获取模型信息
     */
    ModelInfo getModelInfo();

    /**
     * 验证配置是否有效
     */
    boolean validateConfig();
}

package com.llmops.ai.provider;

import com.llmops.ai.dto.ChatRequest;
import com.llmops.ai.dto.ChatResponse;
import com.llmops.ai.dto.EmbeddingRequest;
import com.llmops.ai.dto.EmbeddingResponse;
import reactor.core.publisher.Flux;

public interface ModelProviderAdapter {

    String getProviderName();

    ChatResponse chat(ChatRequest request);

    Flux<String> chatStream(ChatRequest request);

    EmbeddingResponse embed(EmbeddingRequest request);

    boolean validateConfig();

    int getMaxTokens(String model);

    double getInputPrice(String model);

    double getOutputPrice(String model);
}

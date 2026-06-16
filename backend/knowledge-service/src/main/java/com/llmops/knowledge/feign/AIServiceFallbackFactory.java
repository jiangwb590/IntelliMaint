package com.llmops.knowledge.feign;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.EmbeddingRequest;
import com.llmops.knowledge.dto.EmbeddingResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI服务降级工厂
 */
@Slf4j
@Component
public class AIServiceFallbackFactory implements FallbackFactory<AIServiceClient> {

    @Override
    public AIServiceClient create(Throwable cause) {
        log.error("AI服务调用失败，执行降级。异常类型: {}, 消息: {}", 
            cause.getClass().getSimpleName(), cause.getMessage(), cause);

        return new AIServiceClient() {
            @Override
            public Result<EmbeddingResponse> embed(EmbeddingRequest request) {
                log.warn("使用降级策略生成模拟向量");

                // 生成模拟的嵌入向量
                List<EmbeddingResponse.Embedding> embeddings = request.getInputs().stream()
                        .map(input -> {
                            EmbeddingResponse.Embedding emb = new EmbeddingResponse.Embedding();
                            emb.setEmbedding(Collections.nCopies(1536, 0.0f));
                            return emb;
                        })
                        .collect(Collectors.toList());

                EmbeddingResponse response = new EmbeddingResponse();
                response.setEmbeddings(embeddings);
                response.setTotalTokens(request.getInputs().size() * 100);

                return Result.success(response);
            }
        };
    }
}

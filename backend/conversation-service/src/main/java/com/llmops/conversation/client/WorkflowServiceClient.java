package com.llmops.conversation.client;

import com.llmops.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 工作流服务 Feign 客户端
 * 注意：使用 url 属性直接指定地址，不走服务发现
 */
@FeignClient(
    name = "workflow-service-internal", 
    url = "${workflow-service.url}",
    configuration = FeignConfig.class
)
public interface WorkflowServiceClient {

    /**
     * 获取智能体编排详情（内部API）
     */
    @GetMapping("/multi-agent/internal/orchestrations/{orchestrationId}")
    Result<OrchestrationInfo> getOrchestration(@PathVariable("orchestrationId") UUID orchestrationId);

    /**
     * 执行智能体编排（内部API，直接访问服务）
     */
    @PostMapping("/multi-agent/internal/orchestrations/{orchestrationId}/execute")
    Result<ExecuteResult> executeOrchestration(
            @PathVariable("orchestrationId") UUID orchestrationId,
            @RequestBody ExecuteRequest request
    );

    /**
     * 编排信息
     */
    record OrchestrationInfo(
        UUID id,
        String name,
        String description,
        String mode,
        List<AgentInfo> agents
    ) {}

    /**
     * Agent 信息
     */
    record AgentInfo(
        String name,
        String instruction
    ) {}

    /**
     * 执行请求
     */
    record ExecuteRequest(String input) {}

    /**
     * 执行结果
     */
    record ExecuteResult(String output) {}
}

/**
 * Feign 配置 - 设置超时时间
 */
class FeignConfig {
    @org.springframework.context.annotation.Bean
    public feign.Request.Options requestOptions() {
        // 连接超时 10 秒，读取超时 3 分钟（多智能体执行需要较长时间）
        return new feign.Request.Options(10000, 360000);
    }
}

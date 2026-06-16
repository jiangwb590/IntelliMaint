package com.llmops.workflow.engine.node;

import com.llmops.workflow.client.PromptServiceClient;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * LLM 节点执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LLMNodeExecutor implements NodeExecutor {

    private final ChatModel chatModel;
    private final PromptServiceClient promptServiceClient;

    @Override
    public String getNodeType() {
        return "llm";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("执行 LLM 节点: nodeId={}", node.getId());
        log.info("上下文输入: {}", context.getInputs());
        log.info("上下文节点输出: {}", context.getNodeOutputs());

        try {
            // 获取配置
            Map<String, Object> config = node.getConfig();
            if (config == null && node.getData() != null) {
                config = (Map<String, Object>) node.getData().get("config");
            }
            if (config == null) {
                config = new HashMap<>();
            }

            String model = (String) config.getOrDefault("model", "qwen-max");
            String systemPrompt = (String) config.get("prompt");

            // 支持 Prompt 模板引用
            String promptTemplateIdStr = (String) config.get("promptTemplateId");
            if (promptTemplateIdStr != null && !promptTemplateIdStr.isEmpty()) {
                systemPrompt = renderPromptFromTemplate(promptTemplateIdStr, config, context);
            }

            // 把 system prompt 里的 {{nodeId.field}} 变量替换为实际值
            if (systemPrompt != null) {
                systemPrompt = resolveVariables(systemPrompt, context);
            }

            // 收集上游节点输出的 context 字段（RAG 检索结果），自动追加到 system prompt
            String retrievedContext = collectUpstreamContext(context);
            if (retrievedContext != null && !retrievedContext.isEmpty()) {
                String contextBlock = "\n\n以下是相关参考资料，请优先基于这些资料回答：\n\n" + retrievedContext;
                systemPrompt = (systemPrompt != null ? systemPrompt : "") + contextBlock;
            }

            log.info("LLM 节点: model={}, systemPrompt length={}", model,
                    systemPrompt != null ? systemPrompt.length() : 0);

            // 获取用户输入，支持变量引用
            String userInput = resolveUserInput(node, context);
            log.info("用户输入: {}", userInput);

            // 构建消息列表
            List<Message> messages = new ArrayList<>();
            if (systemPrompt != null && !systemPrompt.isEmpty()) {
                messages.add(new SystemMessage(systemPrompt));
            }
            if (userInput != null && !userInput.isEmpty()) {
                messages.add(new UserMessage(userInput));
            } else {
                messages.add(new UserMessage("请回答我的问题"));
            }

            // 调用 AI 模型
            String response;
            try {
                log.info("调用 AI 模型，消息数量: {}", messages.size());
                Prompt aiPrompt = new Prompt(messages);
                response = chatModel.call(aiPrompt).getResult().getOutput().getText();
                log.info("AI 模型返回结果长度: {}", response != null ? response.length() : 0);
            } catch (Exception e) {
                log.error("调用 AI 模型失败", e);
                response = "AI 调用失败: " + e.getMessage();
            }

            Map<String, Object> outputs = new HashMap<>();
            outputs.put("output", response);
            outputs.put("model", model);

            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();

        } catch (Exception e) {
            log.error("LLM 节点执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage(e.getMessage())
                    .build();
        }
    }

    /**
     * 收集所有上游节点输出中的 context 字段（RAG 检索结果）
     */
    private String collectUpstreamContext(ExecutionContext context) {
        if (context.getNodeOutputs() == null || context.getNodeOutputs().isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Map<String, Object>> entry : context.getNodeOutputs().entrySet()) {
            Map<String, Object> nodeOutput = entry.getValue();
            if (nodeOutput == null) continue;
            Object ctx = nodeOutput.get("context");
            if (ctx != null && !ctx.toString().isBlank()) {
                sb.append(ctx).append("\n\n");
            }
        }
        return sb.toString().trim();
    }

    /**
     * 解析用户输入：优先从节点 inputs 定义的 source 引用取值，否则从 context 取 query/input
     */
    private String resolveUserInput(WorkflowNode node, ExecutionContext context) {
        if (node.getInputs() != null) {
            for (Map.Entry<String, WorkflowNode.InputDefinition> entry : node.getInputs().entrySet()) {
                String key = entry.getKey();
                WorkflowNode.InputDefinition def = entry.getValue();
                if (("userInput".equals(key) || "query".equals(key) || "input".equals(key))
                        && def.getSource() != null) {
                    Object val = resolveSource(def.getSource(), context);
                    if (val != null && !val.toString().isBlank()) {
                        return val.toString();
                    }
                }
            }
        }
        Object q = context.getInputs().get("query");
        if (q != null && !q.toString().isBlank()) return q.toString();
        Object i = context.getInputs().get("input");
        if (i != null && !i.toString().isBlank()) return i.toString();
        return "";
    }

    /**
     * 把字符串中的 {{nodeId.field}} 替换为实际值
     */
    private String resolveVariables(String text, ExecutionContext context) {
        if (text == null || !text.contains("{{")) return text;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\{\\{([^}]+)\\}\\}")
                .matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String ref = m.group(1).trim();
            Object val = resolveSource(ref, context);
            m.appendReplacement(sb, val != null ? java.util.regex.Matcher.quoteReplacement(val.toString()) : "");
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 解析 source 引用，支持 "nodeId.field" 和 "variableName" 两种格式
     */
    private Object resolveSource(String source, ExecutionContext context) {
        if (source == null) return null;
        if (source.contains(".")) {
            String[] parts = source.split("\\.", 2);
            Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
            if (nodeOutput != null && nodeOutput.containsKey(parts[1])) {
                return nodeOutput.get(parts[1]);
            }
        }
        return context.getVariable(source);
    }

    /**
     * 从 Prompt 模板渲染系统提示词
     */
    private String renderPromptFromTemplate(String templateIdStr, Map<String, Object> config, ExecutionContext context) {
        try {
            UUID templateId = UUID.fromString(templateIdStr);
            
            // 构建渲染变量
            Map<String, Object> variables = new HashMap<>();
            
            // 从配置中获取变量
            Object configVars = config.get("promptVariables");
            if (configVars instanceof Map) {
                variables.putAll((Map<String, Object>) configVars);
            }
            
            // 从上下文中获取变量（允许覆盖配置中的默认值）
            if (context.getInputs() != null) {
                variables.putAll(context.getInputs());
            }
            
            // 从节点输出中获取变量
            if (context.getNodeOutputs() != null) {
                for (Map.Entry<String, Map<String, Object>> entry : context.getNodeOutputs().entrySet()) {
                    Map<String, Object> nodeOutput = entry.getValue();
                    if (nodeOutput != null && nodeOutput.containsKey("output")) {
                        variables.put(entry.getKey(), nodeOutput.get("output"));
                    }
                }
            }
            
            String version = (String) config.get("promptVersion");
            
            var request = new PromptServiceClient.PromptRenderRequest(
                    templateId, version, variables, true
            );
            
            var response = promptServiceClient.renderPrompt(request);
            if (response != null) {
                log.info("Prompt 模板渲染成功: templateId={}, version={}", templateId, response.version());
                return response.renderedContent();
            }
        } catch (Exception e) {
            log.warn("渲染 Prompt 模板失败: {}", e.getMessage());
        }
        return null;
    }
}

package com.llmops.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 对话请求DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequest {

    /**
     * 模型名称
     */
    private String model;

    /**
     * 消息列表
     */
    private List<Message> messages;

    /**
     * 温度参数 (0-2)
     */
    private Double temperature = 0.7;

    /**
     * 最大token数
     */
    private Integer maxTokens = 2000;

    /**
     * 是否流式输出
     */
    private Boolean stream = false;

    /**
     * Top-P 采样参数 (0-1)
     */
    private Double topP;

    /**
     * 停止词列表
     */
    private List<String> stop;

    /**
     * 频率惩罚 (-2 to 2)
     */
    private Double frequencyPenalty;

    /**
     * 存在惩罚 (-2 to 2)
     */
    private Double presencePenalty;

    /**
     * 工具定义列表
     */
    private List<Map<String, Object>> tools;

    /**
     * 工具选择策略 - 支持下划线和驼峰两种命名
     */
    @JsonProperty("tool_choice")
    private Object toolChoice;

    /**
     * 其他参数
     */
    private Map<String, Object> extraParams;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {
        /**
         * 角色: system, user, assistant, tool
         */
        private String role;

        /**
         * 内容
         */
        private String content;

        /**
         * 名称
         */
        private String name;

        /**
         * 工具调用ID（tool角色时使用）- 支持下划线命名
         */
        @JsonProperty("tool_call_id")
        private String toolCallId;

        /**
         * 工具调用列表（assistant角色时使用）- 支持下划线命名
         */
        @JsonProperty("tool_calls")
        private List<Map<String, Object>> toolCalls;

        /**
         * 图片列表（Ollama 多模态支持）
         */
        private List<String> images;

        /**
         * 便捷构造函数
         */
        public static Message of(String role, String content) {
            return Message.builder()
                    .role(role)
                    .content(content)
                    .build();
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolCall {
        private String id;
        private String type;
        private FunctionCall function;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FunctionCall {
        private String name;
        private String arguments;
    }
}

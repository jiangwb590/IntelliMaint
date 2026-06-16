package com.llmops.workflow.agent.tools;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 工具定义
 */
@Data
@Builder
public class ToolDefinition {

    private String name;
    private String description;
    private List<Parameter> parameters;

    @Data
    @Builder
    public static class Parameter {
        private String name;
        private String type;
        private String description;
        private Boolean required;
        private Object defaultValue;
    }

    /**
     * 转换为JSON Schema格式
     */
    public String toJsonSchema() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"name\": \"").append(name).append("\",\n");
        sb.append("  \"description\": \"").append(description).append("\",\n");
        sb.append("  \"parameters\": {\n");
        sb.append("    \"type\": \"object\",\n");
        sb.append("    \"properties\": {\n");

        for (int i = 0; i < parameters.size(); i++) {
            Parameter param = parameters.get(i);
            sb.append("      \"").append(param.getName()).append("\": {\n");
            sb.append("        \"type\": \"").append(param.getType()).append("\",\n");
            sb.append("        \"description\": \"").append(param.getDescription()).append("\"\n");
            sb.append("      }");
            if (i < parameters.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }

        sb.append("    },\n");
        sb.append("    \"required\": [");

        List<String> requiredParams = parameters.stream()
                .filter(p -> p.getRequired() != null && p.getRequired())
                .map(Parameter::getName)
                .toList();

        for (int i = 0; i < requiredParams.size(); i++) {
            sb.append("\"").append(requiredParams.get(i)).append("\"");
            if (i < requiredParams.size() - 1) {
                sb.append(", ");
            }
        }

        sb.append("]\n");
        sb.append("  }\n");
        sb.append("}");

        return sb.toString();
    }
}
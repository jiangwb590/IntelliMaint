package com.llmops.workflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建工作流请求
 */
@Data
public class CreateWorkflowRequest {

    @NotBlank(message = "工作流名称不能为空")
    @Size(max = 100, message = "工作流名称长度不能超过100")
    private String name;

    @Pattern(regexp = "^[a-z][a-z0-9_-]*$", message = "英文名称必须以字母开头，只能包含小写字母、数字、下划线和连字符")
    @Size(max = 100, message = "英文名称长度不能超过100")
    private String nameEn; // 可选，为空时自动生成

    @Size(max = 1000, message = "描述长度不能超过1000")
    private String description;

    private String iconUrl;

    private String workspaceId; // 可选，为空时创建默认工作空间

    private Object definition; // 可选，从模板创建时传入工作流定义
}

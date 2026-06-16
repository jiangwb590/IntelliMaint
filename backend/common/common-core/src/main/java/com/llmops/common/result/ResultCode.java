package com.llmops.common.result;

import lombok.Getter;

/**
 * 响应状态码枚举
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    ERROR(500, "操作失败"),

    // 认证相关 1000-1099
    UNAUTHORIZED(1000, "未授权，请先登录"),
    TOKEN_INVALID(1001, "Token无效或已过期"),
    TOKEN_EXPIRED(1002, "Token已过期"),
    ACCESS_DENIED(1003, "无权访问该资源"),

    // 用户相关 1100-1199
    USER_NOT_FOUND(1100, "用户不存在"),
    USER_ALREADY_EXISTS(1101, "用户已存在"),
    USERNAME_OR_PASSWORD_ERROR(1102, "用户名或密码错误"),
    PASSWORD_ERROR(1103, "密码错误"),

    // 参数相关 1200-1299
    PARAM_ERROR(1200, "参数错误"),
    PARAM_MISSING(1201, "缺少必要参数"),

    // 资源相关 1300-1399
    RESOURCE_NOT_FOUND(1300, "资源不存在"),
    RESOURCE_ALREADY_EXISTS(1301, "资源已存在"),

    // 工作流相关 1400-1499
    WORKFLOW_NOT_FOUND(1400, "工作流不存在"),
    WORKFLOW_EXECUTION_ERROR(1401, "工作流执行错误"),
    WORKFLOW_INVALID(1402, "工作流配置无效"),

    // 知识库相关 1500-1599
    KNOWLEDGE_BASE_NOT_FOUND(1500, "知识库不存在"),
    DOCUMENT_NOT_FOUND(1501, "文档不存在"),
    DOCUMENT_PROCESS_ERROR(1502, "文档处理失败"),

    // 插件相关 1600-1699
    PLUGIN_NOT_FOUND(1600, "插件不存在"),
    TOOL_EXECUTION_ERROR(1601, "工具执行失败"),

    // AI服务相关 1700-1799
    AI_MODEL_ERROR(1700, "AI模型调用失败"),
    AI_RATE_LIMIT(1701, "AI接口限流"),

    // 系统相关 9000-9099
    SYSTEM_ERROR(9000, "系统错误"),
    SERVICE_UNAVAILABLE(9001, "服务暂不可用");

    private final Integer code;
    private final String message;

    ResultCode(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}

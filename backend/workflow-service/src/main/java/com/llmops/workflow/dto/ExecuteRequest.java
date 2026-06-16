package com.llmops.workflow.dto;

import lombok.Data;

import java.util.Map;

/**
 * 执行请求DTO
 */
@Data
public class ExecuteRequest {

    /**
     * 输入参数
     */
    private Map<String, Object> inputs;

    /**
     * 执行模式: sync(同步), async(异步)
     */
    private String mode = "async";

    /**
     * 是否调试模式
     */
    private Boolean debug = false;
}

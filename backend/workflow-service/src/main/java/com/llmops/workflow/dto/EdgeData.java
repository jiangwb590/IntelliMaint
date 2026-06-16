package com.llmops.workflow.dto;

import lombok.Data;

/**
 * 边数据
 */
@Data
public class EdgeData {

    private String id;
    private String source;
    private String target;
    private String sourceHandle;
    private String targetHandle;
    private String label;
}

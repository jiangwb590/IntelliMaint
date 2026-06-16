package com.llmops.workflow.dto;

import lombok.Data;

import java.util.Map;

/**
 * 节点数据
 */
@Data
public class NodeData {

    private String id;
    private String type;
    private String label;
    private Map<String, Object> position;
    private Map<String, Object> data;
}

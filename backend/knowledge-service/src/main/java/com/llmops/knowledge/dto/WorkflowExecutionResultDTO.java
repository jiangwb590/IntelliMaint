package com.llmops.knowledge.dto;

import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class WorkflowExecutionResultDTO {

    private UUID executionId;

    private String status;

    private String currentNode;

    private Integer progress;

    private Boolean canRollback;

    private List<?> checkpoints;
}

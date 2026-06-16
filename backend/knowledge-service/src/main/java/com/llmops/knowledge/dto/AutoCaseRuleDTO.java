package com.llmops.knowledge.dto;

import lombok.Data;
import java.util.List;
import java.util.UUID;

@Data
public class AutoCaseRuleDTO {
    private UUID id;
    private String ruleName;
    private Boolean enabled;
    private String alarmType;
    private String severity;
    private List<String> keywords;
    private String priority;
    private String description;
}

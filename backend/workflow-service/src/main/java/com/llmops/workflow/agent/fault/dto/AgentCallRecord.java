package com.llmops.workflow.agent.fault.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentCallRecord {

    private String agentName;

    private String conclusion;

    private double confidence;

    private List<EvidenceItem> evidence;

    private long durationMs;

    private int debateRound;
}

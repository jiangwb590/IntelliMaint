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
public class DiagnosisResult {

    private String rootCause;

    /** 0.0 - 1.0 */
    private double confidence;

    /** "auto" / "approval" / "re-diagnose" */
    private String recommendedPath;

    private String explanation;

    private List<AgentCallRecord> callChain;

    private int debateRounds;
}

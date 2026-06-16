package com.llmops.workflow.agent.fault.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaultDiagnosisContext {

    private UUID faultCaseId;

    private UUID workspaceId;

    private UUID equipmentId;

    private String equipmentModel;

    private String faultTitle;

    private String faultDescription;

    /** HIGH / MEDIUM / LOW */
    private String severity;
}

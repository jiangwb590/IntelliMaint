package com.llmops.knowledge.controller;

import com.llmops.common.exception.BusinessException;
import com.llmops.common.result.Result;
import com.llmops.common.result.ResultCode;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.DiagnosisRequestDTO;
import com.llmops.knowledge.dto.FaultRagSearchRequest;
import com.llmops.knowledge.dto.FaultRagSearchResultDTO;
import com.llmops.knowledge.service.DiagnosisService;
import com.llmops.knowledge.service.FaultKnowledgeIndexService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/diagnosis")
@RequiredArgsConstructor
public class DiagnosisController {

    private final DiagnosisService diagnosisService;
    private final FaultKnowledgeIndexService faultKnowledgeIndexService;

    @GetMapping
    public Result<List<DiagnosisRequestDTO>> list() {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(diagnosisService.listByWorkspace(effectiveWorkspaceId));
    }

    @GetMapping("/{id}")
    public Result<DiagnosisRequestDTO> get(@PathVariable UUID id) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        DiagnosisRequestDTO diagnosis = diagnosisService.getById(id, effectiveWorkspaceId);
        if (diagnosis == null) {
            throw new BusinessException(ResultCode.RESOURCE_NOT_FOUND, "diagnosis not found or no permission");
        }
        return Result.success(diagnosis);
    }

    @PostMapping
    public Result<DiagnosisRequestDTO> create(@RequestBody DiagnosisRequestDTO dto) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(diagnosisService.create(effectiveWorkspaceId, dto));
    }

    @PostMapping("/rag-search")
    public Result<List<FaultRagSearchResultDTO>> ragSearch(@RequestBody FaultRagSearchRequest request) {
        UUID effectiveWorkspaceId = AppRequestContextHolder.requireWorkspaceId();
        return Result.success(faultKnowledgeIndexService.search(
                effectiveWorkspaceId,
                request.getEquipmentId(),
                request.getQuery(),
                request.getTopK(),
                request.getSearchType()));
    }
}

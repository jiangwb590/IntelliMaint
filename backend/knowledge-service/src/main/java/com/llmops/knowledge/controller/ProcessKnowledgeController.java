package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.common.web.context.AppRequestContextHolder;
import com.llmops.knowledge.dto.ProcessParameterDTO;
import com.llmops.knowledge.dto.ProcessRagSearchRequest;
import com.llmops.knowledge.dto.ProcessRagSearchResultDTO;
import com.llmops.knowledge.entity.ProcessDocument;
import com.llmops.knowledge.service.ProcessKnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/process-knowledge")
@RequiredArgsConstructor
public class ProcessKnowledgeController {

 private final ProcessKnowledgeService processKnowledgeService;

 @PostMapping("/documents/upload")
 public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
 var workspaceId = AppRequestContextHolder.requireWorkspaceId();
 ProcessDocument doc = processKnowledgeService.uploadAndParse(workspaceId, file);
 Map<String, Object> data = new HashMap<>();
 data.put("documentId", doc.getId());
 data.put("name", doc.getName());
 data.put("status", doc.getStatus());
 return Result.success(data);
 }

 @PostMapping("/{documentId}/extract-parameters")
 public Result<List<ProcessParameterDTO>> extractParameters(@PathVariable java.util.UUID documentId) {
 return Result.success(processKnowledgeService.extractParameters(
 AppRequestContextHolder.requireWorkspaceId(),
 documentId));
 }

 @GetMapping("/{documentId}/parameters")
 public Result<List<ProcessParameterDTO>> listParameters(@PathVariable java.util.UUID documentId) {
 return Result.success(processKnowledgeService.listParameters(
 AppRequestContextHolder.requireWorkspaceId(),
 documentId));
 }

 @PostMapping("/rag-search")
 public Result<List<ProcessRagSearchResultDTO>> ragSearch(@RequestBody ProcessRagSearchRequest request) {
 var workspaceId = AppRequestContextHolder.requireWorkspaceId();
 return Result.success(processKnowledgeService.search(
 workspaceId,
 request.getProcessDocumentId(),
 request.getQuery(),
 request.getTopK(),
 request.getSearchType()));
 }
}

package com.llmops.knowledge.controller;

import com.llmops.knowledge.dto.SearchRequest;
import com.llmops.knowledge.dto.SearchResponse;
import com.llmops.knowledge.dto.UploadResultDTO;
import com.llmops.knowledge.retrieval.Retriever;
import com.llmops.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @PostMapping("/{knowledgeBaseId}/documents/upload")
    public ResponseEntity<UploadResultDTO> uploadDocument(
        @PathVariable UUID knowledgeBaseId,
        @RequestParam("file") MultipartFile file
    ) {
        try {
            UUID documentId = knowledgeService.processDocument(
                knowledgeBaseId,
                file.getBytes(),
                file.getOriginalFilename()
            );

            return ResponseEntity.ok(UploadResultDTO.builder()
                .documentId(documentId)
                .fileName(file.getOriginalFilename())
                .status("success")
                .build());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(UploadResultDTO.builder()
                .status("failed")
                .message(e.getMessage())
                .build());
        }
    }

    @PostMapping("/{knowledgeBaseId}/search")
    public ResponseEntity<SearchResponse> search(
        @PathVariable UUID knowledgeBaseId,
        @RequestBody SearchRequest request
    ) {
        List<Retriever.RetrievalResult> results = knowledgeService.search(
            knowledgeBaseId,
            request.getQuery(),
            request.getTopK() != null ? request.getTopK() : 5
        );

        List<SearchResponse.SearchResult> searchResults = results.stream()
            .map(r -> SearchResponse.SearchResult.builder()
                .content(r.getContent())
                .score(r.getScore())
                .metadata(r.getMetadata())
                .build())
            .collect(Collectors.toList());

        return ResponseEntity.ok(SearchResponse.builder()
            .results(searchResults)
            .total(searchResults.size())
            .build());
    }
}

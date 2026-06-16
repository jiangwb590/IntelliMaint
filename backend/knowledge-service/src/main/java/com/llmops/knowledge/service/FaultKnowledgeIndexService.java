package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.FaultRagSearchResultDTO;
import com.llmops.knowledge.entity.DiagnosisRequest;
import com.llmops.knowledge.entity.EquipmentFault;
import com.llmops.knowledge.entity.FaultKnowledgeChunk;
import com.llmops.knowledge.processor.TextChunker;
import com.llmops.knowledge.repository.FaultKnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FaultKnowledgeIndexService {

    private final FaultKnowledgeChunkRepository repository;
    private final DashScopeEmbeddingService embeddingService;
    private final TextChunker textChunker;

    @Transactional
    public void indexFault(UUID workspaceId, EquipmentFault fault) {
        deleteBySource(workspaceId, "fault", fault.getId());
        String title = fault.getTitle();
        String content = buildFaultContent(fault);
        indexContent(workspaceId, fault.getEquipmentId(), "fault", fault.getId(), title, content, buildFaultMetadata(fault));
    }

    @Transactional
    public void indexDiagnosis(UUID workspaceId, DiagnosisRequest diagnosis) {
        deleteBySource(workspaceId, "diagnosis", diagnosis.getId());
        String title = diagnosis.getTitle();
        String content = buildDiagnosisContent(diagnosis);
        indexContent(workspaceId, diagnosis.getEquipmentId(), "diagnosis", diagnosis.getId(), title, content, buildDiagnosisMetadata(diagnosis));
    }

    @Transactional
    public void indexCaseReview(UUID workspaceId, com.llmops.knowledge.entity.FaultCase faultCase, String knowledgeContent, Map<String, Object> metadata) {
        deleteBySource(workspaceId, "case_review", faultCase.getId());
        String title = faultCase.getTitle() + " - 案例经验";
        indexContent(workspaceId, faultCase.getEquipmentId(), "case_review", faultCase.getId(), title, knowledgeContent, metadata);
    }

    @Transactional
    public void deleteBySource(UUID workspaceId, String sourceType, UUID sourceId) {
        repository.deleteByWorkspaceIdAndSourceTypeAndSourceId(workspaceId, sourceType, sourceId);
    }

    public List<FaultRagSearchResultDTO> search(UUID workspaceId, UUID equipmentId, String query, Integer topK, String searchType) {
        int limit = topK != null && topK > 0 ? topK : 5;
        String mode = searchType == null ? "hybrid" : searchType;

        List<FaultKnowledgeChunk> results;
        if ("vector".equalsIgnoreCase(mode)) {
            results = searchVector(workspaceId, equipmentId, query, limit);
        } else if ("text".equalsIgnoreCase(mode)) {
            results = searchText(workspaceId, equipmentId, query, limit);
        } else {
            results = mergeHybrid(searchVector(workspaceId, equipmentId, query, limit),
                    searchText(workspaceId, equipmentId, query, limit), limit);
        }

        return results.stream()
                .map(chunk -> FaultRagSearchResultDTO.builder()
                        .chunkId(chunk.getId())
                        .content(chunk.getContent())
                        .score(chunk.getMetadata() != null && chunk.getMetadata().get("score") instanceof Number
                                ? ((Number) chunk.getMetadata().get("score")).doubleValue() : null)
                        .sourceType(chunk.getSourceType())
                        .sourceId(chunk.getSourceId())
                        .equipmentId(chunk.getEquipmentId())
                        .title(chunk.getTitle())
                        .metadata(chunk.getMetadata())
                        .build())
                .collect(Collectors.toList());
    }

    private List<FaultKnowledgeChunk> searchText(UUID workspaceId, UUID equipmentId, String query, int limit) {
        log.info("searchText: workspaceId={}, equipmentId={}, query={}", workspaceId, equipmentId, query);
        List<FaultKnowledgeChunk> direct = repository.searchText(workspaceId, equipmentId, query, limit);
        log.info("Direct search found {} results", direct.size());
        if (!direct.isEmpty()) {
            return direct;
        }
        String[] tokens = query.split("[\\s，。！？、；：,.!?;:\\-]+");
        LinkedHashMap<UUID, FaultKnowledgeChunk> merged = new LinkedHashMap<>();
        for (String token : tokens) {
            String t = token.trim();
            if (t.length() < 2) continue;
            List<FaultKnowledgeChunk> partial = repository.searchText(workspaceId, equipmentId, t, limit);
            log.info("Token '{}' found {} results", t, partial.size());
            for (FaultKnowledgeChunk c : partial) {
                merged.putIfAbsent(c.getId(), c);
            }
            if (merged.size() >= limit) break;
        }
        log.info("Total merged results: {}", merged.size());
        return merged.values().stream().limit(limit).collect(Collectors.toList());
    }

    private List<FaultKnowledgeChunk> searchVector(UUID workspaceId, UUID equipmentId, String query, int limit) {
        List<Float> embedding = embeddingService.embedQuery(query);
        if (embedding == null || embedding.isEmpty()) {
            return Collections.emptyList();
        }
        String embeddingString = toEmbeddingString(embedding);
        return repository.searchVector(workspaceId, equipmentId, embeddingString, limit);
    }

    private void indexContent(UUID workspaceId,
                              UUID equipmentId,
                              String sourceType,
                              UUID sourceId,
                              String title,
                              String content,
                              Map<String, Object> baseMetadata) {
        List<String> chunks = textChunker.chunkRecursive(content, 800, 120);
        for (int i = 0; i < chunks.size(); i++) {
            String chunkText = chunks.get(i);
            List<Float> emb = embeddingService.embedText(chunkText);

            FaultKnowledgeChunk chunk = new FaultKnowledgeChunk();
            chunk.setWorkspaceId(workspaceId);
            chunk.setEquipmentId(equipmentId);
            chunk.setSourceType(sourceType);
            chunk.setSourceId(sourceId);
            chunk.setTitle(title);
            chunk.setContent(chunkText);
            chunk.setContentHash(calculateContentHash(chunkText));
            chunk.setKeywords(textChunker.extractKeywords(chunkText, 5));
            chunk.setEmbedding(emb != null && !emb.isEmpty() ? toEmbeddingString(emb) : null);
            chunk.setChunkIndex(i);
            chunk.setEnabled(true);

            Map<String, Object> metadata = new HashMap<>(baseMetadata);
            metadata.put("chunkIndex", i);
            metadata.put("indexedAt", LocalDateTime.now().toString());
            chunk.setMetadata(metadata);

            repository.save(chunk);
        }
    }

    private String buildFaultContent(EquipmentFault fault) {
        return String.format(Locale.ROOT,
                "故障标题: %s\n故障描述: %s\n故障类型: %s\n严重级别: %s\n发生时间: %s\n解决方案: %s\n状态: %s",
                nvl(fault.getTitle()),
                nvl(fault.getDescription()),
                nvl(fault.getFaultType()),
                nvl(fault.getSeverity()),
                fault.getOccurredAt() == null ? "" : fault.getOccurredAt().toString(),
                nvl(fault.getSolution()),
                nvl(fault.getStatus()));
    }

    private String buildDiagnosisContent(DiagnosisRequest diagnosis) {
        return String.format(Locale.ROOT,
                "诊断标题: %s\n故障描述: %s\n诊断结果: %s\n处理方案: %s\n状态: %s",
                nvl(diagnosis.getTitle()),
                nvl(diagnosis.getDescription()),
                nvl(diagnosis.getDiagnosis()),
                nvl(diagnosis.getSolution()),
                nvl(diagnosis.getStatus()));
    }

    private Map<String, Object> buildFaultMetadata(EquipmentFault fault) {
        Map<String, Object> map = new HashMap<>();
        map.put("faultType", fault.getFaultType());
        map.put("severity", fault.getSeverity());
        map.put("status", fault.getStatus());
        map.put("occurredAt", fault.getOccurredAt() == null ? null : fault.getOccurredAt().toString());
        return map;
    }

    private Map<String, Object> buildDiagnosisMetadata(DiagnosisRequest diagnosis) {
        Map<String, Object> map = new HashMap<>();
        map.put("status", diagnosis.getStatus());
        map.put("createdAt", diagnosis.getCreatedAt() == null ? null : diagnosis.getCreatedAt().toString());
        return map;
    }

    private List<FaultKnowledgeChunk> mergeHybrid(List<FaultKnowledgeChunk> vectorResults,
                                                  List<FaultKnowledgeChunk> textResults,
                                                  int limit) {
        LinkedHashMap<UUID, FaultKnowledgeChunk> merged = new LinkedHashMap<>();
        for (FaultKnowledgeChunk c : vectorResults) {
            merged.putIfAbsent(c.getId(), c);
        }
        for (FaultKnowledgeChunk c : textResults) {
            merged.putIfAbsent(c.getId(), c);
        }
        return merged.values().stream().limit(limit).collect(Collectors.toList());
    }

    private String toEmbeddingString(List<Float> embedding) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding.get(i));
        }
        sb.append(']');
        return sb.toString();
    }

    private String calculateContentHash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}

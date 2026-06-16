package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.ProcessParameterDTO;
import com.llmops.knowledge.dto.ProcessRagSearchResultDTO;
import com.llmops.knowledge.entity.ProcessDocument;
import com.llmops.knowledge.entity.ProcessKnowledgeChunk;
import com.llmops.knowledge.entity.ProcessParameter;
import com.llmops.knowledge.processor.DocumentProcessor;
import com.llmops.knowledge.processor.TextChunker;
import com.llmops.knowledge.repository.ProcessDocumentRepository;
import com.llmops.knowledge.repository.ProcessKnowledgeChunkRepository;
import com.llmops.knowledge.repository.ProcessParameterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProcessKnowledgeService {

 private final ProcessDocumentRepository processDocumentRepository;
 private final ProcessParameterRepository processParameterRepository;
 private final ProcessKnowledgeChunkRepository processKnowledgeChunkRepository;
 private final DocumentProcessor documentProcessor;
 private final TextChunker textChunker;
 private final DashScopeEmbeddingService embeddingService;

 @Transactional
 public ProcessDocument uploadAndParse(UUID workspaceId, MultipartFile file) {
 try {
 String raw = documentProcessor.extractContent(file);
 String content = documentProcessor.cleanText(raw);

 ProcessDocument doc = new ProcessDocument();
 doc.setWorkspaceId(workspaceId);
 doc.setName(file.getOriginalFilename() == null ? "process-doc" : file.getOriginalFilename());
 doc.setContent(content);
 doc.setStatus("parsed");
 ProcessDocument saved = processDocumentRepository.save(doc);

 indexDocument(saved);
 return saved;
 } catch (Exception e) {
 throw new RuntimeException("process document parse failed", e);
 }
 }

 @Transactional
 public List<ProcessParameterDTO> extractParameters(UUID workspaceId, UUID documentId) {
 ProcessDocument doc = processDocumentRepository.findByIdAndWorkspaceId(documentId, workspaceId)
 .orElseThrow(() -> new IllegalArgumentException("process document not found or no permission"));

 processParameterRepository.deleteByWorkspaceIdAndProcessDocumentId(workspaceId, documentId);

 List<ProcessParameter> params = parseParameters(workspaceId, doc);
 List<ProcessParameter> saved = processParameterRepository.saveAll(params);

 return saved.stream().map(this::toDTO).collect(Collectors.toList());
 }

 public List<ProcessParameterDTO> listParameters(UUID workspaceId, UUID documentId) {
 return processParameterRepository.findByWorkspaceIdAndProcessDocumentIdOrderByCreatedAtDesc(workspaceId, documentId)
 .stream()
 .map(this::toDTO)
 .collect(Collectors.toList());
 }

 public List<ProcessRagSearchResultDTO> search(UUID workspaceId, UUID processDocumentId, String query, Integer topK, String searchType) {
 int limit = topK != null && topK >0 ? topK :5;
 String mode = searchType == null ? "hybrid" : searchType;

 List<ProcessKnowledgeChunk> results;
 if ("vector".equalsIgnoreCase(mode)) {
 results = searchVector(workspaceId, processDocumentId, query, limit);
 } else if ("text".equalsIgnoreCase(mode)) {
 results = searchText(workspaceId, processDocumentId, query, limit);
 } else {
 results = mergeHybrid(
 searchVector(workspaceId, processDocumentId, query, limit),
 searchText(workspaceId, processDocumentId, query, limit),
 limit
 );
 }

 return results.stream()
 .map(chunk -> ProcessRagSearchResultDTO.builder()
 .chunkId(chunk.getId())
 .content(chunk.getContent())
 .sourceType(chunk.getSourceType())
 .sourceId(chunk.getSourceId())
 .processDocumentId(chunk.getProcessDocumentId())
 .title(chunk.getTitle())
 .metadata(chunk.getMetadata())
 .build())
 .collect(Collectors.toList());
 }

 @Transactional
 protected void indexDocument(ProcessDocument document) {
 processKnowledgeChunkRepository.deleteByWorkspaceIdAndProcessDocumentId(document.getWorkspaceId(), document.getId());
 List<String> chunks = textChunker.chunkRecursive(document.getContent(),800,120);
 for (int i =0; i < chunks.size(); i++) {
 String c = chunks.get(i);
 List<Float> emb = embeddingService.embedText(c);

 ProcessKnowledgeChunk chunk = new ProcessKnowledgeChunk();
 chunk.setWorkspaceId(document.getWorkspaceId());
 chunk.setProcessDocumentId(document.getId());
 chunk.setSourceType("process_document");
 chunk.setSourceId(document.getId());
 chunk.setTitle(document.getName());
 chunk.setContent(c);
 chunk.setEmbedding(emb != null && !emb.isEmpty() ? toEmbeddingString(emb) : null);
 chunk.setKeywords(textChunker.extractKeywords(c,5));
 chunk.setChunkIndex(i);
 Map<String, Object> metadata = new HashMap<>();
 metadata.put("chunkIndex", i);
 metadata.put("documentName", document.getName());
 chunk.setMetadata(metadata);
 processKnowledgeChunkRepository.save(chunk);
 }
 }

 /**
  * 中文关键词拆分全文检索：把查询句拆成2字以上的子词，对每个子词做 ILIKE，取并集去重
  */
 private List<ProcessKnowledgeChunk> searchText(UUID workspaceId, UUID processDocumentId, String query, int limit) {
 // 先用原始 query 试一次（英文/短词场景）
 List<ProcessKnowledgeChunk> direct = processKnowledgeChunkRepository.searchText(workspaceId, processDocumentId, query, limit);
 if (!direct.isEmpty()) {
 return direct;
 }
 // 拆分中文关键词：按标点/空格切分，保留2字以上的词
 String[] tokens = query.split("[\\s，。！？、；：,.!?;:\\-]+");
 LinkedHashMap<UUID, ProcessKnowledgeChunk> merged = new LinkedHashMap<>();
 for (String token : tokens) {
 String t = token.trim();
 if (t.length() < 2) continue;
 List<ProcessKnowledgeChunk> partial = processKnowledgeChunkRepository.searchText(workspaceId, processDocumentId, t, limit);
 for (ProcessKnowledgeChunk c : partial) {
 merged.putIfAbsent(c.getId(), c);
 }
 if (merged.size() >= limit) break;
 }
 return merged.values().stream().limit(limit).collect(Collectors.toList());
 }

 private List<ProcessKnowledgeChunk> searchVector(UUID workspaceId, UUID processDocumentId, String query, int limit) {
 List<Float> embedding = embeddingService.embedQuery(query);
 if (embedding == null || embedding.isEmpty()) {
 return Collections.emptyList();
 }
 return processKnowledgeChunkRepository.searchVector(workspaceId, processDocumentId, toEmbeddingString(embedding), limit);
 }

 private List<ProcessKnowledgeChunk> mergeHybrid(List<ProcessKnowledgeChunk> vectorResults,
 List<ProcessKnowledgeChunk> textResults,
 int limit) {
 LinkedHashMap<UUID, ProcessKnowledgeChunk> merged = new LinkedHashMap<>();
 for (ProcessKnowledgeChunk item : vectorResults) {
 merged.putIfAbsent(item.getId(), item);
 }
 for (ProcessKnowledgeChunk item : textResults) {
 merged.putIfAbsent(item.getId(), item);
 }
 return merged.values().stream().limit(limit).collect(Collectors.toList());
 }

 private List<ProcessParameter> parseParameters(UUID workspaceId, ProcessDocument doc) {
 String content = doc.getContent() == null ? "" : doc.getContent();
 List<ProcessParameter> list = new ArrayList<>();

 Pattern rangePattern = Pattern.compile("([\\p{IsHan}A-Za-z][\\p{IsHan}A-Za-z0-9_\\-]{1,30})\\s*[:：]?\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[-~至]\\s*([0-9]+(?:\\.[0-9]+)?)([a-zA-Z%℃°]+)?");
 Matcher matcher = rangePattern.matcher(content);
 while (matcher.find()) {
 ProcessParameter p = new ProcessParameter();
 p.setWorkspaceId(workspaceId);
 p.setProcessDocumentId(doc.getId());
 p.setParameterName(matcher.group(1));
 p.setMinValue(new BigDecimal(matcher.group(2)));
 p.setMaxValue(new BigDecimal(matcher.group(3)));
 p.setUnit(matcher.group(4));
 p.setSourceText(matcher.group(0));
 p.setConfidence(new BigDecimal("0.80"));
 list.add(p);
 }

 Pattern valuePattern = Pattern.compile("([\\p{IsHan}A-Za-z][\\p{IsHan}A-Za-z0-9_\\-]{1,30})\\s*[:：]?\\s*([0-9]+(?:\\.[0-9]+)?)([a-zA-Z%℃°]+)");
 Matcher valueMatcher = valuePattern.matcher(content);
 while (valueMatcher.find()) {
 ProcessParameter p = new ProcessParameter();
 p.setWorkspaceId(workspaceId);
 p.setProcessDocumentId(doc.getId());
 p.setParameterName(valueMatcher.group(1));
 p.setParameterValue(valueMatcher.group(2));
 p.setUnit(valueMatcher.group(3));
 p.setSourceText(valueMatcher.group(0));
 p.setConfidence(new BigDecimal("0.65"));
 list.add(p);
 }

 return list.stream()
 .collect(Collectors.toMap(
 x -> (x.getParameterName() + "|" + nvl(x.getParameterValue()) + "|" + nvl(x.getUnit())),
 x -> x,
 (a, b) -> a,
 LinkedHashMap::new
 ))
 .values()
 .stream()
 .limit(200)
 .collect(Collectors.toList());
 }

 private ProcessParameterDTO toDTO(ProcessParameter p) {
 ProcessParameterDTO dto = new ProcessParameterDTO();
 dto.setId(p.getId());
 dto.setProcessDocumentId(p.getProcessDocumentId());
 dto.setProcessStep(p.getProcessStep());
 dto.setParameterName(p.getParameterName());
 dto.setParameterValue(p.getParameterValue());
 dto.setMinValue(p.getMinValue());
 dto.setMaxValue(p.getMaxValue());
 dto.setUnit(p.getUnit());
 dto.setSourceText(p.getSourceText());
 dto.setConfidence(p.getConfidence());
 return dto;
 }

 private String toEmbeddingString(List<Float> embedding) {
 StringBuilder sb = new StringBuilder("[");
 for (int i =0; i < embedding.size(); i++) {
 if (i >0) sb.append(',');
 sb.append(embedding.get(i));
 }
 sb.append(']');
 return sb.toString();
 }

 private String nvl(String s) {
 return s == null ? "" : s;
 }
}

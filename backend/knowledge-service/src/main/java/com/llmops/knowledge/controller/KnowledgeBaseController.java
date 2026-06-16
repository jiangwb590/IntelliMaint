package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.*;
import com.llmops.knowledge.entity.DocumentChunk;
import com.llmops.knowledge.service.CosStorageService;
import com.llmops.knowledge.service.KnowledgeBaseService;
import com.llmops.knowledge.service.KnowledgeSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * 知识库控制器
 */
@RestController
@RequestMapping("/knowledge-bases")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;
    private final CosStorageService cosStorageService;
    private final KnowledgeSyncService knowledgeSyncService;

    /**
     * 创建知识库
     */
    @PostMapping
    public Result<KnowledgeBaseDTO> createKnowledgeBase(
            @RequestBody KnowledgeBaseDTO dto,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(knowledgeBaseService.createKnowledgeBase(dto, UUID.fromString(userId)));
    }

    /**
     * 更新知识库
     */
    @PutMapping("/{id}")
    public Result<KnowledgeBaseDTO> updateKnowledgeBase(
            @PathVariable String id,
            @RequestBody KnowledgeBaseDTO dto) {
        return Result.success(knowledgeBaseService.updateKnowledgeBase(UUID.fromString(id), dto));
    }

    /**
     * 删除知识库
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteKnowledgeBase(@PathVariable String id) {
        knowledgeBaseService.deleteKnowledgeBase(UUID.fromString(id));
        return Result.success();
    }

    /**
     * 获取知识库详情
     */
    @GetMapping("/{id}")
    public Result<KnowledgeBaseDTO> getKnowledgeBase(@PathVariable String id) {
        return Result.success(knowledgeBaseService.getKnowledgeBase(UUID.fromString(id)));
    }

    /**
     * 获取工作空间的知识库列表
     */
    @GetMapping
    public Result<Page<KnowledgeBaseDTO>> listKnowledgeBases(
            @RequestParam String workspaceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return Result.success(knowledgeBaseService.listKnowledgeBases(UUID.fromString(workspaceId), pageable));
    }

    /**
     * 上传文档
     */
    @PostMapping("/{id}/documents")
    public Result<UploadResultDTO> uploadDocument(
            @PathVariable String id,
            @RequestParam("file") MultipartFile file,
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(required = false, defaultValue = "auto") String segmentMode,
            @RequestParam(required = false, defaultValue = "1000") Integer chunkSize,
            @RequestParam(required = false, defaultValue = "200") Integer chunkOverlap,
            @RequestParam(required = false) String separator,
            @RequestParam(required = false, defaultValue = "1000") Integer maxLength) {
        
        // 构建分段配置
        DocumentProcessConfig config = new DocumentProcessConfig();
        config.setSegmentMode(segmentMode);
        config.setChunkSize(chunkSize);
        config.setChunkOverlap(chunkOverlap);
        config.setSeparator(separator);
        config.setMaxLength(maxLength);
        
        return Result.success(knowledgeBaseService.uploadDocument(
                UUID.fromString(id), file, UUID.fromString(userId), config));
    }

    /**
     * 获取文档列表
     */
    @GetMapping("/{id}/documents")
    public Result<Page<DocumentDTO>> listDocuments(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return Result.success(knowledgeBaseService.listDocuments(UUID.fromString(id), pageable));
    }

    /**
     * 删除文档
     */
    @DeleteMapping("/{id}/documents/{documentId}")
    public Result<Void> deleteDocument(
            @PathVariable String id,
            @PathVariable String documentId) {
        knowledgeBaseService.deleteDocument(UUID.fromString(documentId));
        return Result.success();
    }

    /**
     * 搜索知识库
     */
    @PostMapping("/{id}/search")
    public Result<List<SearchResultDTO>> search(
            @PathVariable String id,
            @RequestBody SearchRequest request) {
        return Result.success(knowledgeBaseService.search(UUID.fromString(id), request));
    }

    /**
     * 批量搜索多个知识库
     */
    @PostMapping("/batch-search")
    public Result<List<SearchResultDTO>> batchSearch(
            @RequestParam("knowledgeBaseIds") List<String> knowledgeBaseIds,
            @RequestParam("query") String query,
            @RequestParam(value = "topK", defaultValue = "5") int topK) {
        List<UUID> ids = knowledgeBaseIds.stream()
                .map(UUID::fromString)
                .toList();
        return Result.success(knowledgeBaseService.batchSearch(ids, query, topK));
    }

    /**
     * 获取文档分片列表
     */
    @GetMapping("/{id}/documents/{documentId}/chunks")
    public Result<Page<DocumentChunk>> listDocumentChunks(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return Result.success(knowledgeBaseService.listDocumentChunks(
                UUID.fromString(id), UUID.fromString(documentId), pageable));
    }

    /**
     * 获取单个分片详情
     */
    @GetMapping("/{id}/documents/{documentId}/chunks/{chunkId}")
    public Result<DocumentChunk> getDocumentChunk(
            @PathVariable String id,
            @PathVariable String documentId,
            @PathVariable String chunkId) {
        return Result.success(knowledgeBaseService.getDocumentChunk(
                UUID.fromString(id), UUID.fromString(documentId), UUID.fromString(chunkId)));
    }

    /**
     * 创建分片
     */
    @PostMapping("/{id}/documents/{documentId}/chunks")
    public Result<DocumentChunk> createDocumentChunk(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestBody UpdateChunkRequest request) {
        return Result.success(knowledgeBaseService.createDocumentChunk(
                UUID.fromString(id), UUID.fromString(documentId), request));
    }

    /**
     * 更新分片内容
     */
    @PutMapping("/{id}/documents/{documentId}/chunks/{chunkId}")
    public Result<DocumentChunk> updateDocumentChunk(
            @PathVariable String id,
            @PathVariable String documentId,
            @PathVariable String chunkId,
            @RequestBody UpdateChunkRequest request) {
        return Result.success(knowledgeBaseService.updateDocumentChunk(
                UUID.fromString(id), UUID.fromString(documentId), UUID.fromString(chunkId), request));
    }

    /**
     * 删除分片
     */
    @DeleteMapping("/{id}/documents/{documentId}/chunks/{chunkId}")
    public Result<Void> deleteDocumentChunk(
            @PathVariable String id,
            @PathVariable String documentId,
            @PathVariable String chunkId) {
        knowledgeBaseService.deleteDocumentChunk(
                UUID.fromString(id), UUID.fromString(documentId), UUID.fromString(chunkId));
        return Result.success();
    }

    /**
     * 重新分片文档
     */
    @PostMapping("/{id}/documents/{documentId}/rechunk")
    public Result<Void> rechunkDocument(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestBody RechunkRequest request) {
        knowledgeBaseService.rechunkDocument(
                UUID.fromString(id), UUID.fromString(documentId), request);
        return Result.success();
    }

    /**
     * 重命名文档
     */
    @PutMapping("/{id}/documents/{documentId}/rename")
    public Result<Void> renameDocument(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestBody RenameDocumentRequest request) {
        knowledgeBaseService.renameDocument(UUID.fromString(documentId), request.getFileName());
        return Result.success();
    }

    /**
     * 上传知识库图标
     */
    @PostMapping("/upload-icon")
    public Result<UploadResultDTO> uploadIcon(@RequestParam("file") MultipartFile file) {
        String fileUrl = cosStorageService.uploadFile(file);
        return Result.success(UploadResultDTO.builder()
                .fileUrl(fileUrl)
                .fileName(file.getOriginalFilename())
                .fileSize(file.getSize())
                .status("completed")
                .message("图标上传成功")
                .build());
    }

    /**
     * 增量更新文档
     * 通过内容哈希检测变化，只更新变化的部分
     */
    @PostMapping("/{id}/documents/{documentId}/incremental-update")
    public Result<IncrementalUpdateResultDTO> incrementalUpdateDocument(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestBody IncrementalUpdateRequest request,
            @RequestHeader("X-User-Id") String userId) {
        return Result.success(knowledgeBaseService.incrementalUpdateDocument(
                UUID.fromString(id), 
                UUID.fromString(documentId), 
                request.getContent(),
                request.getConfig()));
    }

    /**
     * 检查文档是否需要更新
     */
    @GetMapping("/{id}/documents/{documentId}/needs-update")
    public Result<Boolean> checkNeedsUpdate(
            @PathVariable String id,
            @PathVariable String documentId,
            @RequestParam String contentHash) {
        return Result.success(knowledgeBaseService.checkNeedsUpdate(
                UUID.fromString(documentId), contentHash));
    }

    /**
     * 预览文档分块效果
     * 根据分块配置返回分块结果预览，不实际存储
     */
    @PostMapping("/preview-chunks")
    public Result<ChunkPreviewDTO> previewChunks(@RequestBody ChunkPreviewRequest request) {
        return Result.success(knowledgeBaseService.previewChunks(request));
    }

    /**
     * 同步文档到故障知识库
     */
    @PostMapping("/documents/{documentId}/sync-to-fault")
    public Result<Void> syncToFaultKnowledge(
            @RequestHeader("X-Workspace-Id") UUID workspaceId,
            @PathVariable UUID documentId,
            @RequestParam(required = false) UUID equipmentId) {
        knowledgeSyncService.syncDocumentToFaultKnowledge(workspaceId, documentId, equipmentId);
        return Result.success();
    }
}

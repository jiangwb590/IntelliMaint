import { get, post, put, del } from './api'
import { useAuthStore } from '@/store/authStore'
import type { KnowledgeBase, Document, DocumentChunk, PaginatedResponse, PageRequest } from '@/types'

export const knowledgeApi = {
  // 获取知识库列表
  getKnowledgeBases: (params?: PageRequest & { workspaceId?: string }) => {
    const workspaceId = params?.workspaceId || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      throw new Error('Workspace ID is required')
    }
    return get<PaginatedResponse<KnowledgeBase>>('/knowledge-bases', { ...params, workspaceId })
  },

  // 获取知识库详情
  getKnowledgeBase: (id: string) =>
    get<KnowledgeBase>(`/knowledge-bases/${id}`),

  // 创建知识库
  createKnowledgeBase: (data: Partial<KnowledgeBase>) => {
    const workspaceId = data.workspaceId || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      throw new Error('Workspace ID is required')
    }
    return post<KnowledgeBase>('/knowledge-bases', { ...data, workspaceId })
  },

  // 更新知识库
  updateKnowledgeBase: (id: string, data: Partial<KnowledgeBase>) =>
    put<KnowledgeBase>(`/knowledge-bases/${id}`, data),

  // 删除知识库
  deleteKnowledgeBase: (id: string) =>
    del<void>(`/knowledge-bases/${id}`),

  // 获取文档列表
  getDocuments: (knowledgeBaseId: string, params?: PageRequest) =>
    get<PaginatedResponse<Document>>(`/knowledge-bases/${knowledgeBaseId}/documents`, params),

  // 上传文档
  uploadDocument: async (
    knowledgeBaseId: string,
    file: File,
    onProgress?: (progress: number) => void,
    config?: {
      segmentMode?: 'auto' | 'custom'
      chunkSize?: number
      chunkOverlap?: number
      separator?: string
      maxLength?: number
    }
  ) => {
    const formData = new FormData()
    formData.append('file', file)
    
    // 添加分段配置参数
    if (config) {
      if (config.segmentMode) formData.append('segmentMode', config.segmentMode)
      if (config.chunkSize) formData.append('chunkSize', config.chunkSize.toString())
      if (config.chunkOverlap) formData.append('chunkOverlap', config.chunkOverlap.toString())
      if (config.separator) formData.append('separator', config.separator)
      if (config.maxLength) formData.append('maxLength', config.maxLength.toString())
    }

    // 使用 axios 直接上传以支持进度监控
    const { default: api } = await import('./api')
    const response = await api.post(`/knowledge-bases/${knowledgeBaseId}/documents`, formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
      onUploadProgress: (progressEvent) => {
        if (onProgress && progressEvent.total) {
          const progress = Math.round((progressEvent.loaded * 100) / progressEvent.total)
          onProgress(progress)
        }
      },
    })
    return response.data
  },

  // 删除文档
  deleteDocument: (knowledgeBaseId: string, docId: string) =>
    del<void>(`/knowledge-bases/${knowledgeBaseId}/documents/${docId}`),

  // 检索知识库
  searchKnowledgeBase: (
    knowledgeBaseId: string, 
    query: string, 
    topK: number = 5,
    searchType: 'vector' | 'text' | 'hybrid' = 'hybrid',
    threshold: number = 0.0,
    vectorWeight: number = 0.6,
    rerankEnabled: boolean = false,
    rerankModel: string = 'default'
  ) =>
    post<any>(`/knowledge-bases/${knowledgeBaseId}/search`, { 
      query, 
      topK, 
      searchType, 
      threshold,
      vectorWeight,
      rerankEnabled,
      rerankModel
    }),

  // 获取文档分片列表
  getDocumentChunks: (knowledgeBaseId: string, documentId: string, params?: PageRequest) =>
    get<PaginatedResponse<DocumentChunk>>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/chunks`, params),

  // 获取单个分片详情
  getDocumentChunk: (knowledgeBaseId: string, documentId: string, chunkId: string) =>
    get<DocumentChunk>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/chunks/${chunkId}`),

  // 创建分片
  createDocumentChunk: (knowledgeBaseId: string, documentId: string, data: { content: string; keywords?: string[] }) =>
    post<DocumentChunk>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/chunks`, data),

  // 更新分片内容
  updateDocumentChunk: (knowledgeBaseId: string, documentId: string, chunkId: string, data: { content?: string; keywords?: string[]; enabled?: boolean }) =>
    put<DocumentChunk>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/chunks/${chunkId}`, data),

  // 删除分片
  deleteDocumentChunk: (knowledgeBaseId: string, documentId: string, chunkId: string) =>
    del<void>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/chunks/${chunkId}`),

  // 重新分片文档
  rechunkDocument: (knowledgeBaseId: string, documentId: string, config: {
    segmentMode: 'auto' | 'custom'
    chunkSize?: number
    chunkOverlap?: number
    separator?: string
    maxLength?: number
  }) =>
    post<void>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/rechunk`, config),

  // 重命名文档
  renameDocument: (knowledgeBaseId: string, documentId: string, fileName: string) =>
    put<void>(`/knowledge-bases/${knowledgeBaseId}/documents/${documentId}/rename`, { fileName }),

  // 上传知识库图标
  uploadIcon: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return post<{ fileUrl: string }>('/knowledge-bases/upload-icon', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    })
  },

  // 预览分块效果
  previewChunks: (data: {
    content: string
    segmentMode?: 'auto' | 'custom'
    chunkSize?: number
    chunkOverlap?: number
    separator?: string
    maxLength?: number
  }) =>
    post<ChunkPreviewResult>('/knowledge-bases/preview-chunks', data),

  // 同步文档到故障知识库
  syncToFaultKnowledge: (documentId: string, equipmentId?: string) =>
    post<void>(`/knowledge-bases/documents/${documentId}/sync-to-fault`, null, {
      params: { equipmentId }
    }),
}

// 分块预览结果类型
export interface ChunkPreviewResult {
  chunks: ChunkPreviewItem[]
  totalChunks: number
  totalChars: number
  avgChunkSize: number
  segmentMode: string
  configSummary: string
}

export interface ChunkPreviewItem {
  index: number
  content: string
  charCount: number
  tokenCount: number
}

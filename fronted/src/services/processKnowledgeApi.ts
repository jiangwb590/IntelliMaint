import api from './api';

export interface ProcessParameter {
  id: string;
  processDocumentId: string;
  processStep?: string;
  parameterName: string;
  parameterValue?: string;
  minValue?: number;
  maxValue?: number;
  unit?: string;
  sourceText?: string;
  confidence?: number;
}

export interface ProcessRagResult {
  chunkId: string;
  content: string;
  sourceType: string;
  sourceId: string;
  processDocumentId: string;
  title?: string;
  metadata?: Record<string, any>;
}

export const processKnowledgeApi = {
  upload(file: File) {
    const formData = new FormData();
    formData.append('file', file);
    return api.post('/process-knowledge/documents/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    }) as unknown as Promise<{ documentId: string; name: string; status: string }>;
  },

  extractParameters(documentId: string) {
    return api.post(`/process-knowledge/${documentId}/extract-parameters`) as unknown as Promise<ProcessParameter[]>;
  },

  listParameters(documentId: string) {
    return api.get(`/process-knowledge/${documentId}/parameters`) as unknown as Promise<ProcessParameter[]>;
  },

  search(query: string, processDocumentId?: string, topK = 5, searchType = 'hybrid') {
    return api.post('/process-knowledge/rag-search', { query, processDocumentId, topK, searchType }) as unknown as Promise<ProcessRagResult[]>;
  }
};

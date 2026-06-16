import api from './api';

export interface MultimodalDiagnosisRequest {
  equipmentId?: string;
  equipmentName?: string;
  description?: string;
  diagnosisType: 'image' | 'audio' | 'text';
  fileUrls?: string[];
  fileTypes?: string[];
}

export interface DiagnosisResult {
  diagnosisId: string;
  status: string;
  faultType: string;
  faultDescription: string;
  possibleCauses: Array<{
    cause: string;
    probability: number;
    explanation: string;
  }>;
  recommendedSolutions: Array<{
    solution: string;
    difficulty: string;
    estimatedTime: number;
    requiredTools: string[];
  }>;
  confidence: number;
  similarCases: Array<{
    caseId: string;
    title: string;
    similarity: number;
    resolution: string;
  }>;
  aiSuggestion: string;
  nextSteps: string[];
}

/**
 * 多模态诊断API服务
 */
export const multimodalDiagnosisApi = {
  /**
   * 上传诊断文件
   */
  uploadFiles: async (files: File[]): Promise<string[]> => {
    const formData = new FormData();
    files.forEach(file => formData.append('files', file));
    
    const response = await api.post('/multimodal-diagnosis/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
    return response.data || response;
  },

  /**
   * 执行多模态诊断
   */
  diagnose: async (request: MultimodalDiagnosisRequest): Promise<DiagnosisResult> => {
    return api.post('/multimodal-diagnosis/diagnose', request);
  },

  /**
   * 快速图片诊断
   */
  diagnoseImage: async (file: File, equipmentId?: string, description?: string): Promise<DiagnosisResult> => {
    const formData = new FormData();
    formData.append('file', file);
    if (equipmentId) formData.append('equipmentId', equipmentId);
    if (description) formData.append('description', description);
    
    return api.post('/multimodal-diagnosis/diagnose-image', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
  },

  /**
   * 快速语音诊断
   */
  diagnoseAudio: async (file: File, equipmentId?: string): Promise<DiagnosisResult> => {
    const formData = new FormData();
    formData.append('file', file);
    if (equipmentId) formData.append('equipmentId', equipmentId);
    
    return api.post('/multimodal-diagnosis/diagnose-audio', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
  }
};

export default multimodalDiagnosisApi;

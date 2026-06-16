import api from './api';

/**
 * AI知识工厂API服务
 */
export const knowledgeFactoryApi = {
  /**
   * 获取知识工厂统计数据
   */
  getStats: async () => {
    const response = await api.get('/knowledge-factory/stats');
    return response;
  },

  /**
   * 获取知识来源列表
   */
  getSources: async () => {
    const response = await api.get('/knowledge-factory/sources');
    return response;
  },

  /**
   * 获取AI处理结果
   */
  getProcessResults: async (status?: string, limit: number = 10) => {
    const response = await api.get('/knowledge-factory/process-results', {
      params: { status, limit }
    });
    return response;
  },

  /**
   * 获取生成的知识条目
   */
  getGeneratedKnowledge: async (type?: string, limit: number = 10) => {
    const response = await api.get('/knowledge-factory/generated', {
      params: { type, limit }
    });
    return response;
  },

  /**
   * 确认知识入库
   */
  confirmKnowledge: async (resultId: string) => {
    const response = await api.post(`/knowledge-factory/confirm/${resultId}`);
    return response;
  },

  /**
   * 忽略处理结果
   */
  ignoreResult: async (resultId: string) => {
    const response = await api.post(`/knowledge-factory/ignore/${resultId}`);
    return response;
  },

  /**
   * 获取SOP预览
   */
  getSopPreview: async (resultId: string) => {
    const response = await api.get(`/knowledge-factory/sop-preview/${resultId}`);
    return response;
  }
};

export default knowledgeFactoryApi;

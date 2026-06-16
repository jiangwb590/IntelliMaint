import api from './api';
import { useAuthStore } from '@/store/authStore';

/**
 * 效能统计API服务
 */
export const performanceApi = {
  /**
   * 获取效能看板统计数据
   */
  getStats: async (timeRange: string = 'week') => {
    const response = await api.get('/performance/stats', {
      params: { timeRange }
    });
    return response;
  },

  /**
   * 获取趋势数据
   */
  getTrend: async (metric: string, startDate: string, endDate: string) => {
    const response = await api.get('/performance/trend', {
      params: { metric, startDate, endDate }
    });
    return response;
  },

  /**
   * 获取设备健康概览
   */
  getEquipmentHealth: async () => {
    const response = await api.get('/performance/equipment-health');
    return response;
  },

  /**
   * 获取AI洞察 - LLM生成需要较长超时
   */
  getAiInsights: async () => {
    const response = await api.get('/performance/ai-insights', {
      timeout: 120000,  // LLM调用需要120秒超时
    });
    return response;
  },

  /**
   * 获取故障热力图数据
   */
  getFaultHeatmap: async (startDate: string, endDate: string) => {
    const response = await api.get('/performance/heatmap', {
      params: { startDate, endDate }
    });
    return response;
  }
};

/**
 * 设备管理API服务
 */
export const equipmentApi = {
  /**
   * 获取设备列表
   */
  list: async () => {
    return await api.get('/equipment');
  },

  /**
   * 获取设备详情
   */
  get: async (id: string) => {
    return await api.get(`/equipment/${id}`);
  },

  /**
   * 创建设备
   */
  create: async (data: any) => {
    return await api.post('/equipment', data);
  },

  /**
   * 更新设备
   */
  update: async (id: string, data: any) => {
    return await api.put(`/equipment/${id}`, data);
  },

  /**
   * 删除设备
   */
  delete: async (id: string) => {
    return await api.delete(`/equipment/${id}`);
  },

  /**
   * Excel批量导入设备
   */
  importFromExcel: async (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return await api.post('/equipment/import', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    });
  },

  /**
   * 下载导入模板
   */
  downloadTemplate: async () => {
    // 从store获取认证信息
    const { token, user, workspaceId } = useAuthStore.getState();
    const effectiveWorkspaceId = (workspaceId && workspaceId !== user?.id) 
      ? workspaceId 
      : '00000000-0000-0000-0000-000000000001';
    
    // 使用原生fetch避免axios拦截器干扰blob响应
    const response = await fetch('/api/v1/equipment/import/template', {
      method: 'GET',
      headers: {
        'Authorization': token ? `Bearer ${token}` : '',
        'X-User-Id': user?.id || '',
        'X-Workspace-Id': effectiveWorkspaceId,
      },
    });
    
    if (!response.ok) {
      throw new Error('下载模板失败');
    }
    
    return await response.blob();
  },

  /**
   * MES系统数据同步
   */
  syncFromMES: async (equipmentList: any[]) => {
    return await api.post('/equipment/sync', equipmentList);
  }
};

/**
 * 传感器数据API服务
 */
export const sensorDataApi = {
  /**
   * 接收单条传感器数据
   */
  receive: async (data: any) => {
    return await api.post('/sensor-data', data);
  },

  /**
   * 批量接收传感器数据
   */
  batchReceive: async (data: { equipment: string; dataSource?: string; sensors: any[] }) => {
    return await api.post('/sensor-data/batch', data);
  },

  /**
   * 获取设备最新传感器数据
   */
  getLatest: async (equipmentId: string) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/latest`);
  },

  /**
   * 获取传感器历史数据
   */
  getHistory: async (equipmentId: string, start?: string, end?: string) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/history`, {
      params: { start, end }
    });
  },

  /**
   * 获取传感器趋势数据
   */
  getTrends: async (equipmentId: string, params: {
    start?: string;
    end?: string;
    interval?: '1min' | '5min' | '15min' | '1hour' | '6hour' | '1day';
    sensorTypes?: string[];
  } = {}) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/trends`, {
      params: {
        start: params.start,
        end: params.end,
        interval: params.interval || '1hour',
        sensorTypes: params.sensorTypes?.join(',')
      }
    });
  },

  /**
   * 获取传感器统计概览
   */
  getStatistics: async (equipmentId: string, start?: string, end?: string) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/statistics`, {
      params: { start, end }
    });
  },

  /**
   * 获取异常数据列表
   */
  getAbnormal: async (hours: number = 24) => {
    return await api.get('/sensor-data/abnormal', { params: { hours } });
  },

  /**
   * 获取设备健康评分
   */
  getHealthScore: async (equipmentId: string) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/health-score`);
  },

  /**
   * 获取设备健康趋势
   */
  getHealthTrend: async (equipmentId: string, days: number = 30) => {
    return await api.get(`/sensor-data/equipment/${equipmentId}/health-trend`, {
      params: { days }
    });
  }
};

export default performanceApi;

/**
 * 数据源适配器API服务
 */
export const adapterApi = {
  /**
   * 获取支持的适配器类型
   */
  getTypes: async () => {
    return await api.get('/sensor-adapters/types');
  },

  /**
   * 获取适配器列表
   */
  list: async () => {
    return await api.get('/sensor-adapters');
  },

  /**
   * 获取适配器详情
   */
  get: async (id: string) => {
    return await api.get(`/sensor-adapters/${id}`);
  },

  /**
   * 创建适配器
   */
  create: async (data: any) => {
    return await api.post('/sensor-adapters', data);
  },

  /**
   * 更新适配器
   */
  update: async (id: string, data: any) => {
    return await api.put(`/sensor-adapters/${id}`, data);
  },

  /**
   * 删除适配器
   */
  delete: async (id: string) => {
    return await api.delete(`/sensor-adapters/${id}`);
  },

  /**
   * 启动适配器
   */
  start: async (id: string) => {
    return await api.post(`/sensor-adapters/${id}/start`);
  },

  /**
   * 停止适配器
   */
  stop: async (id: string) => {
    return await api.post(`/sensor-adapters/${id}/stop`);
  },

  /**
   * 获取适配器状态
   */
  getStatus: async (id: string) => {
    return await api.get(`/sensor-adapters/${id}/status`);
  },

  /**
   * 获取所有适配器状态
   */
  getAllStatus: async () => {
    return await api.get('/sensor-adapters/status');
  }
};

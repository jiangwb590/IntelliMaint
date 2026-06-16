import api, { get, post, put, del } from './api';

// ================== 类型定义 ==================

/** 告警记录 */
export interface AlertRecord {
  id: string;
  equipmentId: string;
  alertLevel: string;
  alertType: string;
  title: string;
  message: string;
  notificationStatus: string;
  acknowledged: boolean;
  acknowledgedBy?: string;
  acknowledgedAt?: string;
  ruleId?: string;
  predictionResultId?: string;
  workOrderId?: string;
  suppressed: boolean;
  suppressedReason?: string;
  suppressedByAlertId?: string;
  alertGroupId?: string;
  escalatedFromId?: string;
  escalatedAt?: string;
  correlationId?: string;
  createdAt: string;
}

/** 风险矩阵单元格 */
export interface RiskMatrixCell {
  impact: number;
  probabilityRange: string;
  equipmentCount: number;
  alertCount: number;
  equipmentIds: string[];
}

/** 高风险设备 */
export interface HighRiskEquipment {
  equipmentId: string;
  faultProbability: number;
  impactLevel: number;
  riskScore: number;
}

/** 风险矩阵数据 */
export interface RiskMatrixData {
  matrix: RiskMatrixCell[];
  highRiskEquipment: HighRiskEquipment[];
}

/** 告警组 */
export interface AlertGroup {
  id: string;
  equipmentId: string;
  groupKey: string;
  alertCount: number;
  highestLevel: string;
  alertTypes: string;
  summary: string;
  resolved: boolean;
  timeWindowStart?: string;
  timeWindowEnd?: string;
  updatedAt?: string;
  createdAt: string;
}

/** 告警组详情 */
export interface AlertGroupDetail extends AlertGroup {
  alerts: AlertRecord[];
}

/** 抑制策略配置 */
export interface AlertSuppressionConfig {
  id: string;
  name: string;
  suppressionType: 'COOLDOWN' | 'DEDUP' | 'ESCALATION';
  configJson: string;
  enabled: boolean;
  priority: number;
  updatedAt?: string;
  createdAt: string;
}

/** 告警趋势数据点 */
export interface AlertTrendPoint {
  date: string;
  info: number;
  warning: number;
  critical: number;
  emergency: number;
}

/** 增强告警统计 */
export interface EnhancedAlertStats {
  levelDistribution: Record<string, number>;
  total: number;
  unacknowledgedCount: number;
  suppressedCount: number;
  activeGroupCount: number;
  avgAckTimeMinutes: number;
  stormDetected: boolean;
  topEquipmentByAlerts: Array<{ equipmentId: string; alertCount: number }>;
  levelTrend: Record<string, Record<string, number>>;
}

/** 告警级别标签和颜色 */
export const ALERT_LEVEL_LABELS: Record<string, string> = {
  info: '提示',
  warning: '警告',
  critical: '严重',
  emergency: '紧急',
};

export const ALERT_LEVEL_COLORS: Record<string, string> = {
  info: '#1890ff',
  warning: '#faad14',
  critical: '#ff4d4f',
  emergency: '#cf1322',
};

/** 抑制类型标签 */
export const SUPPRESSION_TYPE_LABELS: Record<string, string> = {
  COOLDOWN: '冷却抑制',
  DEDUP: '去重抑制',
  ESCALATION: '自动升级',
};

// ================== 预测阈值配置 ==================

export interface PredictionThresholdConfig {
  id?: string
  workspaceId?: string
  equipmentType: string
  // 风险等级边界
  riskCriticalThreshold?: number | null
  riskHighThreshold?: number | null
  riskMediumThreshold?: number | null
  faultWeight?: number | null
  anomalyWeight?: number | null
  // 规则引擎评分
  nearThresholdScore?: number | null
  risingTrendScore?: number | null
  distanceRatioThreshold?: number | null
  distanceRatioScore?: number | null
  overLimitScore?: number | null
  // 历史与健康因素
  histFaultCountThreshold?: number | null
  histFaultScore?: number | null
  recentFaultMultiplier?: number | null
  healthScoreThreshold?: number | null
  healthScorePenaltyMultiplier?: number | null
  // 故障类型推断 & 剩余寿命
  vibrationFaultThreshold?: number | null
  temperatureFaultThreshold?: number | null
  currentFaultThreshold?: number | null
  faultTypeProbThreshold?: number | null
  baseLifetimeHours?: number | null
  // 异常检测
  zscoreHighThreshold?: number | null
  zscoreHighScore?: number | null
  zscoreMediumThreshold?: number | null
  zscoreMediumScore?: number | null
  nearThresholdAnomalyScore?: number | null
  // 特征工程
  nearThresholdRatio?: number | null
  trendRisingThreshold?: number | null
  trendFallingThreshold?: number | null
  featureLookbackHours?: number | null
  description?: string | null
  updatedAt?: string | null
}

// ================== 预测性维护API ==================

export const predictionApi = {
  predict: async (equipmentId: string) => {
    return await post<any>(`/prediction/equipment/${equipmentId}`);
  },

  predictBatch: async (equipmentIds: string[]) => {
    return await post<any>('/prediction/batch', equipmentIds);
  },

  getLatest: async (equipmentId: string) => {
    return await get<any>(`/prediction/equipment/${equipmentId}/latest`);
  },

  getHistory: async (equipmentId: string, days: number = 7) => {
    return await get<any>(`/prediction/equipment/${equipmentId}/history?days=${days}`);
  },

  getHighRiskEquipment: async (hours: number = 24) => {
    return await get<any>(`/prediction/high-risk?hours=${hours}`);
  },

  getStatistics: async (hours: number = 24) => {
    return await get<any>(`/prediction/statistics?hours=${hours}`);
  },

  /** 获取模型就绪状态（冷启动） */
  getModelReadiness: async () => {
    return await get<any>('/prediction/model-readiness');
  },

  /** 获取预测阈值配置列表 */
  getPredictionThresholdConfigs: async () => {
    return await get<PredictionThresholdConfig[]>('/prediction/threshold-config');
  },

  /** 获取指定设备类型的预测阈值配置 */
  getPredictionThresholdConfig: async (equipmentType: string) => {
    return await get<PredictionThresholdConfig>(`/prediction/threshold-config/${encodeURIComponent(equipmentType)}`);
  },

  /** 更新预测阈值配置（仅更新非null字段） */
  updatePredictionThresholdConfig: async (equipmentType: string, data: Partial<PredictionThresholdConfig>) => {
    return await put(`/prediction/threshold-config/${encodeURIComponent(equipmentType)}`, data);
  },

  /** 创建预测阈值配置 */
  createPredictionThresholdConfig: async (data: Partial<PredictionThresholdConfig> & { equipmentType: string }) => {
    return await post<PredictionThresholdConfig>('/prediction/threshold-config', data);
  },

  /** 删除预测阈值配置（不允许删除DEFAULT） */
  deletePredictionThresholdConfig: async (equipmentType: string) => {
    return await del(`/prediction/threshold-config/${encodeURIComponent(equipmentType)}`);
  },
};

// ================== 预警管理API ==================

export const alertApi = {
  /** 获取预警列表 */
  list: async (params?: { level?: string; start?: string; end?: string; suppressed?: boolean }) => {
    return await get<AlertRecord[]>('/alerts', params);
  },

  /** 获取未确认预警 */
  getUnacknowledged: async () => {
    return await get<AlertRecord[]>('/alerts/unacknowledged');
  },

  /** 获取预警详情 */
  get: async (id: string) => {
    return await get<AlertRecord>(`/alerts/${id}`);
  },

  /** 确认预警 */
  acknowledge: async (id: string, acknowledgedBy?: string) => {
    return await post<void>(`/alerts/${id}/acknowledge`, { acknowledgedBy });
  },

  /** 批量确认 */
  batchAcknowledge: async (ids: string[]) => {
    return await post<void>('/alerts/batch-acknowledge', ids);
  },

  /** 获取预警统计 */
  getStatistics: async (days: number = 7) => {
    return await get<any>(`/alerts/statistics?days=${days}`);
  },

  /** 获取增强统计 */
  getEnhancedStats: async (days: number = 7) => {
    return await get<EnhancedAlertStats>(`/alerts/statistics/enhanced?days=${days}`);
  },

  /** 获取告警趋势 */
  getAlertTrend: async (days: number = 7) => {
    return await get<AlertTrendPoint[]>(`/alerts/trend?days=${days}`);
  },

  /** 获取风险矩阵 */
  getRiskMatrix: async (days: number = 7) => {
    return await get<RiskMatrixData>(`/alerts/risk-matrix?days=${days}`);
  },

  /** 获取被抑制告警 */
  getSuppressedAlerts: async () => {
    return await get<AlertRecord[]>('/alerts/suppressed');
  },

  /** 手动升级告警 */
  escalateAlert: async (id: string, toLevel: string) => {
    return await post<AlertRecord>(`/alerts/${id}/escalate`, { toLevel });
  },

  // ---- 抑制策略 ----

  /** 获取抑制策略列表 */
  getSuppressionConfigs: async () => {
    return await get<AlertSuppressionConfig[]>('/alerts/suppression-configs');
  },

  /** 创建抑制策略 */
  createSuppressionConfig: async (data: Partial<AlertSuppressionConfig>) => {
    return await post<AlertSuppressionConfig>('/alerts/suppression-configs', data);
  },

  /** 更新抑制策略 */
  updateSuppressionConfig: async (id: string, data: Partial<AlertSuppressionConfig>) => {
    return await put<AlertSuppressionConfig>(`/alerts/suppression-configs/${id}`, data);
  },

  /** 删除抑制策略 */
  deleteSuppressionConfig: async (id: string) => {
    return await del<void>(`/alerts/suppression-configs/${id}`);
  },

  // ---- 告警组 ----

  /** 获取告警组列表 */
  getAlertGroups: async (activeOnly: boolean = true) => {
    return await get<AlertGroup[]>(`/alerts/groups?activeOnly=${activeOnly}`);
  },

  /** 获取告警组详情 */
  getAlertGroupDetail: async (id: string) => {
    return await get<AlertGroupDetail>(`/alerts/groups/${id}`);
  },

  /** 处理告警组 */
  resolveAlertGroup: async (id: string) => {
    return await post<AlertGroup>(`/alerts/groups/${id}/resolve`);
  },

  // ---- 规则 ----

  listRules: async () => {
    return await get<any>('/alerts/rules');
  },

  createRule: async (data: any) => {
    return await post<any>('/alerts/rules', data);
  },

  updateRule: async (id: string, data: any) => {
    return await put<any>(`/alerts/rules/${id}`, data);
  },

  deleteRule: async (id: string) => {
    return await del<any>(`/alerts/rules/${id}`);
  }
};

export default predictionApi;

import { get, post } from './api';

// ================== 类型定义 ==================

/** 退化阶段 */
export type DegradationPhase =
  | 'NORMAL'
  | 'MILD_DEGRADATION'
  | 'MODERATE_DEGRADATION'
  | 'SEVERE_DEGRADATION'
  | 'FAULT';

/** 退化阶段标签 */
export const DEGRADATION_PHASE_LABELS: Record<string, string> = {
  NORMAL: '正常',
  MILD_DEGRADATION: '轻微退化',
  MODERATE_DEGRADATION: '中度退化',
  SEVERE_DEGRADATION: '严重退化',
  FAULT: '故障',
};

/** 退化阶段颜色 */
export const DEGRADATION_PHASE_COLORS: Record<string, string> = {
  NORMAL: '#10b981',
  MILD_DEGRADATION: '#f59e0b',
  MODERATE_DEGRADATION: '#f97316',
  SEVERE_DEGRADATION: '#ef4444',
  FAULT: '#991b1b',
};

/** 退化轨迹快照点 */
export interface SnapshotPoint {
  time: string;
  healthScore: number | null;
  faultProbability: number | null;
  anomalyScore: number | null;
  degradationRate: number | null;
  phase: string;
}

/** 事件标注 */
export interface EventAnnotation {
  time: string;
  type: string;
  title: string;
  severity: string;
  healthScoreAtEvent: number | null;
}

/** 多参数趋势数据点 */
export interface ParamDataPoint {
  time: string;
  value: number | null;
  isAbnormal: boolean | null;
}

/** 多参数趋势 */
export interface ParamTrend {
  sensorType: string;
  label: string;
  unit: string;
  dataPoints: ParamDataPoint[];
}

/** 阶段转换 */
export interface PhaseTransition {
  fromPhase: string;
  toPhase: string;
  transitionTime: string;
  triggerEvent: string;
}

/** RUL置信区间 */
export interface RULConfidenceInterval {
  lower: number | null;
  upper: number | null;
}

/** 退化轨迹完整数据 */
export interface DegradationTrajectory {
  equipmentId: string;
  equipmentCode: string;
  equipmentName: string;
  currentPhase: DegradationPhase;
  currentPhaseLabel: string;
  degradationRate: number | null;
  remainingUsefulLifeHours: number | null;
  rulConfidenceInterval: RULConfidenceInterval | null;
  snapshots: SnapshotPoint[];
  events: EventAnnotation[];
  multiParamTrends: ParamTrend[];
  phaseTransitions: PhaseTransition[];
}

/** 退化概要 */
export interface DegradationSummary {
  equipmentId: string;
  equipmentName: string;
  equipmentCode: string;
  currentPhase: DegradationPhase;
  currentPhaseLabel: string;
  currentHealthScore: number | null;
  degradationRate: number | null;
  remainingUsefulLifeHours: number | null;
  rulConfidenceLower: number | null;
  rulConfidenceUpper: number | null;
  daysInCurrentPhase: number;
  dominantSensorType: string | null;
  dominantSensorTrend: string | null;
}

/** RUL预测 */
export interface RULProjection {
  remainingUsefulLifeHours: number | null;
  confidenceLower: number | null;
  confidenceUpper: number | null;
  healthScore: number | null;
  degradationRate: number | null;
}

/** 退化速率数据 */
export interface DegradationRateData {
  currentRate: number | null;
  rateHistory: Array<{
    time: string;
    rate: number | null;
    healthScore: number | null;
  }>;
}

/** 事件类型标签 */
export const EVENT_TYPE_LABELS: Record<string, string> = {
  ALERT: '告警',
  MAINTENANCE: '维护',
  FAULT: '故障',
  PHASE_CHANGE: '阶段变化',
  THRESHOLD_BREACH: '阈值突破',
};

export const EVENT_TYPE_COLORS: Record<string, string> = {
  ALERT: '#faad14',
  MAINTENANCE: '#1890ff',
  FAULT: '#ff4d4f',
  PHASE_CHANGE: '#722ed1',
  THRESHOLD_BREACH: '#eb2f96',
};

// ================== API ==================

export const degradationApi = {
  /** 获取完整退化轨迹 */
  getTrajectory: async (equipmentId: string, days: number = 30) => {
    return await get<DegradationTrajectory>(
      `/degradation/equipment/${equipmentId}/trajectory?days=${days}`
    );
  },

  /** 获取退化概要 */
  getSummary: async (equipmentId: string) => {
    return await get<DegradationSummary>(
      `/degradation/equipment/${equipmentId}/summary`
    );
  },

  /** 获取退化速率 */
  getRate: async (equipmentId: string, days: number = 14) => {
    return await get<DegradationRateData>(
      `/degradation/equipment/${equipmentId}/rate?days=${days}`
    );
  },

  /** 获取RUL预测 */
  getRUL: async (equipmentId: string) => {
    return await get<RULProjection>(
      `/degradation/equipment/${equipmentId}/rul`
    );
  },

  /** 获取事件标注 */
  getEvents: async (equipmentId: string, days: number = 30) => {
    return await get<EventAnnotation[]>(
      `/degradation/equipment/${equipmentId}/events?days=${days}`
    );
  },

  /** 获取多参数退化对比 */
  getMultiParam: async (
    equipmentId: string,
    sensorTypes?: string[],
    days: number = 7
  ) => {
    const params = new URLSearchParams();
    params.set('days', days.toString());
    if (sensorTypes?.length) {
      sensorTypes.forEach(t => params.append('sensorTypes', t));
    }
    return await get<ParamTrend[]>(
      `/degradation/equipment/${equipmentId}/multi-param?${params}`
    );
  },

  /** 手动触发退化快照 */
  captureSnapshot: async (equipmentId: string) => {
    return await post<any>(`/degradation/equipment/${equipmentId}/snapshot`);
  },

  /** 工作空间退化概览 */
  getWorkspaceOverview: async () => {
    return await get<any>('/degradation/workspace/overview');
  },
};

export default degradationApi;

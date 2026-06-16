import api from './api';

// ==================== 类型定义 ====================

export interface SensorPosition {
  id?: string;
  sensorCode: string;
  sensorName?: string;
  sensorType?: string;
  positionX: number;
  positionY: number;
  zoneName?: string;
  displayRadius?: number;
  sortOrder?: number;
}

export interface SensorReadingWithPosition {
  sensorCode: string;
  sensorName: string;
  sensorType: string;
  value: number | null;
  unit: string;
  thresholdMin: number | null;
  thresholdMax: number | null;
  isAbnormal: boolean;
  positionX: number;
  positionY: number;
  zoneName?: string;
  displayRadius: number;
}

export interface ZoneSummary {
  zoneName: string;
  sensorCount: number;
  abnormalCount: number;
  avgValue: number;
  status: 'NORMAL' | 'WARNING' | 'CRITICAL';
}

export interface TwinViewData {
  equipmentId: string;
  equipmentName: string;
  equipmentCode: string;
  healthScore: number | null;
  healthStatus: string;
  sensors: SensorReadingWithPosition[];
  zones: ZoneSummary[];
}

export interface BatchPositionRequest {
  equipmentId: string;
  positions: SensorPosition[];
}

// ==================== API ====================

export const digitalTwinApi = {
  /** 获取设备数字孪生视图 */
  getTwinView: (equipmentId: string) =>
    api.get<TwinViewData>(`/digital-twin/${equipmentId}`),

  /** 获取传感器位置配置 */
  getPositions: (equipmentId: string) =>
    api.get<SensorPosition[]>(`/digital-twin/${equipmentId}/positions`),

  /** 批量设置传感器位置 */
  setPositions: (data: BatchPositionRequest) =>
    api.put<SensorPosition[]>('/digital-twin/positions', data),
};

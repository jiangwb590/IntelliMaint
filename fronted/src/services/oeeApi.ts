import api from './api';

export interface OeeGaugeData {
  oeeRate: number;
  availabilityRate: number;
  performanceRate: number;
  qualityRate: number;
  plannedProductionTime: number;
  unplannedDowntime: number;
  actualRunTime: number;
  totalCount: number;
  goodCount: number;
  defectCount: number;
}

export interface OeeTrendPoint {
  date: string;
  oeeRate: number;
  availabilityRate: number;
  performanceRate: number;
  qualityRate: number;
}

export interface EquipmentOeeComparison {
  equipmentId: string;
  equipmentName: string;
  equipmentCode: string;
  oeeRate: number;
  availabilityRate: number;
  performanceRate: number;
  qualityRate: number;
}

export interface OeeOverview {
  avgOee: number;
  avgAvailability: number;
  avgPerformance: number;
  avgQuality: number;
  equipmentCount: number;
  equipmentList: EquipmentOeeComparison[];
}

export const oeeApi = {
  getEquipmentOee: (equipmentId: string, date?: string) =>
    api.get<OeeGaugeData>(`/performance/oee/${equipmentId}`, { params: { date } }),

  getOverview: () =>
    api.get<OeeOverview>('/performance/oee/overview'),

  getTrend: (equipmentId: string, startDate: string, endDate: string) =>
    api.get<OeeTrendPoint[]>('/performance/oee/trend', { params: { equipmentId, startDate, endDate } }),

  getComparison: () =>
    api.get<OeeOverview>('/performance/oee/comparison'),

  calculateOee: (equipmentId: string, date?: string) =>
    api.post<string>('/performance/oee/calculate', null, { params: { equipmentId, date } }),
};

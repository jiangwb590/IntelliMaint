import { get, post, put, del } from './api';

// ==================== 类型定义 ====================

export interface WorkshopDTO {
  id: string;
  name: string;
  workshopCode: string;
  description: string;
  floorCount: number;
  totalEquipment: number;
  sortOrder: number;
}

export interface FloorDTO {
  id: string;
  workshopId: string;
  name: string;
  floorNumber: number;
  floorPlanWidth: number;
  floorPlanHeight: number;
  equipmentCount: number;
  sortOrder: number;
}

export interface EquipmentMarkerDTO {
  positionId: string;
  equipmentId: string;
  equipmentCode: string;
  equipmentName: string;
  markerType: string;
  positionX: number;
  positionY: number;
  markerSize: number;
  rotation: number;
  zoneLabel: string;
  healthScore: number | null;
  healthLevel: string | null;
  status: string;
  faultCount: number;
  hasActiveAlert: boolean;
}

export interface MapStatistics {
  totalEquipment: number;
  healthyCount: number;
  warningCount: number;
  criticalCount: number;
  activeAlerts: number;
}

export interface FactoryMapViewDTO {
  workshopId: string;
  workshopName: string;
  floorId: string;
  floorName: string;
  floorPlanSvg: string | null;
  floorPlanWidth: number;
  floorPlanHeight: number;
  equipmentMarkers: EquipmentMarkerDTO[];
  statistics: MapStatistics;
}

export interface FloorSummaryDTO {
  id: string;
  name: string;
  equipmentCount: number;
  healthyCount: number;
  warningCount: number;
  criticalCount: number;
}

export interface WorkshopOverviewDTO {
  id: string;
  name: string;
  workshopCode: string;
  floorCount: number;
  totalEquipment: number;
  floors: FloorSummaryDTO[];
}

export interface FactoryOverviewDTO {
  workshops: WorkshopOverviewDTO[];
  workspaceStats: MapStatistics;
}

export interface WorkshopCreateDTO {
  name: string;
  workshopCode?: string;
  description?: string;
  floorPlanSvg?: string;
  floorPlanWidth?: number;
  floorPlanHeight?: number;
  sortOrder?: number;
}

export interface WorkshopUpdateDTO {
  name?: string;
  workshopCode?: string;
  description?: string;
  sortOrder?: number;
}

export interface FloorCreateDTO {
  name: string;
  floorNumber?: number;
  floorPlanSvg?: string;
  floorPlanWidth?: number;
  floorPlanHeight?: number;
  sortOrder?: number;
}

export interface FloorUpdateDTO {
  name?: string;
  floorNumber?: number;
  sortOrder?: number;
}

export interface FloorPlanUploadDTO {
  floorPlanSvg: string;
  width?: number;
  height?: number;
}

export interface PositionCreateDTO {
  equipmentId: string;
  positionX: number;
  positionY: number;
  markerType?: string;
  markerSize?: number;
  rotation?: number;
  zoneLabel?: string;
  equipmentCode?: string;
  equipmentName?: string;
}

export interface PositionUpdateDTO {
  positionX?: number;
  positionY?: number;
  markerType?: string;
  markerSize?: number;
  rotation?: number;
  zoneLabel?: string;
}

export interface BatchPositionUpdateDTO {
  positions: Array<{
    id: string;
    positionX: number;
    positionY: number;
  }>;
}

// ==================== 颜色常量 ====================

export const HEALTH_COLORS = {
  healthy: '#52c41a',
  warning: '#faad14',
  critical: '#ff4d4f',
  unknown: '#d9d9d9',
} as const;

export function getHealthColor(healthScore: number | null): string {
  if (healthScore == null) return HEALTH_COLORS.unknown;
  if (healthScore >= 80) return HEALTH_COLORS.healthy;
  if (healthScore >= 60) return HEALTH_COLORS.warning;
  return HEALTH_COLORS.critical;
}

export const MARKER_TYPE_ICONS: Record<string, string> = {
  CNC: '\u2699',
  MACHINE: '\u2699',
  PUMP: '\u25CE',
  ROBOT: '\u2638',
  CONVEYOR: '\u2192',
  GENERIC: '\u25CF',
};

/** SVG path data for device type icons, normalized to -10,-10 → 10,10 viewbox */
export const MARKER_TYPE_SVG_PATHS: Record<string, string> = {
  CNC: 'M-2,-8 L2,-8 L3,-5 L5,-3 L8,-2 L8,2 L5,3 L3,5 L2,8 L-2,8 L-3,5 L-5,3 L-8,2 L-8,-2 L-5,-3 L-3,-5 Z M0,-3 A3,3 0 1,1 0,3 A3,3 0 1,1 0,-3 Z',
  MACHINE: 'M-7,-7 L7,-7 L7,7 L-7,7 Z M-3,-7 L-3,7 M3,-7 L3,7 M-7,-3 L7,-3 M-7,3 L7,3',
  PUMP: 'M0,-8 L3,-3 L8,-2 L5,2 L6,7 L0,5 L-6,7 L-5,2 L-8,-2 L-3,-3 Z M0,-3 A3,3 0 1,1 0,3 A3,3 0 1,1 0,-3 Z',
  ROBOT: 'M-2,-8 L2,-8 L2,-4 L6,-2 L6,2 L2,4 L2,8 L-2,8 L-2,4 L-6,2 L-6,-2 L-2,-4 Z M-5,-6 L-2,-4 M5,-6 L2,-4 M0,-1 A1,1 0 1,1 0,1 A1,1 0 1,1 0,-1 Z',
  CONVEYOR: 'M-8,0 L-4,-4 L-4,-2 L4,-2 L4,-4 L8,0 L4,4 L4,2 L-4,2 L-4,4 Z M-3,0 A2,2 0 1,1 3,0 A2,2 0 1,1 -3,0 Z',
  GENERIC: 'M5,-8.66 L10,0 L5,8.66 L-5,8.66 L-10,0 L-5,-8.66 Z',
};

// ==================== API ====================

export const factoryMapApi = {
  // 概览与视图
  getOverview: () =>
    get<FactoryOverviewDTO>('/factory-map/overview'),

  getFloorView: (floorId: string) =>
    get<FactoryMapViewDTO>(`/factory-map/view/${floorId}`),

  // 车间管理
  getWorkshops: () =>
    get<WorkshopDTO[]>('/factory-map/workshops'),

  getWorkshopDetail: (id: string) =>
    get<WorkshopDTO>(`/factory-map/workshops/${id}`),

  createWorkshop: (data: WorkshopCreateDTO) =>
    post<WorkshopDTO>('/factory-map/workshops', data),

  updateWorkshop: (id: string, data: WorkshopUpdateDTO) =>
    put<WorkshopDTO>(`/factory-map/workshops/${id}`, data),

  deleteWorkshop: (id: string) =>
    del<void>(`/factory-map/workshops/${id}`),

  updateWorkshopFloorPlan: (id: string, data: FloorPlanUploadDTO) =>
    put<WorkshopDTO>(`/factory-map/workshops/${id}/floor-plan`, data),

  // 楼层管理
  getFloors: (workshopId: string) =>
    get<FloorDTO[]>(`/factory-map/workshops/${workshopId}/floors`),

  createFloor: (workshopId: string, data: FloorCreateDTO) =>
    post<FloorDTO>(`/factory-map/workshops/${workshopId}/floors`, data),

  updateFloor: (id: string, data: FloorUpdateDTO) =>
    put<FloorDTO>(`/factory-map/floors/${id}`, data),

  deleteFloor: (id: string) =>
    del<void>(`/factory-map/floors/${id}`),

  updateFloorPlan: (id: string, data: FloorPlanUploadDTO) =>
    put<FloorDTO>(`/factory-map/floors/${id}/floor-plan`, data),

  // 设备位置管理
  getPositions: (floorId: string) =>
    get<EquipmentMarkerDTO[]>(`/factory-map/floors/${floorId}/positions`),

  addPosition: (floorId: string, data: PositionCreateDTO) =>
    post<EquipmentMarkerDTO>(`/factory-map/floors/${floorId}/positions`, data),

  updatePosition: (id: string, data: PositionUpdateDTO) =>
    put<EquipmentMarkerDTO>(`/factory-map/positions/${id}`, data),

  removePosition: (id: string) =>
    del<void>(`/factory-map/positions/${id}`),

  batchUpdatePositions: (data: BatchPositionUpdateDTO) =>
    put<EquipmentMarkerDTO[]>('/factory-map/positions/batch', data),

  autoLayout: (floorId: string) =>
    post<EquipmentMarkerDTO[]>(`/factory-map/floors/${floorId}/auto-layout`),
};

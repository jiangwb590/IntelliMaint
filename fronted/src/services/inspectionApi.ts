import { get, post, put, del } from './api'

// ==================== 类型定义 ====================

export type InspectionFrequency = 'DAILY' | 'WEEKLY' | 'BIWEEKLY' | 'MONTHLY' | 'CUSTOM'
export type InspectionRouteStatus = 'DRAFT' | 'PUBLISHED' | 'DISABLED'
export type InspectionRecordStatus = 'IN_PROGRESS' | 'COMPLETED' | 'ABORTED'
export type CheckpointResultStatus = 'PENDING' | 'CHECKED' | 'SKIPPED' | 'ABNORMAL'

export interface CheckItem {
  name: string
  type: 'TEXT' | 'NUMBER' | 'YES_NO' | 'RANGE'
  required?: boolean
  normalRange?: { min?: number; max?: number }
}

export interface CheckpointItem {
  id: string
  sequence: number
  equipmentId?: string
  equipmentCode?: string
  equipmentName?: string
  location?: string
  checkItems?: CheckItem[]
  requiresPhoto?: boolean
  latitude?: number
  longitude?: number
  geofenceRadius?: number
}

export interface RouteSummary {
  id: string
  name: string
  routeCode: string
  description?: string
  frequency?: InspectionFrequency
  status: InspectionRouteStatus
  estimatedDurationMinutes?: number
  checkpointCount: number
  createdBy?: string
  createdAt?: string
}

export interface RouteDetail {
  id: string
  name: string
  routeCode: string
  description?: string
  frequency?: InspectionFrequency
  customCron?: string
  status: InspectionRouteStatus
  estimatedDurationMinutes?: number
  createdBy?: string
  createdAt?: string
  checkpoints: CheckpointItem[]
}

export interface CheckpointResultItem {
  id: string
  checkpointId: string
  sequence: number
  equipmentName?: string
  status: CheckpointResultStatus
  checkResults?: Record<string, unknown>[]
  photos?: string[]
  remark?: string
  geofencePassed?: boolean
  faultCaseId?: string
}

export interface RecordSummary {
  id: string
  routeId: string
  routeName: string
  inspectorName?: string
  status: InspectionRecordStatus
  startedAt?: string
  completedAt?: string
  totalCheckpoints?: number
  completedCheckpoints?: number
  abnormalCount?: number
}

export interface RecordDetail {
  id: string
  routeId: string
  routeName: string
  inspectorName?: string
  status: InspectionRecordStatus
  startedAt?: string
  completedAt?: string
  totalCheckpoints?: number
  completedCheckpoints?: number
  abnormalCount?: number
  results: CheckpointResultItem[]
}

export interface CreateRouteRequest {
  name: string
  routeCode: string
  description?: string
  frequency?: InspectionFrequency
  customCron?: string
  estimatedDurationMinutes?: number
  checkpoints: CreateCheckpointRequest[]
}

export interface CreateCheckpointRequest {
  sequence: number
  equipmentId?: string
  equipmentCode?: string
  equipmentName?: string
  location?: string
  checkItems?: Record<string, unknown>[]
  requiresPhoto?: boolean
  latitude?: number
  longitude?: number
  geofenceRadius?: number
}

// ==================== 频率标签映射 ====================

export const frequencyLabels: Record<string, string> = {
  DAILY: '每日',
  WEEKLY: '每周',
  BIWEEKLY: '每两周',
  MONTHLY: '每月',
  CUSTOM: '自定义',
}

export const routeStatusLabels: Record<string, string> = {
  DRAFT: '草稿',
  PUBLISHED: '已发布',
  DISABLED: '已停用',
}

export const recordStatusLabels: Record<string, string> = {
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  ABORTED: '已中止',
}

export const checkpointStatusLabels: Record<string, string> = {
  PENDING: '待检查',
  CHECKED: '正常',
  SKIPPED: '已跳过',
  ABNORMAL: '异常',
}

// ==================== API ====================

export const inspectionApi = {
  // 路线管理
  getRoutes: (status?: string) =>
    get<RouteSummary[]>('/inspection/routes', { status }),

  getRouteDetail: (routeId: string) =>
    get<RouteDetail>(`/inspection/routes/${routeId}`),

  createRoute: (data: CreateRouteRequest) =>
    post<RouteDetail>('/inspection/routes', data),

  updateRoute: (routeId: string, data: CreateRouteRequest) =>
    put<RouteDetail>(`/inspection/routes/${routeId}`, data),

  publishRoute: (routeId: string) =>
    put<RouteSummary>(`/inspection/routes/${routeId}/publish`),

  // 巡检执行
  startInspection: (routeId: string) =>
    post<RecordDetail>('/inspection/records', { routeId }),

  getInspectionRecords: () =>
    get<RecordSummary[]>('/inspection/records'),

  getMyInspections: (status?: string) =>
    get<RecordSummary[]>('/inspection/records/my', { status }),

  getInspectionDetail: (recordId: string) =>
    get<RecordDetail>(`/inspection/records/${recordId}`),

  checkCheckpoint: (recordId: string, data: {
    checkpointId: string
    checkResults?: Record<string, unknown>[]
    photos?: string[]
    remark?: string
    latitude?: number
    longitude?: number
  }) =>
    post<CheckpointResultItem>(`/inspection/records/${recordId}/check`, data),

  reportAbnormal: (recordId: string, data: {
    checkpointId: string
    abnormalDescription?: string
    checkResults?: Record<string, unknown>[]
    photos?: string[]
    latitude?: number
    longitude?: number
    priority?: string
  }) =>
    post<CheckpointResultItem>(`/inspection/records/${recordId}/abnormal`, data),

  completeInspection: (recordId: string) =>
    put<RecordDetail>(`/inspection/records/${recordId}/complete`),
}

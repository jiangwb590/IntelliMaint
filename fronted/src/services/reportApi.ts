import { get, post, put, del } from './api'

// ==================== 类型定义 ====================

export type ReportCategory = 'MAINTENANCE' | 'INSPECTION' | 'COMPLIANCE' | 'PERFORMANCE'
export type ReportFormat = 'PDF' | 'XLSX' | 'HTML'
export type ReportInstanceStatus = 'GENERATING' | 'COMPLETED' | 'FAILED'

export interface TemplateSummary {
  id: string
  name: string
  templateCode: string
  category?: ReportCategory
  description?: string
  dataSource?: string
  format?: ReportFormat
  isSystem?: boolean
  createdAt?: string
}

export interface TemplateDetail {
  id: string
  name: string
  templateCode: string
  category?: ReportCategory
  description?: string
  dataSource?: string
  parametersSchema?: Record<string, unknown>
  layoutConfig?: Record<string, unknown>
  format?: ReportFormat
  isSystem?: boolean
  createdAt?: string
  updatedAt?: string
}

export interface CreateTemplateRequest {
  name: string
  templateCode: string
  category?: ReportCategory
  description?: string
  dataSource?: string
  parametersSchema?: Record<string, unknown>
  layoutConfig?: Record<string, unknown>
  format?: ReportFormat
}

export interface UpdateTemplateRequest {
  name?: string
  category?: ReportCategory
  description?: string
  dataSource?: string
  parametersSchema?: Record<string, unknown>
  layoutConfig?: Record<string, unknown>
  format?: ReportFormat
}

export interface InstanceSummary {
  id: string
  templateId: string
  templateName: string
  title: string
  status: ReportInstanceStatus
  format?: ReportFormat
  fileUrl?: string
  fileSize?: number
  generatedByName?: string
  generationTimeMs?: number
  errorMessage?: string
  createdAt?: string
}

export interface InstanceDetail {
  id: string
  templateId: string
  templateName: string
  title: string
  parameters?: Record<string, unknown>
  status: ReportInstanceStatus
  format?: ReportFormat
  fileUrl?: string
  fileSize?: number
  generatedByName?: string
  generationTimeMs?: number
  errorMessage?: string
  createdAt?: string
}

export interface GenerateReportRequest {
  templateId: string
  title?: string
  parameters?: Record<string, unknown>
  format?: ReportFormat
}

export interface ScheduleSummary {
  id: string
  templateId: string
  templateName: string
  name: string
  cronExpression?: string
  format?: ReportFormat
  enabled?: boolean
  lastRunAt?: string
  createdAt?: string
}

export interface CreateScheduleRequest {
  templateId: string
  name: string
  cronExpression?: string
  parameters?: Record<string, unknown>
  recipients?: { name: string; email: string }[]
  format?: ReportFormat
  enabled?: boolean
}

export interface UpdateScheduleRequest {
  name?: string
  cronExpression?: string
  parameters?: Record<string, unknown>
  recipients?: { name: string; email: string }[]
  format?: ReportFormat
  enabled?: boolean
}

// ==================== 标签映射 ====================

export const categoryLabels: Record<string, string> = {
  MAINTENANCE: '维保报表',
  INSPECTION: '巡检报表',
  COMPLIANCE: '合规报表',
  PERFORMANCE: '绩效报表',
}

export const formatLabels: Record<string, string> = {
  PDF: 'PDF',
  XLSX: 'Excel',
  HTML: 'HTML',
}

export const instanceStatusLabels: Record<string, string> = {
  GENERATING: '生成中',
  COMPLETED: '已完成',
  FAILED: '生成失败',
}

export const instanceStatusColors: Record<string, string> = {
  GENERATING: 'processing',
  COMPLETED: 'success',
  FAILED: 'error',
}

// ==================== API ====================

export const reportApi = {
  // 模板管理
  getTemplates: (category?: string) =>
    get<TemplateSummary[]>('/report/templates', { category }),

  getTemplateDetail: (templateId: string) =>
    get<TemplateDetail>(`/report/templates/${templateId}`),

  createTemplate: (data: CreateTemplateRequest) =>
    post<TemplateDetail>('/report/templates', data),

  updateTemplate: (templateId: string, data: UpdateTemplateRequest) =>
    put<TemplateDetail>(`/report/templates/${templateId}`, data),

  deleteTemplate: (templateId: string) =>
    del(`/report/templates/${templateId}`),

  // 报表生成
  generateReport: (data: GenerateReportRequest) =>
    post<InstanceDetail>('/report/instances/generate', data),

  getInstances: (params?: { templateId?: string; status?: string }) =>
    get<InstanceSummary[]>('/report/instances', params),

  getInstanceDetail: (instanceId: string) =>
    get<InstanceDetail>(`/report/instances/${instanceId}`),

  deleteInstance: (instanceId: string) =>
    del(`/report/instances/${instanceId}`),

  // 调度管理
  createSchedule: (data: CreateScheduleRequest) =>
    post<ScheduleSummary>('/report/schedules', data),

  getSchedules: () =>
    get<ScheduleSummary[]>('/report/schedules'),

  updateSchedule: (scheduleId: string, data: UpdateScheduleRequest) =>
    put<ScheduleSummary>(`/report/schedules/${scheduleId}`, data),

  deleteSchedule: (scheduleId: string) =>
    del(`/report/schedules/${scheduleId}`),
}

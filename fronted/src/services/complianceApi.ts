import { get, post } from './api'

// ==================== 类型定义 ====================

export type ComplianceCategory = 'CONTEXT' | 'LEADERSHIP' | 'PLANNING' | 'SUPPORT' | 'OPERATION' | 'PERFORMANCE_EVALUATION' | 'IMPROVEMENT'
export type AuditStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED'
export type AssessmentResult = 'COMPLIANT' | 'PARTIAL' | 'NON_COMPLIANT' | 'NOT_ASSESSED'

export interface ClauseItem {
  id: string
  clauseNumber: string
  title: string
  description?: string
  category?: ComplianceCategory
  isRequired?: boolean
  maxScore?: number
  sortOrder?: number
}

export interface AuditSummary {
  id: string
  auditName: string
  status: AuditStatus
  auditDate?: string
  auditorName?: string
  overallScore?: number
  totalClauses?: number
  compliantClauses?: number
  nonCompliantClauses?: number
  partialClauses?: number
  notAssessedClauses?: number
  createdAt?: string
}

export interface AssessmentItem {
  id: string
  clauseId: string
  clauseNumber: string
  clauseTitle: string
  category?: string
  result: AssessmentResult
  score?: number
  maxScore?: number
  evidence?: string
  gap?: string
  improvementAction?: string
  assessedByName?: string
  assessedAt?: string
}

export interface AuditDetail {
  id: string
  auditName: string
  status: AuditStatus
  auditDate?: string
  auditorName?: string
  overallScore?: number
  totalClauses?: number
  compliantClauses?: number
  nonCompliantClauses?: number
  partialClauses?: number
  notAssessedClauses?: number
  summary?: string
  assessments: AssessmentItem[]
  createdAt?: string
}

// ==================== 标签映射 ====================

export const categoryLabels: Record<string, string> = {
  CONTEXT: '组织环境',
  LEADERSHIP: '领导作用',
  PLANNING: '策划',
  SUPPORT: '支持',
  OPERATION: '运行',
  PERFORMANCE_EVALUATION: '绩效评价',
  IMPROVEMENT: '改进',
}

export const auditStatusLabels: Record<string, string> = {
  PLANNED: '已计划',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
}

export const auditStatusColors: Record<string, string> = {
  PLANNED: 'default',
  IN_PROGRESS: 'processing',
  COMPLETED: 'success',
}

export const assessmentResultLabels: Record<string, string> = {
  COMPLIANT: '合规',
  PARTIAL: '部分合规',
  NON_COMPLIANT: '不合规',
  NOT_ASSESSED: '未评估',
}

export const assessmentResultColors: Record<string, string> = {
  COMPLIANT: 'green',
  PARTIAL: 'orange',
  NON_COMPLIANT: 'red',
  NOT_ASSESSED: 'default',
}

// ==================== API ====================

export const complianceApi = {
  // 条款
  getClauses: (category?: string) =>
    get<ClauseItem[]>('/compliance/clauses', { category }),

  // 审计
  createAudit: (data: { auditName: string; auditDate?: string; auditorName?: string }) =>
    post<AuditDetail>('/compliance/audits', data),

  getAudits: (status?: string) =>
    get<AuditSummary[]>('/compliance/audits', { status }),

  getAuditDetail: (auditId: string) =>
    get<AuditDetail>(`/compliance/audits/${auditId}`),

  startAudit: (auditId: string) =>
    post<AuditDetail>(`/compliance/audits/${auditId}/start`),

  assessClause: (auditId: string, data: {
    clauseId: string
    result: AssessmentResult
    score?: number
    evidence?: string
    gap?: string
    improvementAction?: string
  }) =>
    post<AssessmentItem>(`/compliance/audits/${auditId}/assess`, data),

  completeAudit: (auditId: string) =>
    post<AuditDetail>(`/compliance/audits/${auditId}/complete`),
}

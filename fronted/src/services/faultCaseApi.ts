import { get, post, put } from './api'

export interface SopStep {
  seq: number
  text: string                  // 兼容旧版
  action: string                // 操作动作（新版）
  detail?: string               // 详细说明
  expectedResult?: string
  verificationMethod?: 'MANUAL_CONFIRM' | 'PHOTO_UPLOAD' | 'SENSOR_READING' | string
  toolRequired?: string[]
  estimatedMinutes?: number
  mandatory?: boolean
  weight?: number
  done: boolean
  source?: string               // RAG/TEMPLATE/LLM
  doneAt?: string
}

export interface FaultCaseRoiMetrics {
  totalCases: number
  closedCases: number
  avgMttrHours: number
  repeatFaultRate: number
  overdueTaskCount: number
  sopAdoptionRate: number
}

export interface FaultCase {
  id: string
  workspaceId: string
  equipmentId: string
  diagnosisRequestId?: string
  title: string
  description?: string
  status: 'PENDING_DIAGNOSIS' | 'IN_PROGRESS' | 'TO_VERIFY' | 'CLOSED'
  riskLevel?: 'LOW' | 'MEDIUM' | 'HIGH' | string
  sopProgress: number
  sopSteps?: SopStep[]
  recommendedParts?: string[]
  citations?: Array<Record<string, any>>
  tasks?: FaultTask[]
  // 工作流 & 诊断相关
  workflowExecutionId?: string
  workflowExecutionStatus?: string
  diagnosisConfidence?: number
  diagnosisExplanation?: string
  agentCallChain?: AgentCallRecord[]
  diagnosisRating?: number
  // 关联的工单ID（一键派工后生成）
  workOrderId?: string
  createdAt?: string
  updatedAt?: string
}

/** 智能体调用记录（诊断溯源） */
export interface AgentCallRecord {
  agentName: string
  conclusion: string
  confidence: number
  evidence: AgentEvidence[]
  durationMs: number
  debateRound?: number
}

export interface AgentEvidence {
  type: '设备手册' | '历史案例' | '知识库' | string
  source: string
  excerpt?: string
  similarity?: number
}

/** 工作流执行状态 */
export interface WorkflowExecutionStatus {
  workflowExecutionId?: string
  status: 'NOT_TRIGGERED' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'UNKNOWN' | string
  currentNode?: string
  progress?: number
  canRollback?: boolean
  rollbackToNode?: string
  checkpoints?: WorkflowCheckpoint[]
}

export interface WorkflowCheckpoint {
  node: string
  nodeId?: string
  nodeName?: string
  nodeType?: string
  status: 'completed' | 'running' | 'pending' | 'failed' | string
  durationMs?: number
  path?: string
  startedAt?: string
  completedAt?: string
  outputs?: Record<string, any>
  errorInfo?: Record<string, any>
}

/** 动态阈值配置 */
export interface DiagnosisThresholdConfig {
  id: string
  workspaceId: string
  faultType: string
  autoExecuteThreshold: number
  humanApprovalThreshold: number
  description?: string
  updatedAt?: string
}

export interface FaultTask {
  id: string
  faultCaseId: string
  title: string
  assignee?: string
  dueAt?: string
  priority?: string
  status?: string
  createdAt?: string
}

export interface FaultActionLog {
  id: string
  faultCaseId: string
  action: string
  fromStatus?: string
  toStatus?: string
  operatorId?: string
  remark?: string
  sourceType?: string
  sourceId?: string
  occurredAt?: string
  displayText?: string
  icon?: string
}

export interface FaultCaseCreatePayload {
  equipmentId: string
  faultId?: string
  diagnosisRequestId?: string
  title?: string
  description?: string
  riskLevel?: string
}

export interface FaultCaseTransitionPayload {
  toStatus: 'IN_PROGRESS' | 'TO_VERIFY' | 'CLOSED'
  remark?: string
}

export interface FaultCaseTaskPayload {
  title: string
  assignee?: string
  dueAt?: string
  priority?: string
}

export interface FaultCaseSopProgressPayload {
  sopProgress?: number
  sopSteps?: SopStep[]
  remark?: string
}

export const faultCaseApi = {
  list(params?: {
    status?: string
    equipmentId?: string
    equipmentName?: string
    equipmentCode?: string
    startAt?: string
    endAt?: string
  }) {
    return get<FaultCase[]>('/fault-cases', params)
  },

  getById(id: string) {
    return get<FaultCase>(`/fault-cases/${id}`)
  },

  create(data: FaultCaseCreatePayload) {
    return post<FaultCase>('/fault-cases', data)
  },

  transition(id: string, data: FaultCaseTransitionPayload) {
    return post<FaultCase>(`/fault-cases/${id}/transition`, data)
  },

  createTask(id: string, data: FaultCaseTaskPayload) {
    return post<FaultTask>(`/fault-cases/${id}/tasks`, data)
  },

  updateSopProgress(id: string, data: FaultCaseSopProgressPayload) {
    return post<FaultCase>(`/fault-cases/${id}/sop-progress`, data)
  },

  getActionLogs(id: string) {
    return get<FaultActionLog[]>(`/fault-cases/${id}/action-logs`)
  },

  getRoiMetrics(params?: {
    startAt?: string
    endAt?: string
  }) {
    return get<FaultCaseRoiMetrics>('/fault-cases/metrics/roi', params)
  },

  submitReview(id: string, data: any) {
    return post(`/fault-cases/${id}/review`, data)
  },

  // ── 工作流相关 ──────────────────────────────────────────────
  getWorkflowStatus(id: string) {
    return get<WorkflowExecutionStatus>(`/fault-cases/${id}/workflow-status`)
  },

  triggerWorkflow(id: string, templateId?: string) {
    return post<WorkflowExecutionStatus>(`/fault-cases/${id}/trigger-workflow`, { templateId })
  },

  rollbackWorkflow(id: string) {
    return post<void>(`/fault-cases/${id}/workflow-rollback`, {})
  },

  // ── 诊断评分 ────────────────────────────────────────────────
  rateDiagnosis(id: string, rating: number, comment?: string) {
    return post<void>(`/fault-cases/${id}/rate-diagnosis`, { rating, comment })
  },

  // ── 阈值配置 ────────────────────────────────────────────────
  getThresholdConfigs() {
    return get<DiagnosisThresholdConfig[]>('/diagnosis-thresholds')
  },

  updateThresholdConfig(faultType: string, data: {
    autoExecuteThreshold: number
    humanApprovalThreshold: number
    description?: string
  }) {
    return put(`/diagnosis-thresholds/${encodeURIComponent(faultType)}`, data)
  },

  // ── SOP 步骤更新（结构化） ──────────────────────────────────
  updateSopStep(caseId: string, data: { sopSteps: SopStep[]; remark?: string }) {
    return post<FaultCase>(`/fault-cases/${caseId}/sop-progress`, {
      sopSteps: data.sopSteps,
      remark: data.remark,
    })
  },
}

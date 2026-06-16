import { get, post } from './api'

// ================== 类型定义 ==================

export interface ScanResult {
  scanType: string
  equipment?: {
    id: string
    code: string
    name: string
    model: string
    department: string
    location: string
    status: string
    recentFaultCount: number
    healthScore: number
  }
  quickActions: Array<{
    action: string
    label: string
    icon: string
    targetUrl: string
  }>
}

export interface QuickRepairRequest {
  equipmentId?: string
  equipmentCode?: string
  title: string
  description?: string
  faultType?: string
  urgency?: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'
  photoUrls?: string[]
  voiceUrl?: string
  location?: {
    latitude: number
    longitude: number
    address: string
  }
}

export interface QuickRepairResult {
  faultCaseId: string
  caseNumber: string
  equipmentName: string
  status: string
  diagnosisTriggered: boolean
  estimatedResponseMinutes?: number
  message: string
}

export interface WorkOrderSummary {
  id: string
  caseNumber: string
  title: string
  equipmentName: string
  equipmentCode: string
  status: string
  statusText: string
  riskLevel: string
  createdAt: string
  dueAt?: string
  isOverdue: boolean
  sopProgress: number
  hasPendingApproval: boolean
}

export interface WorkOrderDetail {
  id: string
  caseNumber: string
  title: string
  description?: string
  status: string
  statusText: string
  riskLevel: string
  createdAt: string
  dueAt?: string
  equipment?: {
    id: string
    code: string
    name: string
    model: string
    location: string
    department: string
  }
  diagnosis?: {
    confidence: number
    explanation: string
    workflowExecutionId: string
    workflowStatus: string
    agentSummaries: Array<{
      agentName: string
      displayName: string
      conclusion: string
      confidence: number
    }>
  }
  sopSteps?: SopStep[]
  actionLogs?: Array<{
    action: string
    displayText: string
    operatorName: string
    occurredAt: string
  }>
  tasks?: Array<{
    id: string
    title: string
    assignee: string
    status: string
    dueAt: string
  }>
  recommendedParts?: Array<{
    partNumber: string
    name: string
    specification: string
    quantity: number
    location: string
  }>
}

export interface SopStep {
  seq: number
  action: string
  detail?: string
  expectedResult?: string
  verificationMethod?: string
  toolsRequired?: string[]
  estimatedMinutes?: number
  mandatory?: boolean
  weight?: number
  done: boolean
  doneAt?: string
  source?: string
  displayText?: string
}

export interface EquipmentMobile {
  id: string
  code: string
  name: string
  model: string
  manufacturer?: string
  department?: string
  location?: string
  status: string
  installDate?: string
  lastMaintenanceDate?: string
  nextMaintenanceDate?: string
  healthScore?: number
  totalFaultCount?: number
  recentFaultCount?: number
  imageUrl?: string
  specs?: {
    power?: string
    voltage?: string
    weight?: string
    dimensions?: string
    other?: string
  }
}

export interface FaultHistory {
  id: string
  title: string
  status: string
  faultType: string
  occurredAt: string
  resolvedAt?: string
  rootCause?: string
  durationHours?: number
}

export interface UserStats {
  totalHandled: number
  pendingCount: number
  completedToday: number
  completedThisWeek: number
  completedThisMonth: number
  avgResponseTime: number
  satisfactionRate: number
  ranking: number
}

export interface HealthAssessment {
  equipmentId: string
  equipmentCode: string
  equipmentName: string
  healthScore: number
  healthLevel: 'EXCELLENT' | 'GOOD' | 'FAIR' | 'POOR' | 'CRITICAL'
  assessedAt: string
  dimensionScores: Array<{
    dimension: string
    displayName: string
    score: number
    weight: number
    weightedScore: number
    details: string
    status: string
  }>
  alertIndicators: Array<{
    name: string
    currentValue: any
    threshold: any
    level: string
    description: string
  }>
  recommendations: string[]
  riskPrediction: {
    faultProbability7Days: number
    faultProbability30Days: number
    estimatedRemainingDays: number
    confidence: number
  }
}

// ================== API 服务 ==================

export const mobileApi = {
  // ================== 扫码功能 ==================
  
  /**
   * 扫码查询
   */
  scanCode(code: string) {
    return get<ScanResult>(`/mobile/scan/${code}`)
  },

  // ================== 快速报修 ==================
  
  /**
   * 快速报修
   */
  quickRepair(data: QuickRepairRequest) {
    return post<QuickRepairResult>('/mobile/quick-repair', data)
  },

  // ================== 工单处理 ==================
  
  /**
   * 获取我的工单列表
   */
  getMyWorkOrders(status: 'pending' | 'processing' | 'completed' = 'pending') {
    return get<WorkOrderSummary[]>('/mobile/work-orders', { status })
  },

  /**
   * 获取工单详情
   */
  getWorkOrderDetail(id: string) {
    return get<WorkOrderDetail>(`/mobile/work-orders/${id}`)
  },

  /**
   * 完成工单
   */
  completeWorkOrder(id: string, data: {
    remark?: string
    photoUrls?: string[]
    faultResolved?: boolean
    rootCause?: string
    solution?: string
  }) {
    return post<void>(`/mobile/work-orders/${id}/complete`, data)
  },

  /**
   * 更新 SOP 步骤
   */
  updateSopStep(id: string, data: {
    stepIndex: number
    done: boolean
    remark?: string
    photoUrl?: string
  }) {
    return post<void>(`/mobile/work-orders/${id}/update-sop`, data)
  },

  // ================== 知识查询 ==================
  
  /**
   * 知识搜索
   */
  searchKnowledge(query: string, limit: number = 5) {
    return get<Array<{
      id: string
      title: string
      content: string
      source: string
      score: number
      highlight?: string
    }>>('/mobile/knowledge/search', { query, limit })
  },

  /**
   * 获取设备 SOP
   */
  getEquipmentSop(equipmentId: string) {
    return get<SopStep[]>(`/mobile/knowledge/sop/${equipmentId}`)
  },

  // ================== 设备档案 ==================
  
  /**
   * 获取设备详情
   */
  getEquipmentDetail(id: string) {
    return get<EquipmentMobile>(`/mobile/equipment/${id}`)
  },

  /**
   * 获取设备故障历史
   */
  getEquipmentFaultHistory(id: string, limit: number = 10) {
    return get<FaultHistory[]>(`/mobile/equipment/${id}/history`, { limit })
  },

  // ================== 统计数据 ==================
  
  /**
   * 获取个人统计
   */
  getUserStats() {
    return get<UserStats>('/mobile/stats')
  },
}

// ================== 健康度 API ==================

export const healthApi = {
  /**
   * 评估设备健康度
   */
  assessHealth(equipmentId: string) {
    return post<HealthAssessment>(`/health/assess/${equipmentId}`)
  },

  /**
   * 获取评估结果
   */
  getAssessment(equipmentId: string) {
    return get<HealthAssessment>(`/health/assessment/${equipmentId}`)
  },

  /**
   * 批量评估
   */
  batchAssess(equipmentIds: string[]) {
    return post<HealthAssessment[]>('/health/assess/batch', equipmentIds)
  },

  /**
   * 获取评估历史
   */
  getHistory(equipmentId: string, limit: number = 10) {
    return get<HealthAssessment[]>(`/health/history/${equipmentId}`, { limit })
  },

  /**
   * 获取健康度趋势
   */
  getTrend(equipmentId: string, days: number = 7) {
    return get<{
      equipmentId: string
      days: number
      dataPoints: Array<{
        time: string
        score: number
        level: string
      }>
      averageScore: number
      trend: 'IMPROVING' | 'STABLE' | 'DECLINING' | 'INSUFFICIENT_DATA'
    }>(`/health/trend/${equipmentId}`, { days })
  },
}

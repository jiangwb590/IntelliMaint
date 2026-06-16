import { get, post, put, del } from './api'

// ==================== 类型定义 ====================

export type TaskType = 'PREVENTIVE' | 'CORRECTIVE' | 'PREDICTIVE' | 'INSPECTION' | 'CALIBRATION'
export type TaskPriority = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW'
export type TaskStatus = 'PENDING' | 'SCHEDULED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED' | 'DEFERRED'
export type WorkOrderStatus = 'CREATED' | 'ASSIGNED' | 'ACCEPTED' | 'IN_PROGRESS' | 'PENDING_PARTS' | 'PENDING_APPROVAL' | 'COMPLETED' | 'VERIFIED' | 'CANCELLED'

export interface PartRequirement {
  partId: string
  partCode: string
  partName: string
  quantity: number
  required: boolean
  alternativePartIds?: string[]
}

export interface MaintenanceTask {
  id: string
  code: string
  name: string
  type: TaskType
  priority: TaskPriority
  equipmentId: string
  equipmentCode: string
  equipmentName: string
  equipmentLocation: string
  description: string
  estimatedDurationMinutes: number
  requiredSkills?: string[]
  requiredParts?: PartRequirement[]
  earliestStartTime?: string
  latestEndTime?: string
  healthThreshold?: number
  currentHealthScore?: number
  status: TaskStatus
  createdAt?: string
  faultCaseId?: string
  urgencyScore?: number
}

export interface Skill {
  name: string
  level: 'JUNIOR' | 'INTERMEDIATE' | 'SENIOR' | 'EXPERT'
  certificationExpiry?: string
}

export interface Technician {
  id: string
  employeeCode: string
  name: string
  skills?: Skill[]
  team: string
  status: 'AVAILABLE' | 'BUSY' | 'OFF_DUTY' | 'ON_LEAVE' | 'TRAINING'
  currentLocation?: string
  currentTaskId?: string
  phone?: string
  todayWorkedMinutes?: number
  maxDailyWorkMinutes?: number
  efficiencyFactor?: number
}

export interface ScheduleItem {
  taskId: string
  taskCode: string
  taskName: string
  priority: TaskPriority
  technicianId: string
  technicianName: string
  plannedStartTime: string
  plannedEndTime: string
  location: string
  requiredParts?: string[]
  urgencyScore: number
  notes?: string
}

export interface ScheduleStatistics {
  totalTasks: number
  scheduledTasks: number
  unscheduledTasks: number
  totalTechnicians: number
  activeTechnicians: number
  totalWorkMinutes: number
  averageUtilization: number
  criticalTasksScheduled: number
  highPriorityTasksScheduled: number
}

export interface MaintenanceSchedule {
  id: string
  name: string
  scheduleDate: string
  startTime: string
  endTime: string
  status: 'DRAFT' | 'PUBLISHED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED'
  items: ScheduleItem[]
  unscheduledTasks?: any[]
  statistics: ScheduleStatistics
  createdAt: string
  updatedAt: string
}

export interface SensorComparison {
  sensorCode: string
  sensorName: string
  preValue: number | null
  postValue: number | null
  unit: string
  normal: boolean
}

export interface VerificationResult {
  passed: boolean
  verifierName: string
  verifierComments: string
  preRepairScore: number | null
  postRepairScore: number | null
  sensorComparisons: SensorComparison[]
  verifiedAt: string
}

export interface PreRepairSnapshot {
  healthScore: number | null
  healthLevel: string | null
  snapshotAt: string
}

export interface StatusTransition {
  fromStatus: string
  toStatus: string
  operatorId: string
  operatorName: string
  reason: string
  createdAt: string
}

// ==================== 备件相关类型 ====================

export type ReservationStatus = 'RESERVED' | 'PARTIALLY_USED' | 'USED' | 'RETURNED' | 'CANCELLED'
export type StockStatus = 'PENDING' | 'CONFIRMED' | 'UNAVAILABLE'

export interface PartReservation {
  id: string
  workOrderId: string
  partId: string
  partCode: string
  partName: string
  partCategory: string
  reservedQuantity: number
  usedQuantity: number
  returnedQuantity: number
  unitPrice: number | null
  status: ReservationStatus
  reason: string | null
  reservedByName: string | null
  stockStatus: StockStatus | null
  createdAt: string
  updatedAt: string
}

export interface SparePartInfo {
  id: string
  partCode: string
  partName: string
  category: string
  specification: string | null
  unitPrice: number | null
}

export interface WorkOrder {
  id: string
  orderNumber: string
  taskId: string
  type: TaskType
  priority: TaskPriority
  status: WorkOrderStatus
  equipmentId: string
  equipmentCode: string
  equipmentName: string
  equipmentLocation: string
  description: string
  assignedTechnicianId?: string
  assignedTechnicianName?: string
  plannedStartTime?: string
  plannedEndTime?: string
  actualStartTime?: string
  actualEndTime?: string
  faultCaseId?: string
  createdAt: string
  updatedAt: string
  completedAt?: string
  notes?: string
  // SLA
  slaDurationMinutes?: number
  slaDueTime?: string
  slaPausedTotalMinutes?: number
  slaStatus?: 'ACTIVE' | 'PAUSED' | 'BREACHED' | 'MET'
  slaRemainingMinutes?: number
  // 验证
  acceptedAt?: string
  verifiedAt?: string
  verifiedBy?: string
  verificationResult?: VerificationResult
  preRepairSnapshot?: PreRepairSnapshot
}

export type SlaStatusType = 'ACTIVE' | 'PAUSED' | 'BREACHED' | 'MET'

export interface SchedulingRequest {
  tasks: MaintenanceTask[]
  technicians: Technician[]
  parameters?: {
    optimizationGoal: 'MINIMIZE_MAKESPAN' | 'MAXIMIZE_UTILIZATION' | 'BALANCE_WORKLOAD' | 'MAXIMIZE_PRIORITY'
    allowOvertime: boolean
    maxOvertimeMinutes: number
    breakMinutesBetweenTasks: number
    considerSkillMatch: boolean
    considerLocation: boolean
  }
}

// ==================== API 函数 ====================

const BASE_URL = '/scheduling'

// 任务
export async function getPendingTasks(): Promise<MaintenanceTask[]> {
  return get(`${BASE_URL}/tasks`)
}

export async function createTask(task: MaintenanceTask): Promise<MaintenanceTask> {
  return post(`${BASE_URL}/tasks`, task)
}

// 从故障案例创建维护任务
export async function createTaskFromFaultCase(data: {
  faultCaseId: string
  title: string
  description?: string
  riskLevel?: string
  equipmentId?: string
  equipmentCode?: string
  equipmentName?: string
  equipmentLocation?: string
}): Promise<MaintenanceTask> {
  return post(`${BASE_URL}/tasks/from-fault-case`, data)
}

// 技术人员
export async function getTechnicians(): Promise<Technician[]> {
  return get(`${BASE_URL}/technicians`)
}

export async function createTechnician(technician: Technician): Promise<Technician> {
  return post(`${BASE_URL}/technicians`, technician)
}

// 排程
export async function executeScheduling(request: SchedulingRequest): Promise<MaintenanceSchedule> {
  return post(`${BASE_URL}/execute`, request)
}

export async function getLatestSchedule(): Promise<MaintenanceSchedule | null> {
  return get(`${BASE_URL}/latest`)
}

export async function getScheduledTaskIds(): Promise<string[]> {
  return get(`${BASE_URL}/scheduled-task-ids`)
}

// 工单
export async function getWorkOrders(params?: {
  status?: string
  technicianId?: string
  equipmentId?: string
}): Promise<WorkOrder[]> {
  return get(`${BASE_URL}/work-orders`, params)
}

export async function getWorkOrder(workOrderId: string): Promise<WorkOrder> {
  return get(`${BASE_URL}/work-orders/${workOrderId}`)
}

export async function assignWorkOrder(
  workOrderId: string,
  data: {
    technicianId: string
    technicianName: string
    plannedStartTime: string
    plannedEndTime: string
  }
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/assign`, data)
}

export async function startWorkOrder(workOrderId: string): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/start`, {})
}

export async function completeWorkOrder(
  workOrderId: string,
  result: {
    successful: boolean
    rootCause?: string
    solution?: string
    recommendations?: string
    actualDurationMinutes?: number
  }
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/complete`, result)
}

export async function getWorkOrderStatistics(): Promise<Record<string, any>> {
  return get(`${BASE_URL}/work-orders/statistics`)
}

// 从故障案例创建工单
export async function createWorkOrderFromFaultCase(data: {
  faultCaseId: string
  title: string
  description?: string
  riskLevel?: string
  equipmentId?: string
  estimatedDurationMinutes?: number
}): Promise<WorkOrder> {
  return post(`${BASE_URL}/work-orders/from-fault-case`, data)
}

// 一键派工：从故障案例创建工单并分派给技术人员
export async function dispatchFromFaultCase(data: {
  faultCaseId: string
  technicianId?: string  // 可选，为空则自动选择
  workspaceId?: string
  operatorId?: string
}): Promise<WorkOrder> {
  return post(`${BASE_URL}/dispatch`, data)
}

// 初始化测试数据
export async function initTestData(): Promise<Record<string, any>> {
  return post(`${BASE_URL}/init-test-data`, {})
}

// 清除所有数据
export async function clearAllData(): Promise<void> {
  return del(`${BASE_URL}/clear-all`)
}

// ==================== 工单生命周期 API ====================

// 接受工单 ASSIGNED → ACCEPTED
export async function acceptWorkOrder(
  workOrderId: string,
  data: { technicianId: string; technicianName: string }
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/accept`, data)
}

// 暂停等待备件 IN_PROGRESS → PENDING_PARTS
export async function pauseForParts(
  workOrderId: string,
  reason?: string
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/pause-for-parts`, { reason })
}

// 备件到位恢复 PENDING_PARTS → IN_PROGRESS
export async function resumeFromParts(workOrderId: string): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/resume-from-parts`, {})
}

// 提交审批 IN_PROGRESS → PENDING_APPROVAL
export async function submitForApproval(workOrderId: string): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/submit-for-approval`, {})
}

// 审批通过 PENDING_APPROVAL → COMPLETED
export async function approveWorkOrder(
  workOrderId: string,
  result?: {
    successful: boolean
    rootCause?: string
    solution?: string
    recommendations?: string
    actualDurationMinutes?: number
  }
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/approve`, result || {})
}

// 审批驳回 PENDING_APPROVAL → IN_PROGRESS
export async function rejectWorkOrder(
  workOrderId: string,
  reason?: string
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/reject`, { reason })
}

// 修后验证 COMPLETED → VERIFIED
export async function verifyWorkOrder(
  workOrderId: string,
  data: {
    verifierId: string
    verifierName: string
    comments?: string
    passed: boolean
  }
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/verify`, data)
}

// 取消工单
export async function cancelWorkOrder(
  workOrderId: string,
  reason?: string
): Promise<WorkOrder> {
  return put(`${BASE_URL}/work-orders/${workOrderId}/cancel`, { reason })
}

// 获取工单完整详情（含SLA、状态流转）
export async function getWorkOrderDetail(workOrderId: string): Promise<{
  workOrder: WorkOrder
  slaRemainingMinutes: number
  transitions: StatusTransition[]
}> {
  return get(`${BASE_URL}/work-orders/${workOrderId}/detail`)
}

// 获取状态流转记录
export async function getStatusTransitions(
  workOrderId: string
): Promise<StatusTransition[]> {
  return get(`${BASE_URL}/work-orders/${workOrderId}/transitions`)
}

// 获取SLA超时工单
export async function getSlaBreachedWorkOrders(): Promise<WorkOrder[]> {
  return get(`${BASE_URL}/work-orders/sla-breached`)
}

// 获取SLA预警工单（15分钟内）
export async function getSlaWarningWorkOrders(): Promise<WorkOrder[]> {
  return get(`${BASE_URL}/work-orders/sla-warning`)
}

// ==================== 备件关联 API ====================

// 为工单预留备件
export async function reservePart(
  workOrderId: string,
  data: {
    partId: string
    partCode: string
    partName: string
    partCategory?: string
    quantity: number
    unitPrice?: number
    reason?: string
    reservedByName?: string
  }
): Promise<PartReservation> {
  return post(`${BASE_URL}/work-orders/${workOrderId}/parts/reserve`, data)
}

// 记录备件使用
export async function usePart(
  reservationId: string,
  quantity: number
): Promise<PartReservation> {
  return put(`${BASE_URL}/work-orders/parts/${reservationId}/use`, { quantity })
}

// 归还备件
export async function returnPart(
  reservationId: string,
  quantity: number
): Promise<PartReservation> {
  return put(`${BASE_URL}/work-orders/parts/${reservationId}/return`, { quantity })
}

// 取消备件预留
export async function cancelPartReservation(reservationId: string): Promise<void> {
  return put(`${BASE_URL}/work-orders/parts/${reservationId}/cancel`, {})
}

// 获取工单备件列表
export async function getWorkOrderParts(workOrderId: string): Promise<PartReservation[]> {
  return get(`${BASE_URL}/work-orders/${workOrderId}/parts`)
}

// 搜索备件
export async function searchParts(keyword: string): Promise<SparePartInfo[]> {
  return get(`${BASE_URL}/parts/search`, { keyword })
}

// ==================== 签字确认 ====================

export interface SignatureInfo {
  technicianSignature?: string
  supervisorSignature?: string
  technicianSignedAt?: string
  supervisorSignedAt?: string
}

export async function signWorkOrder(
  workOrderId: string,
  signerType: 'TECHNICIAN' | 'SUPERVISOR',
  signatureBase64: string,
  signerName?: string
): Promise<SignatureInfo> {
  return post(`${BASE_URL}/work-orders/${workOrderId}/sign`, {
    signerType,
    signatureBase64,
    signerName,
  })
}

export async function getWorkOrderSignature(workOrderId: string): Promise<SignatureInfo> {
  return get(`${BASE_URL}/work-orders/${workOrderId}/signature`)
}

// ==================== API 对象导出 ====================

export const schedulingApi = {
  getPendingTasks,
  createTask,
  createTaskFromFaultCase,
  getTechnicians,
  createTechnician,
  executeScheduling,
  getLatestSchedule,
  getScheduledTaskIds,
  getWorkOrders,
  getWorkOrder,
  assignWorkOrder,
  startWorkOrder,
  completeWorkOrder,
  getWorkOrderStatistics,
  createWorkOrderFromFaultCase,
  dispatchFromFaultCase,
  initTestData,
  clearAllData,
  // 生命周期
  acceptWorkOrder,
  pauseForParts,
  resumeFromParts,
  submitForApproval,
  approveWorkOrder,
  rejectWorkOrder,
  verifyWorkOrder,
  cancelWorkOrder,
  getWorkOrderDetail,
  getStatusTransitions,
  getSlaBreachedWorkOrders,
  getSlaWarningWorkOrders,
  // 备件
  reservePart,
  usePart,
  returnPart,
  cancelPartReservation,
  getWorkOrderParts,
  searchParts,
  // 签字确认
  signWorkOrder,
  getWorkOrderSignature,
}

// ==================== 标签映射 ====================

export const TASK_TYPE_LABELS: Record<TaskType, string> = {
  PREVENTIVE: '预防性维护',
  CORRECTIVE: '纠正性维护',
  PREDICTIVE: '预测性维护',
  INSPECTION: '巡检',
  CALIBRATION: '校准'
}

export const PRIORITY_LABELS: Record<TaskPriority, string> = {
  CRITICAL: '紧急',
  HIGH: '高',
  MEDIUM: '中',
  LOW: '低'
}

export const PRIORITY_COLORS: Record<TaskPriority, string> = {
  CRITICAL: 'red',
  HIGH: 'orange',
  MEDIUM: 'blue',
  LOW: 'default'
}

export const TASK_STATUS_LABELS: Record<TaskStatus, string> = {
  PENDING: '待排程',
  SCHEDULED: '已排程',
  IN_PROGRESS: '进行中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  DEFERRED: '已延期'
}

export const WORK_ORDER_STATUS_LABELS: Record<WorkOrderStatus, string> = {
  CREATED: '已创建',
  ASSIGNED: '已指派',
  ACCEPTED: '已接受',
  IN_PROGRESS: '进行中',
  PENDING_PARTS: '等待备件',
  PENDING_APPROVAL: '待审批',
  COMPLETED: '已完成',
  VERIFIED: '已验证',
  CANCELLED: '已取消'
}

export const WORK_ORDER_STATUS_COLORS: Record<WorkOrderStatus, string> = {
  CREATED: 'default',
  ASSIGNED: 'blue',
  ACCEPTED: 'cyan',
  IN_PROGRESS: 'processing',
  PENDING_PARTS: 'warning',
  PENDING_APPROVAL: 'orange',
  COMPLETED: 'success',
  VERIFIED: 'green',
  CANCELLED: 'error'
}

export const SLA_STATUS_LABELS: Record<SlaStatusType, string> = {
  ACTIVE: '计时中',
  PAUSED: '已暂停',
  BREACHED: '已超时',
  MET: '已达标'
}

export const SLA_STATUS_COLORS: Record<SlaStatusType, string> = {
  ACTIVE: 'blue',
  PAUSED: 'orange',
  BREACHED: 'red',
  MET: 'green'
}

export const RESERVATION_STATUS_LABELS: Record<ReservationStatus, string> = {
  RESERVED: '已预留',
  PARTIALLY_USED: '部分使用',
  USED: '已使用',
  RETURNED: '已归还',
  CANCELLED: '已取消'
}

export const RESERVATION_STATUS_COLORS: Record<ReservationStatus, string> = {
  RESERVED: 'blue',
  PARTIALLY_USED: 'orange',
  USED: 'green',
  RETURNED: 'default',
  CANCELLED: 'red'
}
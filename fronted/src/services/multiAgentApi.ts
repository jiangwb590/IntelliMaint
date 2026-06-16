import { post, get, del, put } from './api'
import axios from 'axios'
import type { AgentCallRecord } from './faultCaseApi'

// 多智能体编排需要更长的超时时间（3分钟）
const MULT_AGENT_TIMEOUT = 180000

export interface AgentDefinition {
  name: string
  instruction: string
  tools?: string[]
}

// 执行步骤
export interface ExecutionStep {
  agentName: string
  input: string
  output: string
  timestamp: string
  durationMs: number
  status: string
  errorMessage?: string
}

export interface SequentialRequest {
  agents: AgentDefinition[]
  input: string
}

export interface SequentialResult {
  output: string
  agentCount: number
  steps: ExecutionStep[]
  totalDurationMs: number
}

export interface ParallelRequest {
  agents: AgentDefinition[]
  input: string
}

export interface ParallelResult {
  outputs: Record<string, string>
  agentCount: number
  steps: ExecutionStep[]
  totalDurationMs: number
}

export interface RoutingRequest {
  agents: AgentDefinition[]
  input: string
}

export interface RoutingResult {
  output: string
  selectedAgent?: string
  steps: ExecutionStep[]
  totalDurationMs: number
}

export interface LoopRequest {
  agent: AgentDefinition
  input: string
  maxIterations: number
  exitKeyword?: string
}

export interface LoopResult {
  output: string
  maxIterations: number
  steps: ExecutionStep[]
  totalDurationMs: number
}

// 编排管理相关接口
export interface OrchestrationAgentConfig {
  name: string
  instruction: string
  tools?: string[]
  metadata?: Record<string, any>
}

export interface MultiAgentOrchestration {
  id?: string
  workspaceId?: string
  name: string
  description?: string
  mode: 'sequential' | 'parallel' | 'routing' | 'loop'
  agents: OrchestrationAgentConfig[]
  loopConfig?: {
    maxIterations?: number
    exitKeyword?: string
  }
  systemPrompt?: string
  welcomeMessage?: string
  appId?: string
  publishToken?: string
  status: 'draft' | 'published' | 'archived'
  createdBy?: string
  publishedAt?: string
  metadata?: Record<string, any>
  createdAt?: string
  updatedAt?: string
}

export interface ExecuteRequest {
  input: string
}

export interface ExecuteResult {
  output: string
}

export interface DiagnoseFaultRequest {
  faultCaseId: string
  workspaceId?: string
  equipmentId?: string
  equipmentModel?: string
  faultTitle?: string
  faultDescription?: string
  severity?: string
  mode?: 'single' | 'multi-expert' | 'debate'
}

export interface DiagnoseFaultResponse {
  rootCause: string
  confidence: number
  recommendedPath: string
  explanation: string
  callChain: AgentCallRecord[]
  debateRounds: number
}

export const multiAgentApi = {
  // 顺序执行多个 Agent
  sequentialExecute: (data: SequentialRequest) =>
    post<SequentialResult>('/multi-agent/sequential', data, { timeout: MULT_AGENT_TIMEOUT }),

  // 并行执行多个 Agent
  parallelExecute: (data: ParallelRequest) =>
    post<ParallelResult>('/multi-agent/parallel', data, { timeout: MULT_AGENT_TIMEOUT }),

  // 路由执行
  routingExecute: (data: RoutingRequest) =>
    post<RoutingResult>('/multi-agent/routing', data, { timeout: MULT_AGENT_TIMEOUT }),

  // 循环执行
  loopExecute: (data: LoopRequest) =>
    post<LoopResult>('/multi-agent/loop', data, { timeout: MULT_AGENT_TIMEOUT }),

  // ========== 编排管理 API ==========

  // 创建编排
  createOrchestration: (data: MultiAgentOrchestration) =>
    post<MultiAgentOrchestration>('/multi-agent/orchestrations', data),

  // 更新编排
  updateOrchestration: (id: string, data: Partial<MultiAgentOrchestration>) =>
    put<MultiAgentOrchestration>(`/multi-agent/orchestrations/${id}`, data),

  // 获取编排详情
  getOrchestration: (id: string) =>
    get<MultiAgentOrchestration>(`/multi-agent/orchestrations/${id}`),

  // 获取编排列表
  listOrchestrations: (workspaceId: string, page = 0, size = 10) =>
    get<{ content: MultiAgentOrchestration[]; totalElements: number }>(
      `/multi-agent/orchestrations?workspaceId=${workspaceId}&page=${page}&size=${size}`
    ),

  // 获取所有已发布的编排列表（用于应用配置选择）
  listPublishedOrchestrations: () =>
    get<MultiAgentOrchestration[]>('/multi-agent/orchestrations/published'),

  // 删除编排
  deleteOrchestration: (id: string) =>
    del<void>(`/multi-agent/orchestrations/${id}`),

  // 发布编排
  publishOrchestration: (id: string, appId?: string) =>
    post<MultiAgentOrchestration>(`/multi-agent/orchestrations/${id}/publish${appId ? `?appId=${appId}` : ''}`),

  // 取消发布
  unpublishOrchestration: (id: string) =>
    post<MultiAgentOrchestration>(`/multi-agent/orchestrations/${id}/unpublish`),

  // 执行已保存的编排
  executeOrchestration: (id: string, data: ExecuteRequest) =>
    post<ExecuteResult>(`/multi-agent/orchestrations/${id}/execute`, data, { timeout: MULT_AGENT_TIMEOUT }),

  // 公开执行 API（通过发布令牌）
  publicExecute: (token: string, data: ExecuteRequest) =>
    post<ExecuteResult>(`/multi-agent/public/${token}/execute`, data, { timeout: MULT_AGENT_TIMEOUT }),

  // 故障诊断
  diagnoseFault: (data: DiagnoseFaultRequest) =>
    post<DiagnoseFaultResponse>('/multi-agent/diagnose', data, { timeout: MULT_AGENT_TIMEOUT }),
}

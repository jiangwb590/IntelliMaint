import { get, post, put, del } from './api'
import { useAuthStore } from '@/store/authStore'
import type { Workflow, WorkflowExecution, PaginatedResponse, PageRequest } from '@/types'

export const workflowApi = {
  // 获取工作流列表
  getWorkflows: (params?: PageRequest & { workspaceId?: string }) => {
    const workspaceId = params?.workspaceId || useAuthStore.getState().workspaceId
    // 如果 workspaceId 存在，则添加到查询参数中
    const queryParams = workspaceId ? { ...params, workspaceId } : params
    return get<PaginatedResponse<Workflow>>('/workflows', queryParams)
  },

  // 获取工作流详情
  getWorkflow: (id: string) =>
    get<Workflow>(`/workflows/${id}`),

  // 创建工作流
  createWorkflow: (data: Partial<Workflow>) =>
    post<Workflow>('/workflows', data),

  // 更新工作流
  updateWorkflow: (id: string, data: Partial<Workflow>) =>
    put<Workflow>(`/workflows/${id}`, data),

  // 删除工作流
  deleteWorkflow: (id: string) =>
    del<void>(`/workflows/${id}`),

  // 发布工作流
  publishWorkflow: (id: string) =>
    post<Workflow>(`/workflows/${id}/publish`, {}),

  // 取消发布工作流
  unpublishWorkflow: (id: string) =>
    post<Workflow>(`/workflows/${id}/unpublish`, {}),

  // 执行工作流
  executeWorkflow: (id: string, inputs: Record<string, any>) =>
    post<WorkflowExecution>(`/workflows/${id}/execute`, inputs),

  // 获取执行历史
  getExecutions: (workflowId: string, params?: PageRequest) =>
    get<PaginatedResponse<WorkflowExecution>>(`/workflows/${workflowId}/runs`, params),

  // 获取执行详情
  getExecution: (executionId: string) =>
    get<WorkflowExecution>(`/workflows/executions/${executionId}`),

  // 获取节点执行日志
  getNodeLogs: (executionId: string, nodeId: string) =>
    get<any>(`/workflows/executions/${executionId}/nodes/${nodeId}/logs`),

  // 工作流版本管理
  getVersions: (workflowId: string) =>
    get<any[]>(`/workflows/${workflowId}/versions`),

  getVersion: (workflowId: string, versionNumber: number) =>
    get<any>(`/workflows/${workflowId}/versions/${versionNumber}`),

  createVersion: (workflowId: string, description?: string) =>
    post<any>(`/workflows/${workflowId}/versions${description ? `?description=${encodeURIComponent(description)}` : ''}`),

  publishVersion: (workflowId: string, description?: string) =>
    post<any>(`/workflows/${workflowId}/versions/publish${description ? `?description=${encodeURIComponent(description)}` : ''}`),

  rollbackToVersion: (workflowId: string, versionNumber: number) =>
    post<any>(`/workflows/${workflowId}/versions/${versionNumber}/rollback`, {}),

  deleteVersion: (versionId: string) =>
    del<void>(`/workflows/versions/${versionId}`),

  getCurrentVersion: (workflowId: string) =>
    get<any>(`/workflows/${workflowId}/versions/current`),

  setCurrentVersion: (versionId: string) =>
    post<void>(`/workflows/versions/${versionId}/set-current`, {}),

  // Agent执行
  executeAgent: (data: { prompt: string; sessionId?: string; tools?: string[] }) =>
    post<any>('/agent/execute', data),

  // 清除Agent会话
  clearAgentSession: (sessionId: string) =>
    del<void>(`/agent/session/${sessionId}`),

  // 导出工作流为 DSL
  exportDsl: async (id: string) => {
    const response = await fetch(`/api/v1/workflows/${id}/export`, {
      headers: {
        'Authorization': `Bearer ${useAuthStore.getState().token}`,
      },
    })
    if (!response.ok) {
      throw new Error('导出失败')
    }
    return response.text()
  },

  // 验证 DSL 格式
  validateDsl: (dslJson: string) =>
    post<{ valid: boolean; name?: string; description?: string }>('/workflows/validate-dsl', dslJson, {
      headers: {
        'Content-Type': 'application/json',
      },
    }),

  // 导入工作流 DSL
  importDsl: (dslJson: string, name?: string) =>
    post<Workflow>(`/workflows/import${name ? `?name=${encodeURIComponent(name)}` : ''}`, dslJson, {
      headers: {
        'Content-Type': 'application/json',
      },
    }),

  // 获取执行日志
  getExecutionLogs: (executionId: string) =>
    get<ExecutionLog[]>(`/workflows/executions/${executionId}/logs`),

  // 回滚工作流执行到指定节点
  rollbackExecution: (executionId: string, rollbackToNode: string) =>
    post<void>(`/workflows/executions/${executionId}/rollback`, { rollbackToNode }),
}

export interface ExecutionLog {
  id: string
  executionId: string
  nodeId: string
  nodeType: string
  nodeName: string
  status: string
  inputs: Record<string, any>
  outputs: Record<string, any>
  errorInfo: Record<string, any>
  startedAt: string
  completedAt: string
  durationMs: number
  retryCount: number
  createdAt: string
}

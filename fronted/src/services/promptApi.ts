import { get, post, del, put } from './api'

// ========== 类型定义 ==========

export interface PromptTemplate {
  id: string
  workspaceId: string
  appId?: string
  promptKey: string
  name: string
  description?: string
  currentVersion: string
  status: string
  tags?: Record<string, any>
  category: string
  createdAt: string
  updatedAt: string
  versionCount: number
  latestVersion?: PromptVersion
}

export interface PromptVersion {
  id: string
  templateId: string
  version: string
  content: string
  systemPrompt?: string
  variables?: Record<string, any>
  fewShotExamples?: Record<string, any>
  modelConfig?: Record<string, any>
  status: string
  isDefault: boolean
  trafficPercentage: number
  changeLog?: string
  metrics?: Record<string, any>
  createdAt: string
}

export interface CreatePromptRequest {
  promptKey: string
  name: string
  description?: string
  appId?: string
  category?: string
  tags?: Record<string, any>
  content: string
  systemPrompt?: string
  variables?: Record<string, any>
  fewShotExamples?: Record<string, any>
  modelConfig?: Record<string, any>
  changeLog?: string
}

export interface CreateVersionRequest {
  content: string
  systemPrompt?: string
  variables?: Record<string, any>
  fewShotExamples?: Record<string, any>
  modelConfig?: Record<string, any>
  changeLog?: string
  setAsDefault?: boolean
}

export interface RenderPromptRequest {
  templateId?: string
  version?: string
  variables?: Record<string, any>
  includeSystemPrompt?: boolean
}

export interface RenderPromptResponse {
  renderedContent: string
  systemPrompt?: string
  variablesUsed: Record<string, any>
}

export interface DiffLine {
  type: 'added' | 'removed' | 'unchanged'
  content: string
  lineNumber1?: number
  lineNumber2?: number
}

export interface PromptDiff {
  version1: string
  version2: string
  content1: string
  content2: string
  contentDiff: DiffLine[]
  systemPrompt1?: string
  systemPrompt2?: string
  systemPromptDiff?: DiffLine[]
}

export interface PageResult<T> {
  content?: T[]
  list?: T[]  // 后端返回格式
  totalElements?: number
  total?: number  // 后端返回格式
  totalPages: number
  size: number
  number: number
  page?: number  // 后端返回格式
}

// ========== API 接口 ==========

export const promptApi = {
  // 获取 Prompt 列表
  list: (page = 0, size = 20) =>
    get<PageResult<PromptTemplate>>('/prompts', { page, size }),

  // 创建 Prompt
  create: (data: CreatePromptRequest) =>
    post<PromptTemplate>('/prompts', data),

  // 获取 Prompt 详情
  get: (templateId: string) =>
    get<PromptTemplate>(`/prompts/${templateId}`),

  // 删除 Prompt（如果有删除接口的话）
  delete: (templateId: string) =>
    del<void>(`/prompts/${templateId}`),

  // ========== 版本管理 ==========

  // 获取所有版本
  getVersions: (templateId: string) =>
    get<PromptVersion[]>(`/prompts/${templateId}/versions`),

  // 获取指定版本
  getVersion: (templateId: string, version: string) =>
    get<PromptVersion>(`/prompts/${templateId}/versions/${version}`),

  // 创建新版本
  createVersion: (templateId: string, data: CreateVersionRequest) =>
    post<PromptVersion>(`/prompts/${templateId}/versions`, data),

  // 设置默认版本
  setDefaultVersion: (templateId: string, version: string) =>
    post<void>(`/prompts/${templateId}/versions/${version}/default`),

  // 版本对比
  compareVersions: (templateId: string, v1: string, v2: string) =>
    get<PromptDiff>(`/prompts/${templateId}/compare`, { v1, v2 }),

  // ========== Prompt 渲染 ==========

  // 渲染 Prompt
  render: (data: RenderPromptRequest) =>
    post<RenderPromptResponse>('/prompts/render', data),

  // ========== A/B 测试 ==========

  // 更新流量分配
  updateTraffic: (templateId: string, versionPercentages: Record<string, number>) =>
    post<void>(`/prompts/${templateId}/traffic`, versionPercentages),

  // ========== 建议问题 ==========

  // 生成建议问题
  generateSuggestions: (data: {
    appId: string
    conversationId?: string
    lastUserMessage: string
    lastAssistantMessage: string
    history?: { role: string; content: string }[]
  }): Promise<{ questions: string[] }> =>
    post('/chat/suggestions', data),
}

import { get, post, put, del } from './api'

// LLM 提供商信息
export interface ProviderInfo {
  id: string
  name: string
  description: string
  requiresApiKey: boolean
  requiresBaseUrl: boolean
  defaultBaseUrl?: string
  defaultModel?: string
  defaultEmbeddingModel?: string
  supportedModels: string[]
  supportedEmbeddingModels: string[]
}

// LLM 配置
export interface LlmConfig {
  id: string
  name: string
  provider: string
  providerName: string
  baseUrl?: string
  defaultModel?: string
  enabled: boolean
  isDefault: boolean
  createdAt: string
  updatedAt: string
}

// 创建/更新配置请求
export interface CreateLlmConfigRequest {
  name: string
  provider: string
  apiKey: string
  baseUrl?: string
  defaultModel?: string
  enabled?: boolean
  isDefault?: boolean
}

// 获取支持的提供商列表
export const getSupportedProviders = () =>
  get<ProviderInfo[]>('/llm-configs/providers')

// 获取工作空间的 LLM 配置列表
export const listConfigs = () =>
  get<LlmConfig[]>('/llm-configs')

// 获取工作空间的启用的 LLM 配置
export const listEnabledConfigs = () =>
  get<LlmConfig[]>('/llm-configs/enabled')

// 获取工作空间的默认 LLM 配置
export const getDefaultConfig = () =>
  get<LlmConfig>('/llm-configs/default')

// 获取 LLM 配置详情
export const getConfig = (id: string) =>
  get<LlmConfig>(`/llm-configs/${id}`)

// 创建 LLM 配置
export const createConfig = (data: CreateLlmConfigRequest) =>
  post<LlmConfig>('/llm-configs', data)

// 更新 LLM 配置
export const updateConfig = (id: string, data: CreateLlmConfigRequest) =>
  put<LlmConfig>(`/llm-configs/${id}`, data)

// 删除 LLM 配置
export const deleteConfig = (id: string) =>
  del<void>(`/llm-configs/${id}`)

// 设置默认配置
export const setDefaultConfig = (id: string) =>
  post<void>(`/llm-configs/${id}/set-default`)

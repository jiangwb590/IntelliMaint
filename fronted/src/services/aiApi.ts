import { get, post } from './api'
import type { ModelConfig, PromptTemplate, PromptVersion } from '@/types'
import { useAuthStore } from '@/store/authStore'

// AI聊天请求
export interface ChatRequest {
  model: string
  messages: { role: 'user' | 'assistant' | 'system'; content: string }[]
  temperature?: number
  maxTokens?: number
  stream?: boolean
}

// 后端返回的原始响应格式 (OpenAI风格)
interface RawChatResponse {
  id?: string
  model?: string
  choices?: Array<{
    index: number
    message: {
      role: string
      content: string
    }
    finishReason?: string
  }>
  usage?: {
    promptTokens?: number
    completionTokens?: number
    totalTokens?: number
  }
}

// AI聊天响应 (前端使用的扁平格式)
export interface ChatResponse {
  content: string
  model: string
  usage?: {
    promptTokens: number
    completionTokens: number
    totalTokens: number
  }
}

// 调试对话请求
export interface DebugChatRequest {
  appId: string
  conversationId?: string
  content: string
  systemPrompt?: string
  model?: string
  temperature?: number
  maxTokens?: number
  history?: { role: string; content: string }[]
  enableLongTermMemory?: boolean
  contentReview?: {
    enabled: boolean
    inputReview: boolean
    outputReview: boolean
    sensitiveWords: string[]
    action: 'block' | 'replace' | 'warn'
  }
  // 智能体编排ID（可选，如果设置则使用多智能体执行）
  agentOrchestrationId?: string
}

// 调试对话响应
export interface DebugChatResponse {
  conversationId: string
  userMessageId: string
  assistantMessageId: string
  content: string
  model: string
  inputTokens?: number
  outputTokens?: number
  memoryGenerated?: boolean
}

// 嵌入请求
export interface EmbeddingRequest {
  model: string
  input: string | string[]
}

export const aiApi = {
  // 聊天
  chat: async (data: ChatRequest): Promise<ChatResponse> => {
    const raw: RawChatResponse = await post<RawChatResponse>('/ai/chat', data)
    // 将 OpenAI 风格的响应转换为扁平格式
    const content = raw.choices?.[0]?.message?.content || ''
    return {
      content,
      model: raw.model || data.model,
      usage: raw.usage ? {
        promptTokens: raw.usage.promptTokens || 0,
        completionTokens: raw.usage.completionTokens || 0,
        totalTokens: raw.usage.totalTokens || 0,
      } : undefined,
    }
  },

  // 调试对话（支持长期记忆）
  debugChat: async (data: DebugChatRequest): Promise<DebugChatResponse> => {
    return await post<DebugChatResponse>('/chat/debug', data)
  },

  // 流式调试对话（SSE）
  debugChatStream: (
    data: DebugChatRequest,
    onChunk: (chunk: string) => void,
    onComplete: () => void,
    onError: (error: Error) => void
  ): (() => void) => {
    const controller = new AbortController()
    const baseUrl = import.meta.env.VITE_API_BASE_URL || '/api/v1'
    const url = `${baseUrl}/chat/debug/stream`
    
    // 从 Zustand store 获取认证信息
    const { token, user, workspaceId } = useAuthStore.getState()
    
    // 默认工作空间 ID（当用户没有工作空间时使用）
    const DEFAULT_WORKSPACE_ID = '00000000-0000-0000-0000-000000000001'
    const effectiveWorkspaceId = (workspaceId && workspaceId !== user?.id) 
      ? workspaceId 
      : DEFAULT_WORKSPACE_ID
    
    fetch(url, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${token}`,
        'X-User-Id': user?.id || '',
        'X-Workspace-Id': effectiveWorkspaceId,
      },
      body: JSON.stringify(data),
      signal: controller.signal,
    })
      .then(async response => {
        if (!response.ok) {
          // 尝试解析错误响应体
          try {
            const errorData = await response.json()
            const errorMsg = errorData?.message || errorData?.error || `HTTP error! status: ${response.status}`
            throw new Error(errorMsg)
          } catch (_e) {
            throw new Error(`HTTP error! status: ${response.status}`)
          }
        }
        
        const reader = response.body?.getReader()
        if (!reader) {
          throw new Error('No response body')
        }
        
        const decoder = new TextDecoder()
        let buffer = ''
        
        // eslint-disable-next-line no-constant-condition
        while (true) {
          const { done, value } = await reader.read()
          if (done) break
          
          buffer += decoder.decode(value, { stream: true })
          
          // 处理 SSE 格式或纯文本
          const lines = buffer.split('\n')
          buffer = lines.pop() || ''
          
          for (const line of lines) {
            const trimmedLine = line.trim()
            if (!trimmedLine || trimmedLine.startsWith(':')) {
              continue
            }
            
            if (trimmedLine.startsWith('data:')) {
              const data = trimmedLine.slice(5).trim()
              if (data && data !== '[DONE]') {
                // conversation-service 返回的是纯文本，直接使用
                onChunk(data)
              }
            } else {
              // 非 SSE 格式，直接返回纯文本
              onChunk(trimmedLine)
            }
          }
        }
        
        onComplete()
      })
      .catch(error => {
        if (error.name !== 'AbortError') {
          onError(error)
        }
      })
    
    return () => controller.abort()
  },

  // 流式聊天（使用WebSocket或EventSource）
  chatStream: (data: ChatRequest, onMessage: (chunk: string) => void, onComplete: () => void) => {
    const eventSource = new EventSource(
      `/api/v1/ai/chat/stream?` +
        new URLSearchParams({
          model: data.model,
          messages: JSON.stringify(data.messages),
          temperature: String(data.temperature || 0.7),
          maxTokens: String(data.maxTokens || 2048),
        })
    )

    eventSource.onmessage = (event) => {
      const data = JSON.parse(event.data)
      if (data.content) {
        onMessage(data.content)
      }
      if (data.done) {
        onComplete()
        eventSource.close()
      }
    }

    eventSource.onerror = () => {
      eventSource.close()
      onComplete()
    }

    return () => eventSource.close()
  },

  // 获取嵌入向量
  getEmbeddings: (data: EmbeddingRequest) =>
    post<any>('/ai/embeddings', data),

  // 获取可用模型列表
  getModels: () =>
    get<{ id: string; name: string; provider: string }[]>('/ai/models'),
}

// Prompt管理API
export const promptApi = {
  // 获取Prompt列表
  getPrompts: (params?: { page?: number; size?: number }) =>
    get<any>('/prompts', params),

  // 获取Prompt详情
  getPrompt: (id: string) =>
    get<PromptTemplate>(`/prompts/${id}`),

  // 创建Prompt
  createPrompt: (data: Partial<PromptTemplate>) =>
    post<PromptTemplate>('/prompts', data),

  // 创建版本
  createVersion: (templateId: string, data: Partial<PromptVersion>) =>
    post<PromptVersion>(`/prompts/${templateId}/versions`, data),

  // 获取版本列表
  getVersions: (templateId: string) =>
    get<PromptVersion[]>(`/prompts/${templateId}/versions`),

  // 获取指定版本
  getVersion: (templateId: string, version: string) =>
    get<PromptVersion>(`/prompts/${templateId}/versions/${version}`),

  // 设置默认版本
  setDefaultVersion: (templateId: string, version: string) =>
    post<void>(`/prompts/${templateId}/versions/${version}/default`),

  // 对比版本
  compareVersions: (templateId: string, v1: string, v2: string) =>
    get<any>(`/prompts/${templateId}/compare`, { v1, v2 }),

  // 渲染Prompt
  renderPrompt: (data: { templateId: string; version?: string; variables?: Record<string, any> }) =>
    post<any>('/prompts/render', data),

  // 更新流量分配
  updateTrafficAllocation: (templateId: string, versionPercentages: Record<string, number>) =>
    post<void>(`/prompts/${templateId}/traffic`, versionPercentages),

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
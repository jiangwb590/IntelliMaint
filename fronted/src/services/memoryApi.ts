import { get, post, put, del } from './api'

export interface LongTermMemory {
  id: string
  appId: string
  conversationId?: string
  memoryType: 'summary' | 'fact' | 'preference' | 'event'
  content: string
  importanceScore: number
  sourceMessageIds?: string[]
  keywords?: string[]
  accessCount: number
  lastUsedAt?: string
  expiresAt?: string
  isActive: boolean
  createdAt: string
  updatedAt: string
}

export interface LongTermMemoryContext {
  context: string
  memoryCount: number
}

const BASE_URL = '/memories'

export const memoryApi = {
  /**
   * 获取应用的所有记忆
   */
  getMemoriesByAppId: (appId: string) =>
    get<LongTermMemory[]>(`${BASE_URL}/app/${appId}`),

  /**
   * 获取指定类型的记忆
   */
  getMemoriesByType: (appId: string, memoryType: string) =>
    get<LongTermMemory[]>(`${BASE_URL}/app/${appId}/type/${memoryType}`),

  /**
   * 搜索记忆
   */
  searchMemories: (appId: string, keyword: string) =>
    get<LongTermMemory[]>(`${BASE_URL}/app/${appId}/search`, { keyword }),

  /**
   * 获取上下文记忆
   */
  getContextMemories: (appId: string, maxMemories: number = 5) =>
    get<string>(`${BASE_URL}/app/${appId}/context`, { maxMemories }),

  /**
   * 手动生成摘要
   */
  generateSummary: (appId: string, conversationId: string) =>
    post<LongTermMemory>(`${BASE_URL}/app/${appId}/conversation/${conversationId}/summary`),

  /**
   * 添加用户偏好
   */
  addPreference: (appId: string, preference: string, importanceScore?: number) =>
    post<LongTermMemory>(`${BASE_URL}/app/${appId}/preference`, null, { preference, importanceScore }),

  /**
   * 添加关键事实
   */
  addFact: (appId: string, fact: string, importanceScore?: number, keywords?: string[]) =>
    post<LongTermMemory>(`${BASE_URL}/app/${appId}/fact`, null, { fact, importanceScore, keywords: keywords?.join(',') }),

  /**
   * 更新记忆重要性
   */
  updateImportance: (memoryId: string, importanceScore: number) =>
    put<LongTermMemory>(`${BASE_URL}/${memoryId}/importance`, null, { importanceScore }),

  /**
   * 删除记忆
   */
  deleteMemory: (memoryId: string) =>
    del<void>(`${BASE_URL}/${memoryId}`),

  /**
   * 删除应用的所有记忆
   */
  deleteAllMemories: (appId: string) =>
    del<void>(`${BASE_URL}/app/${appId}`),
}

// 记忆类型标签映射
export const MEMORY_TYPE_LABELS: Record<string, string> = {
  summary: '对话摘要',
  fact: '关键事实',
  preference: '用户偏好',
  event: '重要事件',
}

// 记忆类型颜色映射
export const MEMORY_TYPE_COLORS: Record<string, string> = {
  summary: 'blue',
  fact: 'green',
  preference: 'orange',
  event: 'purple',
}

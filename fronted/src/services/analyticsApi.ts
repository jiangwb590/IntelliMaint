import { get } from './api'
import type { PaginatedResponse, PageRequest } from '@/types'

export interface DashboardOverview {
  // Token 统计
  todayTokenUsage: number
  weekTokenUsage: number
  monthTokenUsage: number
  tokenUsageTrend: number // 环比增长百分比

  // API 调用统计
  todayApiCalls: number
  weekApiCalls: number
  monthApiCalls: number
  apiCallsTrend: number

  // 活跃用户
  todayDau: number
  weekMau: number
  dauTrend: number

  // 对话统计
  todayConversations: number
  todayMessages: number
  conversationTrend: number

  // 错误率
  errorRate: number
  errorRateTrend: number

  // 平均延迟
  avgLatencyMs: number
  latencyTrend: number
}

export interface TimeSeriesData {
  data: {
    date: string
    value: number
    label?: string
  }[]
}

export interface ModelUsageStats {
  modelStats: {
    modelName: string
    callCount: number
    tokenTotal: number
    avgLatencyMs: number
    percentage: number
  }[]
}

export interface AppUsageRank {
  appId: string
  appName: string
  totalCalls: number
  totalTokens: number
  userCount: number
}

export interface ConversationStats {
  totalConversations: number
  totalMessages: number
  avgMessagesPerConversation: number
  avgResponseTimeMs: number
}

export interface UserActivityStats {
  newUsers: number
  activeUsers: number
  retentionRate: number
}

export interface PluginUsageStats {
  pluginId: string
  pluginName: string
  callCount: number
  successRate: number
  avgResponseTimeMs: number
}

export interface CostStats {
  totalCost: string | number
  costTrend: number
  avgDailyCost: string | number
  costByModel: {
    modelName: string
    cost: string | number
    percentage: number
    inputCost: string | number
    outputCost: string | number
  }[]
  dailyCost: TimeSeriesData
}

export const analyticsApi = {
  // ========== 仪表板概览 ==========
  
  // 获取工作空间仪表板概览
  getDashboardOverview: (workspaceId: string) =>
    get<DashboardOverview>('/analytics/dashboard/overview', undefined, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用仪表板概览
  getAppDashboardOverview: (appId: string, workspaceId: string) =>
    get<DashboardOverview>(`/analytics/apps/${appId}/overview`, undefined, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== Token 统计 ==========
  
  // 获取 Token 使用趋势
  getTokenUsageTrend: (workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>('/analytics/tokens/trend', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用 Token 使用趋势
  getAppTokenUsageTrend: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>(`/analytics/apps/${appId}/tokens/trend`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== API 调用统计 ==========
  
  // 获取 API 调用趋势
  getApiCallsTrend: (workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>('/analytics/api-calls/trend', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用 API 调用趋势
  getAppApiCallsTrend: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>(`/analytics/apps/${appId}/api-calls/trend`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 活跃用户统计 ==========
  
  // 获取活跃用户趋势
  getActiveUserTrend: (workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>('/analytics/active-users/trend', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用活跃用户趋势
  getAppActiveUserTrend: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>(`/analytics/apps/${appId}/active-users/trend`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 模型使用统计 ==========
  
  // 获取模型使用统计
  getModelUsageStats: (workspaceId: string, startDate: string, endDate: string) =>
    get<ModelUsageStats>('/analytics/models/usage', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用模型使用统计
  getAppModelUsageStats: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<ModelUsageStats>(`/analytics/apps/${appId}/models/usage`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 应用使用排名 ==========
  
  // 获取应用使用排名
  getAppUsageRank: (workspaceId: string, startDate: string, endDate: string, limit: number = 10) =>
    get<AppUsageRank[]>('/analytics/apps/rank', { startDate, endDate, limit }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 对话统计 ==========
  
  // 获取对话统计
  getConversationStats: (workspaceId: string, startDate: string, endDate: string) =>
    get<ConversationStats>('/analytics/conversations/stats', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用对话统计
  getAppConversationStats: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<ConversationStats>(`/analytics/apps/${appId}/conversations/stats`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取对话趋势
  getConversationTrend: (workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>('/analytics/conversations/trend', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用对话趋势
  getAppConversationTrend: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>(`/analytics/apps/${appId}/conversations/trend`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 用户活动统计 ==========
  
  // 获取用户活动统计
  getUserActivityStats: (workspaceId: string, startDate: string, endDate: string) =>
    get<UserActivityStats>('/analytics/users/activity', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用用户活动统计
  getAppUserActivityStats: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<UserActivityStats>(`/analytics/apps/${appId}/users/activity`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取用户留存趋势
  getUserRetentionTrend: (workspaceId: string, startDate: string, endDate: string) =>
    get<TimeSeriesData>('/analytics/users/retention', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 插件使用统计 ==========
  
  // 获取插件使用统计
  getPluginUsageStats: (workspaceId: string, startDate: string, endDate: string) =>
    get<PluginUsageStats[]>('/analytics/plugins/usage', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用插件使用统计
  getAppPluginUsageStats: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<PluginUsageStats[]>(`/analytics/apps/${appId}/plugins/usage`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // ========== 成本统计 ==========
  
  // 获取成本统计
  getCostStats: (workspaceId: string, startDate: string, endDate: string) =>
    get<CostStats>('/analytics/cost/stats', { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),

  // 获取应用成本统计
  getAppCostStats: (appId: string, workspaceId: string, startDate: string, endDate: string) =>
    get<CostStats>(`/analytics/apps/${appId}/cost/stats`, { startDate, endDate }, {
      headers: { 'X-Workspace-Id': workspaceId }
    }),
}

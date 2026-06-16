/**
 * @deprecated 后端 app-service 模块已移除，以下 API 调用将不再生效。
 * 保留此文件仅供参考，相关页面（MyApps、AppDetail、AppMarket）已归档。
 */
import { get, post, put, del } from './api'
import { useAuthStore } from '@/store/authStore'
import type { App, ApiKey, PaginatedResponse, PageRequest } from '@/types'

export const appApi = {
  // 获取应用列表
  getApps: async (params?: PageRequest & { workspaceId?: string; mode?: string }) => {
    let workspaceId = params?.workspaceId || useAuthStore.getState().workspaceId
    
    // 如果 workspaceId 为空，尝试使用用户的 ID 作为默认值
    if (!workspaceId) {
      const user = useAuthStore.getState().user
      if (user?.id) {
        workspaceId = user.id
        // 更新 store 中的 workspaceId
        useAuthStore.getState().setWorkspaceId(user.id)
      }
    }
    
    if (!workspaceId) {
      throw new Error('Workspace ID is required')
    }
    return get<PaginatedResponse<App>>('/apps', { ...params, workspaceId })
  },

  // 获取应用详情
  getApp: (id: string) =>
    get<App>(`/apps/${id}`),

  // 创建应用
  createApp: (data: Partial<App>) => {
    // 确保 workspaceId 有值
    const state = useAuthStore.getState()
    if (!data.workspaceId && state.workspaceId) {
      data.workspaceId = state.workspaceId
    } else if (!data.workspaceId && state.user?.id) {
      data.workspaceId = state.user.id
    }
    return post<App>('/apps', data)
  },

  // 更新应用
  updateApp: (id: string, data: Partial<App>) =>
    put<App>(`/apps/${id}`, data),

  // 删除应用
  deleteApp: (id: string) =>
    del<void>(`/apps/${id}`),

  // 发布应用
  publishApp: (id: string) =>
    post<App>(`/apps/${id}/publish`),

  // 取消发布应用
  unpublishApp: (id: string) =>
    post<App>(`/apps/${id}/unpublish`),

  // 复制应用
  copyApp: (id: string) =>
    post<App>(`/apps/${id}/copy`),

  // 获取应用市场列表
  getMarketApps: (params?: PageRequest) =>
    get<PaginatedResponse<App>>('/apps/market', params),

  // API Key管理
  getApiKeys: (appId: string) =>
    get<ApiKey[]>(`/apps/${appId}/api-keys`),

  createApiKey: (appId: string, data: { name: string }) =>
    post<ApiKey>(`/apps/${appId}/api-keys`, data),

  revokeApiKey: (appId: string, keyId: string) =>
    post<void>(`/apps/${appId}/api-keys/${keyId}/revoke`),

  deleteApiKey: (appId: string, keyId: string) =>
    del<void>(`/apps/${appId}/api-keys/${keyId}`),

  // 获取发布历史
  getPublishHistory: (appId: string, page = 0, size = 10) =>
    get<{ content: PublishHistoryItem[]; totalElements: number; totalPages: number }>(`/apps/${appId}/publish-history`, { page, size }),

  // ============ 发布渠道 ============
  
  // 获取应用的所有发布渠道
  getPublishChannels: (appId: string) =>
    get<PublishChannel[]>('/publish-channels/app/' + appId),

  // 发布网页版渠道
  publishWebChannel: (appId: string) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/web/publish`),

  // 重新生成网页版链接
  regenerateWebChannel: (appId: string) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/web/regenerate`),

  // 配置微信公众号渠道
  configureWechatChannel: (appId: string, config: WechatConfig) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/wechat/configure`, config),

  // 配置飞书渠道
  configureFeishuChannel: (appId: string, config: FeishuConfig) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/feishu/configure`, config),

  // 发布渠道
  publishChannel: (appId: string, channelType: string) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/${channelType}/publish`),

  // 停止发布渠道
  unpublishChannel: (appId: string, channelType: string) =>
    post<PublishChannel>(`/publish-channels/app/${appId}/${channelType}/unpublish`),

  // 删除渠道配置
  deleteChannel: (appId: string, channelType: string) =>
    del<void>(`/publish-channels/app/${appId}/${channelType}`),
}

export interface PublishHistoryItem {
  id: string
  appId: string
  versionNumber: number
  publishedBy: string
  publishedByName: string
  publishedAt: string
  description?: string
  modelConfig?: string
  createdAt: string
}

export interface PublishChannel {
  id?: string
  appId: string
  channelType: 'web' | 'wechat' | 'feishu'
  channelName: string
  status: 'unconfigured' | 'configured' | 'published' | 'disabled'
  accessUrl?: string
  config?: WechatConfig | FeishuConfig
  createdAt?: string
  updatedAt?: string
  publishedAt?: string
}

export interface WechatConfig {
  serverIp?: string
  serverUrl?: string
  appId: string
  appSecret: string
  token: string
  serverToken?: string
}

export interface FeishuConfig {
  appId: string
  appSecret: string
  eventUrl?: string
  eventUrlPath?: string
  eventToken?: string
}
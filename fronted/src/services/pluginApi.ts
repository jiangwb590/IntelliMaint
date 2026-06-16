/**
 * @deprecated 后端 plugin-service 模块已移除，以下 API 调用将不再生效。
 * 保留此文件仅供参考，相关页面（PluginMarket）已归档。
 */
import { get, post, put, del } from './api'
import { useAuthStore } from '@/store/authStore'
import type { Plugin, PaginatedResponse, PageRequest } from '@/types'

export const pluginApi = {
  // 获取插件列表
  getPlugins: (params?: PageRequest & { workspaceId?: string }) => {
    const workspaceId = params?.workspaceId || useAuthStore.getState().workspaceId
    if (!workspaceId) {
      throw new Error('Workspace ID is required')
    }
    return get<Plugin[]>('/plugins', { ...params, workspaceId })
  },

  // 获取插件市场列表
  getMarketPlugins: () =>
    get<Plugin[]>('/plugins/market'),

  // 获取插件详情
  getPlugin: (id: string) =>
    get<Plugin>(`/plugins/${id}`),

  // 创建插件
  createPlugin: (data: any) =>
    post<Plugin>('/plugins', data),

  // 更新插件
  updatePlugin: (id: string, data: Partial<Plugin>) =>
    put<Plugin>(`/plugins/${id}`, data),

  // 删除插件
  deletePlugin: (id: string) =>
    del<void>(`/plugins/${id}`),

  // 安装插件
  installPlugin: (id: string, workspaceId: string) =>
    post<void>(`/plugins/${id}/install?workspaceId=${workspaceId}`),

  // 卸载插件
  uninstallPlugin: (id: string, workspaceId: string) =>
    post<void>(`/plugins/${id}/uninstall?workspaceId=${workspaceId}`),

  // 测试插件
  testPlugin: (id: string, inputs: Record<string, any>) =>
    post<any>(`/plugins/${id}/test`, inputs),

  // 获取工具列表
  getTools: () =>
    get<any[]>('/tools'),

  // 导入插件
  importPlugin: (data: {
    name: string
    nameEn?: string
    description?: string
    category: string
    openapiUrl?: string
    openapiContent?: string
    workspaceId?: string | null
  }) =>
    post<Plugin>('/plugins/import', data),

  // 获取已安装插件列表（带配置）
  getInstalledPlugins: (workspaceId?: string) => {
    const wsId = workspaceId || useAuthStore.getState().workspaceId
    if (!wsId) {
      throw new Error('Workspace ID is required')
    }
    return get<any[]>(`/plugins/installed?workspaceId=${wsId}`)
  },

  // 配置插件 API Key
  configurePlugin: (id: string, workspaceId: string, config: { apiKey?: string; config?: Record<string, string> }) =>
    post<any>(`/plugins/${id}/configure?workspaceId=${workspaceId}`, config),

  // 获取插件安装详情
  getPluginInstallation: (id: string, workspaceId: string) =>
    get<any>(`/plugins/${id}/installation?workspaceId=${workspaceId}`),
}

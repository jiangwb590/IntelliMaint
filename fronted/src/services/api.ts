import axios, { AxiosError, AxiosResponse } from 'axios'
import { message } from 'antd'
import { useAuthStore } from '@/store/authStore'

// API响应格式
export interface ApiResponse<T = any> {
  code: number
  message: string
  data: T
}

// 创建axios实例
const api = axios.create({
  baseURL: '/api/v1',  // 使用相对路径，由 Vite 代理转发
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json; charset=utf-8',
  },
})

// 默认工作空间 ID（当用户没有工作空间时使用）
const DEFAULT_WORKSPACE_ID = '00000000-0000-0000-0000-000000000001'

// 请求拦截器
api.interceptors.request.use(
  (config) => {
    // 从store获取token和user
    const { token, user, workspaceId } = useAuthStore.getState()
    console.log('API请求:', config.url, { 
      hasToken: !!token, 
      userId: user?.id, 
      workspaceId 
    })
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    if (user?.id) {
      config.headers['X-User-Id'] = user.id
    }
    // 使用工作空间ID，如果为空、无效或与用户ID相同则使用默认值
    const effectiveWorkspaceId = (workspaceId && workspaceId !== user?.id) 
      ? workspaceId 
      : DEFAULT_WORKSPACE_ID
    config.headers['X-Workspace-Id'] = effectiveWorkspaceId
    return config
  },
  (error) => {
    console.error('API请求拦截器错误:', error)
    return Promise.reject(error)
  }
)

// 响应拦截器
api.interceptors.response.use(
  (response: AxiosResponse<ApiResponse>) => {
    const { data } = response

    // 处理成功响应
    if (data.code === 200) {
      return data.data
    }

    // 处理业务错误
    if (data.code === 401) {
      // 未授权，跳转到登录
      console.warn('401未授权，跳转到登录页')
      useAuthStore.getState().logout()
      return Promise.reject(new Error('登录已过期，请重新登录'))
    }

    // 其他业务错误
    message.error(data.message || '请求失败')
    return Promise.reject(new Error(data.message || '请求失败'))
  },
  (error: AxiosError) => {
    // 处理网络错误
    console.error('API Error:', error.response?.data || error.message)
    if (error.response) {
      const { status, data } = error.response as any

      switch (status) {
        case 400:
          message.error(data?.message || '请求参数错误: ' + (data?.error || ''))
          break
        case 401:
          console.warn('401未授权，跳转到登录页')
          message.error('登录已过期，请重新登录')
          useAuthStore.getState().logout()
          break
        case 403:
          message.error('没有权限访问')
          break
        case 404:
          message.error('请求的资源不存在')
          break
        case 500:
          message.error('服务器内部错误')
          break
        default:
          message.error('网络错误，请稍后重试')
      }
    } else if (error.request) {
      message.error('网络连接失败，请检查网络设置')
    } else {
      message.error('请求配置错误')
    }

    return Promise.reject(error)
  }
)

// 封装请求方法
// 注意：响应拦截器已经解包了 data.data，所以这里直接返回 response
export const get = <T>(url: string, params?: any, config?: any) =>
  api.get<T>(url, { params, ...config }).then(response => response as unknown as T)

export const post = <T>(url: string, data?: any, config?: any) =>
  api.post<T>(url, data, config).then(response => response as unknown as T)

export const put = <T>(url: string, data?: any, config?: any) =>
  api.put<T>(url, data, config).then(response => response as unknown as T)

export const del = <T>(url: string, config?: any) =>
  api.delete<T>(url, config).then(response => response as unknown as T)

export default api
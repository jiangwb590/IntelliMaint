import { post, get } from './api'
import type { LoginRequest, LoginResponse, User, ApiResponse } from '@/types'

export const authApi = {
  // 登录
  login: (data: LoginRequest) =>
    post<LoginResponse>('/auth/login', data),

  // 注册
  register: (data: { username: string; email: string; password: string; confirmPassword: string }) =>
    post<LoginResponse>('/auth/register', data),

  // 获取当前用户信息
  getCurrentUser: () =>
    get<User>('/auth/me'),

  // 获取 GitHub OAuth 授权 URL
  getGithubAuthorizeUrl: () =>
    get<string>('/auth/github/authorize'),

  // GitHub OAuth登录（使用code）
  githubLoginWithCode: (code: string) =>
    post<LoginResponse>('/auth/github/login', { code }),

  // 刷新Token
  refreshToken: () =>
    post<{ token: string }>('/auth/refresh'),

  // 登出
  logout: () =>
    post<void>('/auth/logout'),

  // 获取工作空间列表
  getWorkspaces: () =>
    get<any[]>('/workspaces'),

  // 切换工作空间
  switchWorkspace: (workspaceId: string) =>
    post<void>(`/workspaces/${workspaceId}/switch`),
}

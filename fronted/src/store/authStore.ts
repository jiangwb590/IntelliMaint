import { create } from 'zustand'
import { persist, createJSONStorage } from 'zustand/middleware'
import type { User } from '@/types'
import { authApi } from '@/services/authApi'
import { userApi } from '@/services/userApi'

interface AuthState {
  token: string | null
  user: User | null
  workspaceId: string | null
  isAuthenticated: boolean
  isLoading: boolean

  // Actions
  setAuth: (token: string, user: User, workspaceId?: string) => void
  setUser: (user: User) => void
  setWorkspaceId: (workspaceId: string) => void
  logout: () => void
  setLoading: (loading: boolean) => void

  // Async actions
  login: (username: string, password: string) => Promise<void>
  register: (data: RegisterData) => Promise<void>
  refreshToken: () => Promise<void>
  fetchUserProfile: () => Promise<void>
  updateUser: (data: Partial<User>) => Promise<void>
}

interface RegisterData {
  username: string
  email: string
  password: string
  confirmPassword: string
}

// 从localStorage加载数据
const loadFromStorage = () => {
  try {
    const stored = localStorage.getItem('auth-storage')
    if (stored) {
      const parsed = JSON.parse(stored)
      return {
        token: parsed.state?.token || null,
        user: parsed.state?.user || null,
        workspaceId: parsed.state?.workspaceId || null,
        isAuthenticated: !!parsed.state?.token,
        isLoading: false,
      }
    }
  } catch (error) {
    console.error('Failed to load auth from storage:', error)
  }
  return {
    token: null,
    user: null,
    workspaceId: null,
    isAuthenticated: false,
    isLoading: false,
  }
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set, get) => ({
      ...loadFromStorage(),

      setAuth: (token, user, workspaceId) =>
        set({
          token,
          user,
          workspaceId: workspaceId || get().workspaceId,
          isAuthenticated: true,
          isLoading: false,
        }),

      setUser: (user) => set({ user }),

      setWorkspaceId: (workspaceId) => set({ workspaceId }),

      setLoading: (isLoading) => set({ isLoading }),

      logout: () => {
        // 清空localStorage
        localStorage.removeItem('auth-storage')
        set({
          token: null,
          user: null,
          workspaceId: null,
          isAuthenticated: false,
          isLoading: false,
        })
        // 跳转到登录页
        window.location.href = '/login'
      },

      // 异步登录
      login: async (username: string, password: string) => {
        const { setLoading, setAuth } = get()
        setLoading(true)

        try {
          // 调用后端登录API
          const response = await authApi.login({ username, password })

          // 后端返回: { token, tokenType, expiresIn, user, workspaceId }
          setAuth(response.token, response.user, response.workspaceId)
        } catch (error) {
          console.error('Login failed:', error)
          throw error
        } finally {
          setLoading(false)
        }
      },

      // 异步注册
      register: async (data: RegisterData) => {
        const { setLoading, setAuth } = get()
        setLoading(true)

        try {
          // 调用后端注册API
          // 注意：后端注册返回的是 LoginResponse，包含 token、user 和 workspaceId
          const response = await authApi.register({
            username: data.username,
            email: data.email,
            password: data.password,
            confirmPassword: data.confirmPassword,
          })

          // 注册成功后自动登录
          setAuth(response.token, response.user, response.workspaceId)
        } catch (error) {
          console.error('Registration failed:', error)
          throw error
        } finally {
          setLoading(false)
        }
      },

      // 刷新Token（后台刷新，失败时不立即登出）
      refreshToken: async () => {
        if (isRefreshing) return
        isRefreshing = true
        try {
          const response = await authApi.refreshToken()
          set({ token: response.token })
        } catch (error) {
          console.error('Token refresh failed:', error)
          // 后台刷新失败不立即登出，标记 token 失效
          const state = get()
          if (state.isAuthenticated) {
            set({ token: null, isAuthenticated: false })
          }
        } finally {
          isRefreshing = false
        }
      },

      // 获取用户信息
      fetchUserProfile: async () => {
        try {
          const user = await authApi.getCurrentUser()
          set({ user })
        } catch (error) {
          console.error('Failed to fetch user profile:', error)
        }
      },

      // 更新用户信息
      updateUser: async (data: Partial<User>) => {
        try {
          const updatedUser = await userApi.updateProfile(data)
          set({ user: updatedUser })
        } catch (error) {
          console.error('Failed to update user:', error)
          throw error
        }
      },
    }),
    {
      name: 'auth-storage',
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({
        token: state.token,
        user: state.user,
        workspaceId: state.workspaceId,
      }),
    }
  )
)

// 自动刷新Token（可选）
let refreshTimer: ReturnType<typeof setInterval> | null = null
// 刷新锁，防止并发刷新
let isRefreshing = false

export const startTokenRefresh = () => {
  const { token, refreshToken } = useAuthStore.getState()

  if (!token) return

  // 每25分钟刷新一次（假设Token有效期30分钟）
  refreshTimer = setInterval(() => {
    refreshToken()
  }, 25 * 60 * 1000)
}

export const stopTokenRefresh = () => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

// 监听Token变化
useAuthStore.subscribe((state) => {
  if (state.token) {
    startTokenRefresh()
  } else {
    stopTokenRefresh()
  }
})

// 初始化时启动Token刷新
if (useAuthStore.getState().token) {
  startTokenRefresh()
}

// 监听页面可见性变化，恢复可见性时刷新Token
document.addEventListener('visibilitychange', () => {
  if (!document.hidden) {
    const { token, refreshToken } = useAuthStore.getState()
    if (token) {
      refreshToken()
    }
  }
})

// 监听网络状态变化，恢复网络时刷新Token
window.addEventListener('online', () => {
  const { token, refreshToken } = useAuthStore.getState()
  if (token) {
    refreshToken()
  }
})
/**
 * Zustand store mock 工具
 *
 * 用法：
 *   import { createMockAuthStore } from '@/test/mocks/stores'
 *
 *   // 在测试中覆盖 store
 *   vi.mock('@/store/authStore', () => ({
 *     useAuthStore: createMockAuthStore({ isAuthenticated: true }),
 *   }))
 */

import type { User } from '@/types'

export interface MockAuthState {
  token?: string | null
  user?: User | null
  workspaceId?: string | null
  isAuthenticated?: boolean
  isLoading?: boolean
}

const defaultMockUser: User = {
  id: 'test-user-id',
  username: 'testuser',
  name: 'Test User',
  email: 'test@example.com',
}

/** 创建 mock auth store 初始状态 */
export function createMockAuthState(overrides: MockAuthState = {}) {
  return {
    token: 'test-token-123',
    user: defaultMockUser,
    workspaceId: 'test-workspace-id',
    isAuthenticated: true,
    isLoading: false,
    ...overrides,
  }
}

/** 创建未认证状态的 mock */
export function createUnauthenticatedState(): MockAuthState {
  return {
    token: null,
    user: null,
    workspaceId: null,
    isAuthenticated: false,
    isLoading: false,
  }
}

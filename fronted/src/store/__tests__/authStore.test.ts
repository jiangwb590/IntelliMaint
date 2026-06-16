import { describe, it, expect, beforeEach, vi } from 'vitest'
import { useAuthStore } from '@/store/authStore'
import { authApi } from '@/services/authApi'
import { userApi } from '@/services/userApi'

// Mock API modules
vi.mock('@/services/authApi', () => ({
  authApi: {
    login: vi.fn(),
    register: vi.fn(),
    refreshToken: vi.fn(),
    getCurrentUser: vi.fn(),
    logout: vi.fn(),
  },
}))

vi.mock('@/services/userApi', () => ({
  userApi: {
    updateProfile: vi.fn(),
  },
}))

describe('authStore', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    localStorage.clear()
    // Reset store to initial state
    useAuthStore.setState({
      token: null,
      user: null,
      workspaceId: null,
      isAuthenticated: false,
      isLoading: false,
    })
  })

  describe('initial state', () => {
    it('should start unauthenticated', () => {
      const state = useAuthStore.getState()
      expect(state.isAuthenticated).toBe(false)
      expect(state.token).toBeNull()
      expect(state.user).toBeNull()
    })
  })

  describe('setAuth', () => {
    it('should set authentication state', () => {
      const user = { id: '1', username: 'test', name: 'Test', email: 'test@test.com' }
      useAuthStore.getState().setAuth('token-123', user, 'ws-123')

      const state = useAuthStore.getState()
      expect(state.isAuthenticated).toBe(true)
      expect(state.token).toBe('token-123')
      expect(state.user).toEqual(user)
      expect(state.workspaceId).toBe('ws-123')
    })
  })

  describe('logout', () => {
    it('should clear authentication state', () => {
      // First set auth
      useAuthStore.getState().setAuth('token-123', { id: '1', username: 'test', name: 'Test', email: 'test@test.com' })
      // Then logout
      useAuthStore.getState().logout()

      const state = useAuthStore.getState()
      expect(state.isAuthenticated).toBe(false)
      expect(state.token).toBeNull()
      expect(state.user).toBeNull()
      expect(state.workspaceId).toBeNull()
    })
  })

  describe('login', () => {
    it('should call authApi.login and set auth on success', async () => {
      const mockResponse = {
        token: 'jwt-token-123',
        tokenType: 'Bearer',
        expiresIn: 86400000,
        user: { id: '1', username: 'testuser', name: 'Test User', email: 'test@test.com' },
        workspaceId: 'ws-123',
      }
      vi.mocked(authApi.login).mockResolvedValue(mockResponse)

      await useAuthStore.getState().login('testuser', 'password123')

      expect(authApi.login).toHaveBeenCalledWith({ username: 'testuser', password: 'password123' })

      const state = useAuthStore.getState()
      expect(state.isAuthenticated).toBe(true)
      expect(state.token).toBe('jwt-token-123')
      expect(state.user).toEqual(mockResponse.user)
    })

    it('should throw error on login failure', async () => {
      vi.mocked(authApi.login).mockRejectedValue(new Error('Invalid credentials'))

      await expect(useAuthStore.getState().login('wrong', 'wrong')).rejects.toThrow('Invalid credentials')
    })
  })

  describe('register', () => {
    it('should call authApi.register and set auth on success', async () => {
      const mockResponse = {
        token: 'jwt-token-123',
        tokenType: 'Bearer',
        expiresIn: 86400000,
        user: { id: '1', username: 'newuser', name: 'New User', email: 'new@test.com' },
        workspaceId: 'ws-123',
      }
      vi.mocked(authApi.register).mockResolvedValue(mockResponse)

      await useAuthStore.getState().register({
        username: 'newuser',
        email: 'new@test.com',
        password: 'password123',
        confirmPassword: 'password123',
      })

      expect(authApi.register).toHaveBeenCalled()
      const state = useAuthStore.getState()
      expect(state.isAuthenticated).toBe(true)
      expect(state.token).toBe('jwt-token-123')
    })
  })

  describe('refreshToken', () => {
    it('should update token on success', async () => {
      vi.mocked(authApi.refreshToken).mockResolvedValue({ token: 'new-token-456' })
      useAuthStore.getState().setAuth('old-token', { id: '1', username: 'test', name: 'Test', email: 'test@test.com' })

      await useAuthStore.getState().refreshToken()

      expect(authApi.refreshToken).toHaveBeenCalled()
      expect(useAuthStore.getState().token).toBe('new-token-456')
      // Should NOT logout on success
      expect(useAuthStore.getState().isAuthenticated).toBe(true)
    })

    it('should mark as unauthenticated on failure instead of redirecting to login', async () => {
      vi.mocked(authApi.refreshToken).mockRejectedValue(new Error('Token expired'))
      useAuthStore.getState().setAuth('old-token', { id: '1', username: 'test', name: 'Test', email: 'test@test.com' })

      await useAuthStore.getState().refreshToken()

      const state = useAuthStore.getState()
      // Should mark as unauthenticated but NOT redirect
      expect(state.isAuthenticated).toBe(false)
      expect(state.token).toBeNull()
    })
  })

  describe('fetchUserProfile', () => {
    it('should update user on success', async () => {
      const mockUser = { id: '1', username: 'test', name: 'Updated Name', email: 'test@test.com' }
      vi.mocked(authApi.getCurrentUser).mockResolvedValue(mockUser)
      useAuthStore.getState().setAuth('token', { id: '1', username: 'old', name: 'Old', email: 'old@test.com' })

      await useAuthStore.getState().fetchUserProfile()

      expect(authApi.getCurrentUser).toHaveBeenCalled()
      expect(useAuthStore.getState().user).toEqual(mockUser)
    })

    it('should not crash on failure', async () => {
      vi.mocked(authApi.getCurrentUser).mockRejectedValue(new Error('Not found'))

      await expect(useAuthStore.getState().fetchUserProfile()).resolves.not.toThrow()
    })
  })

  describe('updateUser', () => {
    it('should call userApi.updateProfile and update user', async () => {
      const updatedUser = { id: '1', username: 'test', name: 'New Name', email: 'new@test.com' }
      vi.mocked(userApi.updateProfile).mockResolvedValue(updatedUser)
      useAuthStore.getState().setAuth('token', { id: '1', username: 'test', name: 'Old Name', email: 'old@test.com' })

      await useAuthStore.getState().updateUser({ name: 'New Name', email: 'new@test.com' })

      expect(userApi.updateProfile).toHaveBeenCalledWith({ name: 'New Name', email: 'new@test.com' })
      expect(useAuthStore.getState().user).toEqual(updatedUser)
    })

    it('should throw error on failure', async () => {
      vi.mocked(userApi.updateProfile).mockRejectedValue(new Error('Update failed'))

      await expect(
        useAuthStore.getState().updateUser({ name: 'New Name' })
      ).rejects.toThrow('Update failed')
    })
  })
})

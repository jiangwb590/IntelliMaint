import { describe, it, expect, vi, beforeEach } from 'vitest'
import { authApi } from '@/services/authApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

describe('authApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  describe('login', () => {
    it('should call POST /auth/login', async () => {
      vi.mocked(api.post).mockResolvedValue({ token: 't', user: {} } as any)
      await authApi.login({ username: 'user', password: 'pass' })
      expect(api.post).toHaveBeenCalledWith('/auth/login', { username: 'user', password: 'pass' })
    })
  })

  describe('register', () => {
    it('should call POST /auth/register', async () => {
      vi.mocked(api.post).mockResolvedValue({ token: 't', user: {} } as any)
      await authApi.register({ username: 'user', email: 'e@mail.com', password: 'pass', confirmPassword: 'pass' })
      expect(api.post).toHaveBeenCalledWith('/auth/register', expect.objectContaining({
        username: 'user',
        email: 'e@mail.com',
        password: 'pass',
        confirmPassword: 'pass',
      }))
    })
  })

  describe('getCurrentUser', () => {
    it('should call GET /auth/me', async () => {
      vi.mocked(api.get).mockResolvedValue({ id: '1', username: 'user' } as any)
      await authApi.getCurrentUser()
      expect(api.get).toHaveBeenCalledWith('/auth/me')
    })
  })

  describe('refreshToken', () => {
    it('should call POST /auth/refresh', async () => {
      vi.mocked(api.post).mockResolvedValue({ token: 'new-token' } as any)
      await authApi.refreshToken()
      expect(api.post).toHaveBeenCalledWith('/auth/refresh')
    })
  })

  describe('logout', () => {
    it('should call POST /auth/logout', async () => {
      vi.mocked(api.post).mockResolvedValue(undefined)
      await authApi.logout()
      expect(api.post).toHaveBeenCalledWith('/auth/logout')
    })
  })

  describe('getWorkspaces', () => {
    it('should call GET /workspaces', async () => {
      vi.mocked(api.get).mockResolvedValue([])
      await authApi.getWorkspaces()
      expect(api.get).toHaveBeenCalledWith('/workspaces')
    })
  })

  describe('switchWorkspace', () => {
    it('should call POST /workspaces/:id/switch', async () => {
      vi.mocked(api.post).mockResolvedValue(undefined)
      await authApi.switchWorkspace('ws-123')
      expect(api.post).toHaveBeenCalledWith('/workspaces/ws-123/switch')
    })
  })
})

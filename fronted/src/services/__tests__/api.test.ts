import { describe, it, expect, vi, beforeEach } from 'vitest'

// Mock the authStore before importing api
vi.mock('@/store/authStore', () => ({
  useAuthStore: {
    getState: vi.fn(() => ({
      token: 'test-token-123',
      user: { id: 'test-user-id', username: 'testuser', name: 'Test User', email: 'test@test.com' },
      workspaceId: 'test-workspace-id',
    })),
  },
}))

// Mock antd message
vi.mock('antd', () => ({
  message: {
    success: vi.fn(),
    error: vi.fn(),
    warning: vi.fn(),
    info: vi.fn(),
  },
}))

describe('API interceptors', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  describe('request interceptor', () => {
    it('should attach Authorization header when token exists', async () => {
      const { default: api } = await import('@/services/api')

      const mockConfig: any = {
        headers: {},
        url: '/test',
      }

      const requestInterceptor = (api.interceptors.request as any).handlers?.[0]?.fulfilled
      expect(requestInterceptor).toBeDefined()

      const result = await requestInterceptor(mockConfig)
      expect(result.headers.Authorization).toBe('Bearer test-token-123')
    })

    it('should attach X-User-Id header', async () => {
      const { default: api } = await import('@/services/api')

      const mockConfig: any = {
        headers: {},
        url: '/test',
      }

      const requestInterceptor = (api.interceptors.request as any).handlers?.[0]?.fulfilled
      const result = await requestInterceptor(mockConfig)
      expect(result.headers['X-User-Id']).toBe('test-user-id')
    })

    it('should attach X-Workspace-Id header', async () => {
      const { default: api } = await import('@/services/api')

      const mockConfig: any = {
        headers: {},
        url: '/test',
      }

      const requestInterceptor = (api.interceptors.request as any).handlers?.[0]?.fulfilled
      const result = await requestInterceptor(mockConfig)
      expect(result.headers['X-Workspace-Id']).toBe('test-workspace-id')
    })
  })

  describe('response interceptor', () => {
    it('should unwrap data when code is 200', async () => {
      const { default: api } = await import('@/services/api')

      const mockResponse: any = {
        config: { url: '/test' },
        status: 200,
        statusText: 'OK',
        headers: {},
        data: { code: 200, message: 'success', data: { foo: 'bar' } },
      }

      const responseInterceptor = (api.interceptors.response as any).handlers?.[0]?.fulfilled
      const result = await responseInterceptor(mockResponse)
      expect(result).toEqual({ foo: 'bar' })
    })

    it('should logout when code is 401', async () => {
      const mockLogout = vi.fn()
      const { useAuthStore } = await import('@/store/authStore')
      vi.mocked(useAuthStore.getState).mockReturnValue({
        token: 'test-token',
        user: { id: 'test-user' },
        workspaceId: 'test-workspace',
        logout: mockLogout,
      } as any)

      const { default: api } = await import('@/services/api')

      const mockResponse: any = {
        config: { url: '/test' },
        status: 200,
        statusText: 'OK',
        headers: {},
        data: { code: 401, message: 'Unauthorized' },
      }

      const responseInterceptor = (api.interceptors.response as any).handlers?.[0]?.fulfilled
      await expect(responseInterceptor(mockResponse)).rejects.toThrow()
      expect(mockLogout).toHaveBeenCalled()
    })
  })
})

describe('API helper functions', () => {
  it('get should be a function', async () => {
    const { get } = await import('@/services/api')
    expect(typeof get).toBe('function')
  })

  it('post should be a function', async () => {
    const { post } = await import('@/services/api')
    expect(typeof post).toBe('function')
  })

  it('put should be a function', async () => {
    const { put } = await import('@/services/api')
    expect(typeof put).toBe('function')
  })

  it('del should be a function', async () => {
    const { del } = await import('@/services/api')
    expect(typeof del).toBe('function')
  })
})

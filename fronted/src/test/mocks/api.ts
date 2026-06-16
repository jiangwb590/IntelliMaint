/**
 * API 服务层统一 mock 工厂
 *
 * 用法：
 *   import { mockApi, createApiResponse } from '@/test/mocks/api'
 *
 *   // 在测试文件中全局 mock
 *   vi.mock('@/services/api', () => ({
 *     get: vi.fn(),
 *     post: vi.fn(),
 *     put: vi.fn(),
 *     del: vi.fn(),
 *     default: {} as any,
 *   }))
 *
 *   // 在单个测试中设置返回值
 *   import { get } from '@/services/api'
 *   vi.mocked(get).mockResolvedValue(createApiResponse({ foo: 'bar' }))
 */

export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
}

/** 创建标准 API 响应 */
export function createApiResponse<T>(data: T, code = 200, message = 'success'): ApiResponse<T> {
  return { code, message, data }
}

/** 创建分页响应 */
export function createPaginatedResponse<T>(items: T[], total: number, page = 1, pageSize = 10): ApiResponse<{
  items: T[]
  total: number
  page: number
  pageSize: number
}> {
  return createApiResponse({ items, total, page, pageSize })
}

/** 创建 API 错误响应 */
export function createApiError(message: string, code = 400): never {
  throw new Error(message)
}

/** 预置的空响应 */
export const emptyResponse = createApiResponse(null)
export const emptyListResponse = createPaginatedResponse([], 0)

import { describe, it, expect, vi, beforeEach } from 'vitest'
import { faultCaseApi } from '@/services/faultCaseApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

describe('faultCaseApi', () => {
  beforeEach(() => { vi.clearAllMocks() })

  describe('list', () => {
    it('should call GET /fault-cases with params', async () => {
      vi.mocked(api.get).mockResolvedValue([])
      await faultCaseApi.list({ status: 'pending' })
      expect(api.get).toHaveBeenCalledWith('/fault-cases', { status: 'pending' })
    })
  })

  describe('getById', () => {
    it('should call GET /fault-cases/:id', async () => {
      vi.mocked(api.get).mockResolvedValue({ id: 'fc-1' })
      await faultCaseApi.getById('fc-1')
      expect(api.get).toHaveBeenCalledWith('/fault-cases/fc-1')
    })
  })

  describe('create', () => {
    it('should call POST /fault-cases', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'fc-new' })
      await faultCaseApi.create({ title: 'Test Fault', equipmentId: 'eq-1' })
      expect(api.post).toHaveBeenCalledWith('/fault-cases', expect.objectContaining({ title: 'Test Fault' }))
    })
  })

  describe('transition', () => {
    it('should call POST /fault-cases/:id/transition', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'fc-1', status: 'closed' })
      await faultCaseApi.transition('fc-1', { toStatus: 'CLOSED' })
      expect(api.post).toHaveBeenCalledWith('/fault-cases/fc-1/transition', { toStatus: 'CLOSED' })
    })
  })
})

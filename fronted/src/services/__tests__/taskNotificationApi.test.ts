import { describe, it, expect, vi, beforeEach } from 'vitest'
import { taskNotificationApi } from '@/services/taskNotificationApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

describe('taskNotificationApi', () => {
  beforeEach(() => { vi.clearAllMocks() })

  describe('list', () => {
    it('should call GET /task-notifications with unreadOnly=false by default', async () => {
      vi.mocked(api.get).mockResolvedValue([])
      await taskNotificationApi.list()
      expect(api.get).toHaveBeenCalledWith('/task-notifications', { unreadOnly: false })
    })

    it('should call GET /task-notifications with unreadOnly=true', async () => {
      vi.mocked(api.get).mockResolvedValue([])
      await taskNotificationApi.list(true)
      expect(api.get).toHaveBeenCalledWith('/task-notifications', { unreadOnly: true })
    })

    it('should return notification list', async () => {
      const mockData = [
        { id: '1', title: 'Test', readFlag: false },
      ]
      vi.mocked(api.get).mockResolvedValue(mockData)
      const result = await taskNotificationApi.list()
      expect(result).toEqual(mockData)
    })
  })

  describe('markRead', () => {
    it('should call POST /task-notifications/:id/read', async () => {
      vi.mocked(api.post).mockResolvedValue(undefined)
      await taskNotificationApi.markRead('noti-123')
      expect(api.post).toHaveBeenCalledWith('/task-notifications/noti-123/read')
    })
  })

  describe('markReadAll', () => {
    it('should call POST /task-notifications/read-all', async () => {
      vi.mocked(api.post).mockResolvedValue(3)
      const result = await taskNotificationApi.markReadAll()
      expect(api.post).toHaveBeenCalledWith('/task-notifications/read-all')
      expect(result).toBe(3)
    })
  })
})

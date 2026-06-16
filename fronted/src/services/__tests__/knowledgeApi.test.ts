import { describe, it, expect, vi, beforeEach } from 'vitest'
import { knowledgeApi } from '@/services/knowledgeApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

vi.mock('@/store/authStore', () => ({
  useAuthStore: {
    getState: () => ({ workspaceId: 'test-ws-id' }),
  },
}))

describe('knowledgeApi', () => {
  beforeEach(() => { vi.clearAllMocks() })

  describe('getKnowledgeBases', () => {
    it('should call GET /knowledge-bases with workspaceId', async () => {
      vi.mocked(api.get).mockResolvedValue({ items: [], total: 0, page: 1, pageSize: 10 })
      await knowledgeApi.getKnowledgeBases({ workspaceId: 'test-ws-id', page: 1 })
      expect(api.get).toHaveBeenCalledWith('/knowledge-bases', { workspaceId: 'test-ws-id', page: 1 })
    })
  })

  describe('getKnowledgeBase', () => {
    it('should call GET /knowledge-bases/:id', async () => {
      vi.mocked(api.get).mockResolvedValue({ id: 'kb-1', name: 'Test KB' })
      await knowledgeApi.getKnowledgeBase('kb-1')
      expect(api.get).toHaveBeenCalledWith('/knowledge-bases/kb-1')
    })
  })

  describe('createKnowledgeBase', () => {
    it('should call POST /knowledge-bases', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'kb-new' })
      await knowledgeApi.createKnowledgeBase({ name: 'New KB', workspaceId: 'ws-1' })
      expect(api.post).toHaveBeenCalledWith('/knowledge-bases', expect.objectContaining({ name: 'New KB' }))
    })
  })

  describe('deleteKnowledgeBase', () => {
    it('should call DELETE /knowledge-bases/:id', async () => {
      vi.mocked(api.del).mockResolvedValue(undefined)
      await knowledgeApi.deleteKnowledgeBase('kb-1')
      expect(api.del).toHaveBeenCalledWith('/knowledge-bases/kb-1')
    })
  })

  describe('getDocuments', () => {
    it('should call GET /knowledge-bases/:kbId/documents', async () => {
      vi.mocked(api.get).mockResolvedValue({ items: [], total: 0 })
      await knowledgeApi.getDocuments('kb-1', { page: 1 })
      expect(api.get).toHaveBeenCalledWith('/knowledge-bases/kb-1/documents', { page: 1 })
    })
  })
})

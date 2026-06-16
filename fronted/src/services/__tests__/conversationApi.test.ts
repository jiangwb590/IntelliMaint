import { describe, it, expect, vi, beforeEach } from 'vitest'
import { conversationApi } from '@/services/conversationApi'
import * as api from '@/services/api'

vi.mock('@/services/api', () => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  del: vi.fn(),
}))

describe('conversationApi', () => {
  beforeEach(() => { vi.clearAllMocks() })

  describe('getConversations', () => {
    it('should call GET /conversations with appId', async () => {
      vi.mocked(api.get).mockResolvedValue({ items: [], total: 0 })
      await conversationApi.getConversations('app-1')
      expect(api.get).toHaveBeenCalledWith('/conversations', { appId: 'app-1' })
    })
  })

  describe('createConversation', () => {
    it('should call POST /conversations', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'conv-new' })
      await conversationApi.createConversation('app-1', 'Test Chat')
      expect(api.post).toHaveBeenCalledWith('/conversations', { appId: 'app-1', title: 'Test Chat' })
    })

    it('should work without title', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'conv-new' })
      await conversationApi.createConversation('app-1')
      expect(api.post).toHaveBeenCalledWith('/conversations', { appId: 'app-1' })
    })
  })

  describe('getMessages', () => {
    it('should call GET /messages/conversation/:id', async () => {
      vi.mocked(api.get).mockResolvedValue({ items: [], total: 0 })
      await conversationApi.getMessages('conv-1')
      expect(api.get).toHaveBeenCalledWith('/messages/conversation/conv-1', undefined)
    })
  })

  describe('sendMessage', () => {
    it('should call POST /messages', async () => {
      vi.mocked(api.post).mockResolvedValue({ id: 'msg-1' })
      await conversationApi.sendMessage('conv-1', 'Hello')
      expect(api.post).toHaveBeenCalledWith('/messages', { conversationId: 'conv-1', content: 'Hello' })
    })
  })

  describe('feedbackMessage', () => {
    it('should call POST /messages/feedback', async () => {
      vi.mocked(api.post).mockResolvedValue(undefined)
      await conversationApi.feedbackMessage('msg-1', 'like', 'Good answer')
      expect(api.post).toHaveBeenCalledWith('/messages/feedback', { messageId: 'msg-1', feedback: 'like', comment: 'Good answer' })
    })
  })
})

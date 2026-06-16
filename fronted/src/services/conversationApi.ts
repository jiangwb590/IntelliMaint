import { get, post } from './api'
import type { Conversation, ChatMessage, PaginatedResponse, PageRequest } from '@/types'

export const conversationApi = {
  // 获取会话列表
  getConversations: (appId: string, params?: PageRequest) =>
    get<PaginatedResponse<Conversation>>('/conversations', { appId, ...params }),

  // 创建会话
  createConversation: (appId: string, title?: string) =>
    post<Conversation>('/conversations', { appId, title }),

  // 获取会话详情
  getConversation: (id: string) =>
    get<Conversation>(`/conversations/${id}`),

  // 删除会话
  deleteConversation: (id: string) =>
    post<void>(`/conversations/${id}/delete`),

  // 置顶/取消置顶
  pinConversation: (id: string, isPinned: boolean) =>
    post<void>(`/conversations/${id}/pin`, { isPinned }),

  // 更新会话标题
  updateConversationTitle: (id: string, title: string) =>
    post<void>(`/conversations/${id}/title`, { title }),

  // 获取消息历史
  getMessages: (conversationId: string, params?: PageRequest) =>
    get<PaginatedResponse<ChatMessage>>(`/messages/conversation/${conversationId}`, params),

  // 发送消息
  sendMessage: (conversationId: string, content: string) =>
    post<ChatMessage>('/messages', { conversationId, content }),

  // 消息反馈
  feedbackMessage: (messageId: string, feedback: 'like' | 'dislike', comment?: string) =>
    post<void>('/messages/feedback', { messageId, feedback, comment }),

  // 重新生成
  regenerateMessage: (messageId: string) =>
    post<ChatMessage>(`/messages/${messageId}/regenerate`),
}

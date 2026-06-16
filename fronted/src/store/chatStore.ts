import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { conversationApi } from '@/services/conversationApi'
import type { Conversation, ChatMessage, PaginatedResponse } from '@/types'

interface ChatState {
  conversations: Conversation[]
  activeConversation: Conversation | null
  messages: ChatMessage[]
  isLoading: boolean
  error: string | null

  fetchConversations: (appId: string) => Promise<void>
  createConversation: (appId: string, title?: string) => Promise<Conversation>
  selectConversation: (conversation: Conversation | null) => void
  fetchMessages: (conversationId: string) => Promise<void>
  sendMessage: (conversationId: string, content: string) => Promise<ChatMessage>

  reset: () => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
}

const initialState = {
  conversations: [],
  activeConversation: null,
  messages: [],
  isLoading: false,
  error: null,
}

export const useChatStore = create<ChatState>()(
  persist(
    (set, get) => ({
      ...initialState,

      fetchConversations: async (appId: string) => {
        set({ isLoading: true, error: null })
        try {
          const response = await conversationApi.getConversations(appId)
          const conversations = (response as PaginatedResponse<Conversation>)?.content || (response as unknown as Conversation[]) || []
          set({ conversations: Array.isArray(conversations) ? conversations : [], isLoading: false })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch conversations', isLoading: false })
        }
      },

      createConversation: async (appId: string, title?: string) => {
        set({ isLoading: true, error: null })
        try {
          const conversation = await conversationApi.createConversation(appId, title)
          set((state) => ({
            conversations: [...state.conversations, conversation],
            activeConversation: conversation,
            isLoading: false,
          }))
          return conversation
        } catch (error: any) {
          set({ error: error.message || 'Failed to create conversation', isLoading: false })
          throw error
        }
      },

      selectConversation: (conversation: Conversation | null) => {
        set({ activeConversation: conversation })
      },

      fetchMessages: async (conversationId: string) => {
        set({ isLoading: true, error: null })
        try {
          const response = await conversationApi.getMessages(conversationId)
          const messages = (response as PaginatedResponse<ChatMessage>)?.content || (response as unknown as ChatMessage[]) || []
          set({ messages: Array.isArray(messages) ? messages : [], isLoading: false })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch messages', isLoading: false })
        }
      },

      sendMessage: async (conversationId: string, content: string) => {
        set({ isLoading: true, error: null })
        try {
          const message = await conversationApi.sendMessage(conversationId, content)
          set((state) => ({
            messages: [...state.messages, message],
            isLoading: false,
          }))
          return message
        } catch (error: any) {
          set({ error: error.message || 'Failed to send message', isLoading: false })
          throw error
        }
      },

      reset: () => set(initialState),
      setLoading: (loading: boolean) => set({ isLoading: loading }),
      setError: (error: string | null) => set({ error }),
    }),
    {
      name: 'chat-storage',
      partialize: (state) => ({
        activeConversation: state.activeConversation,
      }),
    }
  )
)

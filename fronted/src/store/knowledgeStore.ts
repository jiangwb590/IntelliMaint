import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { knowledgeApi } from '@/services/knowledgeApi'
import type { KnowledgeBase, Document, PaginatedResponse } from '@/types'

interface KnowledgeState {
  knowledgeBases: KnowledgeBase[]
  selectedKnowledgeBase: KnowledgeBase | null
  documents: Document[]
  isLoading: boolean
  error: string | null
  totalCount: number
  page: number
  size: number

  fetchKnowledgeBases: (workspaceId?: string) => Promise<void>
  fetchKnowledgeBase: (id: string) => Promise<void>
  createKnowledgeBase: (data: Partial<KnowledgeBase>) => Promise<KnowledgeBase>
  deleteKnowledgeBase: (id: string) => Promise<void>
  selectKnowledgeBase: (kb: KnowledgeBase | null) => void

  fetchDocuments: (knowledgeBaseId: string) => Promise<void>
  uploadDocument: (knowledgeBaseId: string, file: File, onProgress?: (progress: number) => void) => Promise<Document>
  deleteDocument: (knowledgeBaseId: string, documentId: string) => Promise<void>

  search: (knowledgeBaseId: string, query: string, topK?: number) => Promise<any[]>

  reset: () => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
}

const initialState = {
  knowledgeBases: [],
  selectedKnowledgeBase: null,
  documents: [],
  isLoading: false,
  error: null,
  totalCount: 0,
  page: 0,
  size: 20,
}

function unwrapPaginated<T>(response: PaginatedResponse<T> | T[]): T[] {
  if (Array.isArray(response)) return response
  if (response && 'content' in response) return response.content || []
  return []
}

export const useKnowledgeStore = create<KnowledgeState>()(
  persist(
    (set, get) => ({
      ...initialState,

      fetchKnowledgeBases: async (workspaceId?: string) => {
        set({ isLoading: true, error: null })
        try {
          const response = await knowledgeApi.getKnowledgeBases(workspaceId ? { workspaceId } : undefined)
          set({
            knowledgeBases: unwrapPaginated(response as any),
            isLoading: false,
          })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch knowledge bases', isLoading: false })
        }
      },

      fetchKnowledgeBase: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          const kb = await knowledgeApi.getKnowledgeBase(id)
          set({ selectedKnowledgeBase: kb, isLoading: false })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch knowledge base', isLoading: false })
        }
      },

      createKnowledgeBase: async (data: Partial<KnowledgeBase>) => {
        set({ isLoading: true, error: null })
        try {
          const created = await knowledgeApi.createKnowledgeBase(data)
          set((state) => ({
            knowledgeBases: [...state.knowledgeBases, created],
            isLoading: false,
          }))
          return created
        } catch (error: any) {
          set({ error: error.message || 'Failed to create knowledge base', isLoading: false })
          throw error
        }
      },

      deleteKnowledgeBase: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          await knowledgeApi.deleteKnowledgeBase(id)
          set((state) => ({
            knowledgeBases: state.knowledgeBases.filter((kb) => kb.id !== id),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to delete knowledge base', isLoading: false })
          throw error
        }
      },

      selectKnowledgeBase: (kb: KnowledgeBase | null) => {
        set({ selectedKnowledgeBase: kb })
      },

      fetchDocuments: async (knowledgeBaseId: string) => {
        set({ isLoading: true, error: null })
        try {
          const response = await knowledgeApi.getDocuments(knowledgeBaseId)
          set({
            documents: unwrapPaginated(response as any),
            isLoading: false,
          })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch documents', isLoading: false })
        }
      },

      uploadDocument: async (knowledgeBaseId: string, file: File, onProgress?: (progress: number) => void) => {
        set({ isLoading: true, error: null })
        try {
          const doc = await knowledgeApi.uploadDocument(knowledgeBaseId, file, onProgress)
          set((state) => ({
            documents: [...state.documents, doc],
            isLoading: false,
          }))
          return doc
        } catch (error: any) {
          set({ error: error.message || 'Failed to upload document', isLoading: false })
          throw error
        }
      },

      deleteDocument: async (knowledgeBaseId: string, documentId: string) => {
        set({ isLoading: true, error: null })
        try {
          await knowledgeApi.deleteDocument(knowledgeBaseId, documentId)
          set((state) => ({
            documents: state.documents.filter((d) => d.id !== documentId),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to delete document', isLoading: false })
          throw error
        }
      },

      search: async (knowledgeBaseId: string, query: string, topK = 5) => {
        set({ isLoading: true, error: null })
        try {
          const results = await knowledgeApi.searchKnowledgeBase(knowledgeBaseId, query, topK)
          set({ isLoading: false })
          return results || []
        } catch (error: any) {
          set({ error: error.message || 'Failed to search', isLoading: false })
          return []
        }
      },

      reset: () => set(initialState),
      setLoading: (loading: boolean) => set({ isLoading: loading }),
      setError: (error: string | null) => set({ error }),
    }),
    {
      name: 'knowledge-storage',
      partialize: (state) => ({
        selectedKnowledgeBase: state.selectedKnowledgeBase,
      }),
    }
  )
)

import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { workflowApi } from '@/services/workflowApi'
import type { Workflow, PaginatedResponse } from '@/types'

interface WorkflowState {
  workflows: Workflow[]
  selectedWorkflow: Workflow | null
  isLoading: boolean
  error: string | null
  totalCount: number

  fetchWorkflows: (workspaceId?: string, page?: number, size?: number) => Promise<void>
  fetchWorkflow: (id: string) => Promise<void>
  createWorkflow: (data: Partial<Workflow>) => Promise<Workflow>
  updateWorkflow: (id: string, data: Partial<Workflow>) => Promise<void>
  deleteWorkflow: (id: string) => Promise<void>
  publishWorkflow: (id: string) => Promise<void>
  selectWorkflow: (workflow: Workflow | null) => void

  reset: () => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
}

const initialState = {
  workflows: [],
  selectedWorkflow: null,
  isLoading: false,
  error: null,
  totalCount: 0,
}

function unwrapPaginated<T>(response: PaginatedResponse<T> | T[]): T[] {
  if (Array.isArray(response)) return response
  if (response && 'content' in response) return response.content || []
  return []
}

export const useWorkflowStore = create<WorkflowState>()(
  persist(
    (set, get) => ({
      ...initialState,

      fetchWorkflows: async (workspaceId?: string, page = 0, size = 20) => {
        set({ isLoading: true, error: null })
        try {
          const response = await workflowApi.getWorkflows({ workspaceId, page, size })
          const workflows = unwrapPaginated<Workflow>(response as any)
          set({
            workflows,
            totalCount: workflows.length,
            isLoading: false,
          })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch workflows', isLoading: false })
        }
      },

      fetchWorkflow: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          const workflow = await workflowApi.getWorkflow(id)
          set({ selectedWorkflow: workflow, isLoading: false })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch workflow', isLoading: false })
        }
      },

      createWorkflow: async (data: Partial<Workflow>) => {
        set({ isLoading: true, error: null })
        try {
          const created = await workflowApi.createWorkflow(data)
          set((state) => ({
            workflows: [...state.workflows, created],
            isLoading: false,
          }))
          return created
        } catch (error: any) {
          set({ error: error.message || 'Failed to create workflow', isLoading: false })
          throw error
        }
      },

      updateWorkflow: async (id: string, data: Partial<Workflow>) => {
        set({ isLoading: true, error: null })
        try {
          const updated = await workflowApi.updateWorkflow(id, data)
          set((state) => ({
            workflows: state.workflows.map((w) => (w.id === id ? updated : w)),
            selectedWorkflow: state.selectedWorkflow?.id === id ? updated : state.selectedWorkflow,
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to update workflow', isLoading: false })
          throw error
        }
      },

      deleteWorkflow: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          await workflowApi.deleteWorkflow(id)
          set((state) => ({
            workflows: state.workflows.filter((w) => w.id !== id),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to delete workflow', isLoading: false })
          throw error
        }
      },

      publishWorkflow: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          await workflowApi.publishWorkflow(id)
          set((state) => ({
            workflows: state.workflows.map((w) =>
              w.id === id ? { ...w, status: 'published' as const } : w
            ),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to publish workflow', isLoading: false })
          throw error
        }
      },

      selectWorkflow: (workflow: Workflow | null) => {
        set({ selectedWorkflow: workflow })
      },

      reset: () => set(initialState),
      setLoading: (loading: boolean) => set({ isLoading: loading }),
      setError: (error: string | null) => set({ error }),
    }),
    {
      name: 'workflow-storage',
      partialize: (state) => ({
        selectedWorkflow: state.selectedWorkflow,
      }),
    }
  )
)

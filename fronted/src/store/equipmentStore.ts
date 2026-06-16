import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import { equipmentApi, type Equipment } from '@/services/equipmentApi'
import { faultCaseApi, type FaultCase } from '@/services/faultCaseApi'

interface EquipmentState {
  equipments: Equipment[]
  selectedEquipment: Equipment | null
  faultCases: FaultCase[]
  isLoading: boolean
  error: string | null
  totalCount: number
  page: number
  size: number

  // Equipment actions
  fetchEquipments: (workspaceId?: string, page?: number, size?: number, filters?: Record<string, any>) => Promise<void>
  fetchEquipment: (id: string) => Promise<void>
  createEquipment: (workspaceId: string, data: Partial<Equipment>) => Promise<Equipment>
  updateEquipment: (id: string, workspaceId: string, data: Partial<Equipment>) => Promise<void>
  deleteEquipment: (id: string) => Promise<void>
  selectEquipment: (equipment: Equipment | null) => void

  // Fault Case actions
  fetchFaultCases: (filters?: Record<string, any>) => Promise<void>
  fetchFaultCase: (id: string) => Promise<void>
  createFaultCase: (data: Parameters<typeof faultCaseApi.create>[0]) => Promise<FaultCase>
  transitionFaultCaseStatus: (id: string, status: string) => Promise<void>

  // Utility
  reset: () => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
}

const initialState = {
  equipments: [],
  selectedEquipment: null,
  faultCases: [],
  isLoading: false,
  error: null,
  totalCount: 0,
  page: 0,
  size: 20,
}

export const useEquipmentStore = create<EquipmentState>()(
  persist(
    (set, get) => ({
      ...initialState,

      fetchEquipments: async (workspaceId?: string, page = 0, size = 20, filters = {}) => {
        set({ isLoading: true, error: null })
        try {
          const list = await equipmentApi.list(workspaceId, page, size, filters)
          set({
            equipments: Array.isArray(list) ? list : [],
            totalCount: Array.isArray(list) ? list.length : 0,
            page,
            size,
            isLoading: false,
          })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch equipments', isLoading: false })
        }
      },

      fetchEquipment: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          const equipment = await equipmentApi.get(id)
          set({ selectedEquipment: equipment, isLoading: false })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch equipment', isLoading: false })
        }
      },

      createEquipment: async (workspaceId: string, data: Partial<Equipment>) => {
        set({ isLoading: true, error: null })
        try {
          const created = await equipmentApi.create(workspaceId, data)
          set((state) => ({
            equipments: [...state.equipments, created],
            isLoading: false,
          }))
          return created
        } catch (error: any) {
          set({ error: error.message || 'Failed to create equipment', isLoading: false })
          throw error
        }
      },

      updateEquipment: async (id: string, workspaceId: string, data: Partial<Equipment>) => {
        set({ isLoading: true, error: null })
        try {
          const updated = await equipmentApi.update(id, workspaceId, data)
          set((state) => ({
            equipments: state.equipments.map((e) => (e.id === id ? updated : e)),
            selectedEquipment: state.selectedEquipment?.id === id ? updated : state.selectedEquipment,
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to update equipment', isLoading: false })
          throw error
        }
      },

      deleteEquipment: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          await equipmentApi.delete(id)
          set((state) => ({
            equipments: state.equipments.filter((e) => e.id !== id),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to delete equipment', isLoading: false })
          throw error
        }
      },

      selectEquipment: (equipment: Equipment | null) => {
        set({ selectedEquipment: equipment })
      },

      fetchFaultCases: async (filters = {}) => {
        set({ isLoading: true, error: null })
        try {
          const list = await faultCaseApi.list(filters)
          set({
            faultCases: Array.isArray(list) ? list : [],
            totalCount: Array.isArray(list) ? list.length : 0,
            isLoading: false,
          })
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch fault cases', isLoading: false })
        }
      },

      fetchFaultCase: async (id: string) => {
        set({ isLoading: true, error: null })
        try {
          const faultCase = await faultCaseApi.getById(id)
          set((state) => ({
            faultCases: state.faultCases.map((fc) => (fc.id === id ? faultCase : fc)),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to fetch fault case', isLoading: false })
        }
      },

      createFaultCase: async (data) => {
        set({ isLoading: true, error: null })
        try {
          const created = await faultCaseApi.create(data)
          set((state) => ({
            faultCases: [...state.faultCases, created],
            isLoading: false,
          }))
          return created
        } catch (error: any) {
          set({ error: error.message || 'Failed to create fault case', isLoading: false })
          throw error
        }
      },

      transitionFaultCaseStatus: async (id: string, status: string) => {
        set({ isLoading: true, error: null })
        try {
          const updated = await faultCaseApi.transition(id, { toStatus: status as any })
          set((state) => ({
            faultCases: state.faultCases.map((fc) => (fc.id === id ? updated : fc)),
            isLoading: false,
          }))
        } catch (error: any) {
          set({ error: error.message || 'Failed to transition fault case status', isLoading: false })
          throw error
        }
      },

      reset: () => set(initialState),
      setLoading: (loading: boolean) => set({ isLoading: loading }),
      setError: (error: string | null) => set({ error }),
    }),
    {
      name: 'equipment-storage',
      partialize: (state) => ({
        selectedEquipment: state.selectedEquipment,
        page: state.page,
        size: state.size,
      }),
    }
  )
)

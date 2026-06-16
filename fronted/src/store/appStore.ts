import { create } from 'zustand'
import { persist } from 'zustand/middleware'
import type { App } from '@/types'

interface AppState {
  apps: App[]
  selectedApp: App | null
  isLoading: boolean
  error: string | null

  setApps: (apps: App[]) => void
  selectApp: (app: App | null) => void
  addApp: (app: App) => void
  updateApp: (id: string, updates: Partial<App>) => void
  removeApp: (id: string) => void

  reset: () => void
  setLoading: (loading: boolean) => void
  setError: (error: string | null) => void
}

const initialState = {
  apps: [],
  selectedApp: null,
  isLoading: false,
  error: null,
}

export const useAppStore = create<AppState>()(
  persist(
    (set) => ({
      ...initialState,

      setApps: (apps: App[]) => {
        set({ apps })
      },

      selectApp: (app: App | null) => {
        set({ selectedApp: app })
      },

      addApp: (app: App) => {
        set((state) => ({
          apps: [...state.apps, app],
        }))
      },

      updateApp: (id: string, updates: Partial<App>) => {
        set((state) => ({
          apps: state.apps.map((a) => (a.id === id ? { ...a, ...updates } : a)),
          selectedApp: state.selectedApp?.id === id ? { ...state.selectedApp, ...updates } : state.selectedApp,
        }))
      },

      removeApp: (id: string) => {
        set((state) => ({
          apps: state.apps.filter((a) => a.id !== id),
          selectedApp: state.selectedApp?.id === id ? null : state.selectedApp,
        }))
      },

      reset: () => set(initialState),
      setLoading: (loading: boolean) => set({ isLoading: loading }),
      setError: (error: string | null) => set({ error }),
    }),
    {
      name: 'app-storage',
      partialize: (state) => ({
        selectedApp: state.selectedApp,
      }),
    }
  )
)

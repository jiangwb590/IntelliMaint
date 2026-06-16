import { create } from 'zustand'
import { taskNotificationApi } from '@/services/taskNotificationApi'
import type { TaskNotification } from '@/services/taskNotificationApi'

interface Notification {
  id: string
  type: 'info' | 'success' | 'warning' | 'error'
  title: string
  message: string
  read: boolean
  createdAt: string
  // 扩展字段，关联任务通知
  taskId?: string
  caseId?: string
  notificationType?: string
  level?: string
}

/** 将后端 TaskNotification 映射为前端 Notification */
function mapTaskNotification(tn: TaskNotification): Notification {
  const levelToType = (level?: string): Notification['type'] => {
    switch (level?.toUpperCase()) {
      case 'CRITICAL':
      case 'ERROR': return 'error'
      case 'WARNING': return 'warning'
      case 'SUCCESS': return 'success'
      default: return 'info'
    }
  }
  return {
    id: tn.id,
    type: levelToType(tn.level),
    title: tn.title,
    message: tn.content,
    read: !!tn.readFlag,
    createdAt: tn.createdAt || '',
    taskId: tn.taskId,
    caseId: tn.caseId,
    notificationType: tn.notificationType,
    level: tn.level,
  }
}

interface NotificationState {
  notifications: Notification[]
  unreadCount: number
  isLoading: boolean

  addNotification: (notification: Omit<Notification, 'id' | 'read' | 'createdAt'>) => void
  markAsRead: (id: string) => Promise<void>
  markAllAsRead: () => Promise<void>
  removeNotification: (id: string) => void
  clearNotifications: () => void
  fetchNotifications: (workspaceId?: string) => Promise<void>

  reset: () => void
}

const initialState = {
  notifications: [],
  unreadCount: 0,
  isLoading: false,
}

export const useNotificationStore = create<NotificationState>()((set, get) => ({
  ...initialState,

  addNotification: (notification) => {
    const newNotification: Notification = {
      ...notification,
      id: Math.random().toString(36).substring(7),
      read: false,
      createdAt: new Date().toISOString(),
    }
    set((state) => ({
      notifications: [newNotification, ...state.notifications],
      unreadCount: state.unreadCount + 1,
    }))
  },

  markAsRead: async (id: string) => {
    // 先乐观更新本地状态
    set((state) => ({
      notifications: state.notifications.map((n) =>
        n.id === id ? { ...n, read: true } : n
      ),
      unreadCount: Math.max(0, state.unreadCount - 1),
    }))
    // 同步到后端
    try {
      await taskNotificationApi.markRead(id)
    } catch {
      // 回滚
      set((state) => ({
        notifications: state.notifications.map((n) =>
          n.id === id ? { ...n, read: false } : n
        ),
        unreadCount: state.unreadCount + 1,
      }))
    }
  },

  markAllAsRead: async () => {
    const prevNotifications = get().notifications
    const prevUnreadCount = get().unreadCount
    // 乐观更新
    set((state) => ({
      notifications: state.notifications.map((n) => ({ ...n, read: true })),
      unreadCount: 0,
    }))
    try {
      await taskNotificationApi.markReadAll()
    } catch {
      // 回滚
      set({ notifications: prevNotifications, unreadCount: prevUnreadCount })
    }
  },

  removeNotification: (id: string) => {
    set((state) => {
      const notification = state.notifications.find((n) => n.id === id)
      return {
        notifications: state.notifications.filter((n) => n.id !== id),
        unreadCount: notification && !notification.read ? state.unreadCount - 1 : state.unreadCount,
      }
    })
  },

  clearNotifications: () => {
    set({ notifications: [], unreadCount: 0 })
  },

  fetchNotifications: async (_workspaceId?: string) => {
    set({ isLoading: true })
    try {
      const list = await taskNotificationApi.list(false)
      const notifications = (Array.isArray(list) ? list : []).map(mapTaskNotification)
      const unreadCount = notifications.filter((n) => !n.read).length
      set({ notifications, unreadCount, isLoading: false })
    } catch {
      set({ isLoading: false })
    }
  },

  reset: () => set(initialState),
}))

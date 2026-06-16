import { describe, it, expect, beforeEach, vi } from 'vitest'
import { useNotificationStore } from '@/store/notificationStore'
import { taskNotificationApi } from '@/services/taskNotificationApi'

// Mock API module
vi.mock('@/services/taskNotificationApi', () => ({
  taskNotificationApi: {
    list: vi.fn(),
    markRead: vi.fn(),
    markReadAll: vi.fn(),
  },
}))

describe('notificationStore', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    useNotificationStore.getState().reset()
  })

  describe('initial state', () => {
    it('should start with empty notifications', () => {
      const state = useNotificationStore.getState()
      expect(state.notifications).toEqual([])
      expect(state.unreadCount).toBe(0)
      expect(state.isLoading).toBe(false)
    })
  })

  describe('addNotification', () => {
    it('should add a notification and increment unread count', () => {
      useNotificationStore.getState().addNotification({
        type: 'info',
        title: 'Test notification',
        message: 'Hello world',
      })

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(1)
      expect(state.notifications[0].title).toBe('Test notification')
      expect(state.notifications[0].read).toBe(false)
      expect(state.unreadCount).toBe(1)
    })

    it('should prepend new notification', () => {
      useNotificationStore.getState().addNotification({
        type: 'info',
        title: 'First',
        message: 'First',
      })
      useNotificationStore.getState().addNotification({
        type: 'warning',
        title: 'Second',
        message: 'Second',
      })

      const state = useNotificationStore.getState()
      expect(state.notifications[0].title).toBe('Second')
      expect(state.notifications[1].title).toBe('First')
    })
  })

  describe('markAsRead', () => {
    it('should optimistically mark notification as read', async () => {
      useNotificationStore.getState().addNotification({
        type: 'info',
        title: 'Test',
        message: 'Test',
      })
      const id = useNotificationStore.getState().notifications[0].id

      vi.mocked(taskNotificationApi.markRead).mockResolvedValue(undefined)
      await useNotificationStore.getState().markAsRead(id)

      const state = useNotificationStore.getState()
      expect(state.notifications[0].read).toBe(true)
      expect(state.unreadCount).toBe(0)
      expect(taskNotificationApi.markRead).toHaveBeenCalledWith(id)
    })

    it('should rollback on API failure', async () => {
      useNotificationStore.getState().addNotification({
        type: 'info',
        title: 'Test',
        message: 'Test',
      })
      const id = useNotificationStore.getState().notifications[0].id

      vi.mocked(taskNotificationApi.markRead).mockRejectedValue(new Error('Network error'))
      await useNotificationStore.getState().markAsRead(id)

      const state = useNotificationStore.getState()
      expect(state.notifications[0].read).toBe(false)
      expect(state.unreadCount).toBe(1)
    })
  })

  describe('markAllAsRead', () => {
    it('should optimistically mark all as read', async () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })
      useNotificationStore.getState().addNotification({ type: 'warning', title: 'B', message: 'B' })

      vi.mocked(taskNotificationApi.markReadAll).mockResolvedValue(2)
      await useNotificationStore.getState().markAllAsRead()

      const state = useNotificationStore.getState()
      expect(state.unreadCount).toBe(0)
      expect(state.notifications.every((n) => n.read)).toBe(true)
      expect(taskNotificationApi.markReadAll).toHaveBeenCalled()
    })

    it('should rollback on API failure', async () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })

      vi.mocked(taskNotificationApi.markReadAll).mockRejectedValue(new Error('Fail'))
      await useNotificationStore.getState().markAllAsRead()

      const state = useNotificationStore.getState()
      expect(state.unreadCount).toBe(1)
      expect(state.notifications[0].read).toBe(false)
    })
  })

  describe('removeNotification', () => {
    it('should remove a notification and decrement unread count if unread', () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })
      const id = useNotificationStore.getState().notifications[0].id

      useNotificationStore.getState().removeNotification(id)

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(0)
      expect(state.unreadCount).toBe(0)
    })

    it('should not decrement unread count if notification was already read', async () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })
      const id = useNotificationStore.getState().notifications[0].id

      vi.mocked(taskNotificationApi.markRead).mockResolvedValue(undefined)
      await useNotificationStore.getState().markAsRead(id)

      useNotificationStore.getState().removeNotification(id)

      expect(useNotificationStore.getState().unreadCount).toBe(0)
    })
  })

  describe('clearNotifications', () => {
    it('should clear all notifications and reset unread count', () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })
      useNotificationStore.getState().addNotification({ type: 'warning', title: 'B', message: 'B' })

      useNotificationStore.getState().clearNotifications()

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(0)
      expect(state.unreadCount).toBe(0)
    })
  })

  describe('fetchNotifications', () => {
    const mockTaskNotifications = [
      {
        id: 'noti-1',
        taskId: 'task-1',
        caseId: 'case-1',
        receiver: 'user-1',
        title: '设备告警',
        content: 'CNC-001 温度超标',
        level: 'CRITICAL',
        notificationType: 'TASK_CREATED',
        readFlag: false,
        createdAt: '2026-04-20T10:00:00',
      },
      {
        id: 'noti-2',
        taskId: 'task-2',
        caseId: 'case-2',
        receiver: 'user-1',
        title: '工单临期',
        content: '维修工单即将到期',
        level: 'WARNING',
        notificationType: 'TASK_DUE_SOON',
        readFlag: true,
        createdAt: '2026-04-19T14:00:00',
      },
    ]

    it('should fetch and map notifications from API', async () => {
      vi.mocked(taskNotificationApi.list).mockResolvedValue(mockTaskNotifications)

      await useNotificationStore.getState().fetchNotifications('ws-123')

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(2)
      expect(state.notifications[0].id).toBe('noti-1')
      expect(state.notifications[0].type).toBe('error') // CRITICAL -> error
      expect(state.notifications[0].title).toBe('设备告警')
      expect(state.notifications[0].read).toBe(false)
      expect(state.notifications[1].type).toBe('warning') // WARNING -> warning
      expect(state.notifications[1].read).toBe(true)
      expect(state.unreadCount).toBe(1)
      expect(state.isLoading).toBe(false)
    })

    it('should map level to notification type correctly', async () => {
      const data = [
        { ...mockTaskNotifications[0], level: 'INFO', readFlag: false },
        { ...mockTaskNotifications[0], id: 'n2', level: 'SUCCESS', readFlag: false },
        { ...mockTaskNotifications[0], id: 'n3', level: 'WARNING', readFlag: false },
        { ...mockTaskNotifications[0], id: 'n4', level: 'ERROR', readFlag: false },
        { ...mockTaskNotifications[0], id: 'n5', level: 'CRITICAL', readFlag: false },
      ]
      vi.mocked(taskNotificationApi.list).mockResolvedValue(data)

      await useNotificationStore.getState().fetchNotifications()

      const state = useNotificationStore.getState()
      expect(state.notifications[0].type).toBe('info')
      expect(state.notifications[1].type).toBe('success')
      expect(state.notifications[2].type).toBe('warning')
      expect(state.notifications[3].type).toBe('error')
      expect(state.notifications[4].type).toBe('error')
    })

    it('should handle empty list from API', async () => {
      vi.mocked(taskNotificationApi.list).mockResolvedValue([])

      await useNotificationStore.getState().fetchNotifications()

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(0)
      expect(state.unreadCount).toBe(0)
    })

    it('should handle API failure gracefully', async () => {
      vi.mocked(taskNotificationApi.list).mockRejectedValue(new Error('Network error'))

      await useNotificationStore.getState().fetchNotifications()

      const state = useNotificationStore.getState()
      expect(state.isLoading).toBe(false)
      expect(state.notifications).toHaveLength(0)
    })

    it('should handle non-array API response', async () => {
      vi.mocked(taskNotificationApi.list).mockResolvedValue(null as any)

      await useNotificationStore.getState().fetchNotifications()

      const state = useNotificationStore.getState()
      expect(state.notifications).toHaveLength(0)
    })
  })

  describe('reset', () => {
    it('should reset store to initial state', () => {
      useNotificationStore.getState().addNotification({ type: 'info', title: 'A', message: 'A' })

      useNotificationStore.getState().reset()

      const state = useNotificationStore.getState()
      expect(state.notifications).toEqual([])
      expect(state.unreadCount).toBe(0)
      expect(state.isLoading).toBe(false)
    })
  })
})

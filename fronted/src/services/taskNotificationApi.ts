import { get, post } from './api'

export interface TaskNotification {
  id: string
  taskId: string
  caseId: string
  receiver: string
  title: string
  content: string
  level?: string
  notificationType?: 'TASK_CREATED' | 'TASK_DUE_SOON' | 'TASK_OVERDUE' | 'TASK_ESCALATION' | string
  readFlag: boolean
  createdAt?: string
}

export const taskNotificationApi = {
  list(unreadOnly = false) {
    return get<TaskNotification[]>('/task-notifications', { unreadOnly })
  },

  markRead(id: string) {
    return post<void>(`/task-notifications/${id}/read`)
  },

  markReadAll() {
    return post<number>('/task-notifications/read-all')
  }
}

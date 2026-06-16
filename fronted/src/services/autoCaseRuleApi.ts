import { get, post, put, del } from './api'

export interface AutoCaseRule {
  id: string
  ruleName: string
  enabled: boolean
  alarmType: string
  severity: string
  keywords: string[]
  priority: string
  description: string
}

export const autoCaseRuleApi = {
  list: () => get<AutoCaseRule[]>('/auto-case-rules'),
  create: (data: Omit<AutoCaseRule, 'id'>) => post<AutoCaseRule>('/auto-case-rules', data),
  update: (id: string, data: Omit<AutoCaseRule, 'id'>) => put<AutoCaseRule>(`/auto-case-rules/${id}`, data),
  delete: (id: string) => del<void>(`/auto-case-rules/${id}`)
}

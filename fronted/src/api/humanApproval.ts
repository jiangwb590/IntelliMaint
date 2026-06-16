import { get, post } from '../services/api'
import type { HumanApproval, PaginatedResponse } from '../types'

export const humanApprovalApi = {
  // 获取待处理审批列表
  getPendingApprovals: (page: number = 0, size: number = 10) =>
    get<PaginatedResponse<HumanApproval>>(
      `/human-approvals/pending?page=${page}&size=${size}`
    ),

  // 获取用户的待处理审批
  getPendingApprovalsForUser: (userId: string) =>
    get<HumanApproval[]>(
      `/human-approvals/pending/user/${userId}`
    ),

  // 获取审批详情
  getApproval: (approvalId: string) =>
    get<HumanApproval>(
      `/human-approvals/${approvalId}`
    ),

  // 获取执行中的待处理审批
  getPendingApprovalByExecution: (executionId: string) =>
    get<HumanApproval>(
      `/human-approvals/execution/${executionId}`
    ),

  // 获取审批历史
  getApprovalHistory: (executionId: string) =>
    get<HumanApproval[]>(
      `/human-approvals/history/${executionId}`
    ),

  // 审批通过
  approve: (approvalId: string, data: { comment?: string; modifiedData?: Record<string, any> }) =>
    post<HumanApproval>(
      `/human-approvals/${approvalId}/approve`,
      data
    ),

  // 审批拒绝
  reject: (approvalId: string, data: { comment?: string }) =>
    post<HumanApproval>(
      `/human-approvals/${approvalId}/reject`,
      data
    ),

  // 编辑数据后继续
  edit: (approvalId: string, data: { editedData: Record<string, any>; comment?: string }) =>
    post<HumanApproval>(
      `/human-approvals/${approvalId}/edit`,
      data
    ),

  // 统计待处理审批数量
  countPendingApprovals: () =>
    get<number>('/human-approvals/count/pending')
}
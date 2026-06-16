import api from './api';

// ==================== 类型定义 ====================

export interface FtaNodeData {
  id?: string;
  parentId?: string | null;
  nodeType: 'EVENT' | 'AND_GATE' | 'OR_GATE';
  eventType?: 'TOP_EVENT' | 'INTERMEDIATE' | 'BASIC_EVENT' | 'UNDEVELOPED' | 'EXTERNAL';
  description: string;
  probability?: number | null;
  isConfirmed?: boolean;
  evidence?: string;
  sortOrder?: number;
  children?: FtaNodeData[];
}

export interface FiveWhyNodeData {
  whyLevel: number;
  question: string;
  answer: string;
  evidence?: string;
  isRootCause: boolean;
  correctiveAction?: string;
}

export interface RcaSummary {
  id: string;
  faultCaseId: string;
  equipmentId?: string;
  title: string;
  analysisMethod: 'FTA' | 'FIVE_WHY';
  status: 'DRAFT' | 'IN_PROGRESS' | 'COMPLETED' | 'VERIFIED';
  topEvent?: string;
  rootCause?: string;
  analyst?: string;
  createdAt: string;
  updatedAt: string;
}

export interface RcaDetail {
  id: string;
  faultCaseId: string;
  equipmentId?: string;
  title: string;
  analysisMethod: 'FTA' | 'FIVE_WHY';
  status: 'DRAFT' | 'IN_PROGRESS' | 'COMPLETED' | 'VERIFIED';
  topEvent?: string;
  ftaTree?: FtaNodeData | null;
  fiveWhyChain?: FiveWhyNodeData[];
  rootCause?: string;
  correctiveAction?: string;
  preventiveAction?: string;
  analyst?: string;
  reviewer?: string;
  reviewedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateRcaRequest {
  faultCaseId?: string;
  equipmentId?: string;
  title: string;
  analysisMethod: 'FTA' | 'FIVE_WHY';
  topEvent?: string;
}

export interface CompleteRcaRequest {
  rootCause: string;
  correctiveAction: string;
  preventiveAction?: string;
}

// ==================== API ====================

export const rcaApi = {
  /** 创建RCA分析 */
  create: (data: CreateRcaRequest) =>
    api.post<RcaDetail>('/rca', data),

  /** 获取RCA列表 */
  getList: () =>
    api.get<RcaSummary[]>('/rca'),

  /** 获取故障案例关联的RCA */
  getByFaultCase: (faultCaseId: string) =>
    api.get<RcaSummary[]>(`/rca/fault-case/${faultCaseId}`),

  /** 获取RCA详情 */
  getDetail: (rcaId: string) =>
    api.get<RcaDetail>(`/rca/${rcaId}`),

  /** 更新FTA故障树 */
  updateFtaTree: (rcaId: string, rootNode: FtaNodeData) =>
    api.put<RcaDetail>(`/rca/${rcaId}/fta-tree`, { rcaId, rootNode }),

  /** 更新5-Why分析链 */
  updateFiveWhy: (rcaId: string, chain: FiveWhyNodeData[]) =>
    api.put<RcaDetail>(`/rca/${rcaId}/five-why`, { rcaId, chain }),

  /** 完成RCA分析 */
  complete: (rcaId: string, data: CompleteRcaRequest) =>
    api.put<RcaDetail>(`/rca/${rcaId}/complete`, data),

  /** 审核RCA */
  verify: (rcaId: string, reviewer: string) =>
    api.put<RcaDetail>(`/rca/${rcaId}/verify`, null, { params: { reviewer } }),

  /** 删除RCA */
  delete: (rcaId: string) =>
    api.delete<string>(`/rca/${rcaId}`),
};

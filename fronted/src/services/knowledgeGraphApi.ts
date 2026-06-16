import api from './api';

// ==================== 类型定义 ====================

export interface GraphNode {
  id: string;
  name: string;
  entityType: string;
  description?: string;
  referenceId?: string;
  symbolSize?: number;
  category?: number;
}

export interface GraphEdge {
  id: string;
  sourceId: string;
  targetId: string;
  relationType: string;
  label?: string;
  weight?: number;
}

export interface CategoryInfo {
  name: string;
  color: string;
}

export interface GraphData {
  nodes: GraphNode[];
  edges: GraphEdge[];
  categories: CategoryInfo[];
}

export interface CreateNodeRequest {
  name: string;
  entityType: string;
  description?: string;
  referenceId?: string;
  properties?: string;
}

export interface CreateEdgeRequest {
  sourceId: string;
  targetId: string;
  relationType: string;
  label?: string;
  weight?: number;
}

// ==================== API ====================

export const knowledgeGraphApi = {
  /** 获取知识图谱数据 */
  getGraph: () =>
    api.get<GraphData>('/knowledge-graph'),

  /** 创建节点 */
  createNode: (data: CreateNodeRequest) =>
    api.post<GraphNode>('/knowledge-graph/nodes', data),

  /** 创建关系 */
  createEdge: (data: CreateEdgeRequest) =>
    api.post<GraphEdge>('/knowledge-graph/edges', data),

  /** 删除节点 */
  deleteNode: (nodeId: string) =>
    api.delete<string>(`/knowledge-graph/nodes/${nodeId}`),
};

import { get, post } from './api'

export interface FaultMode {
  id: string
  workspaceId: string
  code: string
  name: string
  equipmentType: string
  component: string
  failureMechanism: string
  symptom: string
  severity: number
  occurrence: number
  detection: number
  rpn: number
  recommendedAction: string
  createdAt: string
  updatedAt: string
}

export interface FaultModeMatchRequest {
  description: string
  limit?: number
}

export interface KnowledgeGraphDTO {
  equipmentId: string
  components: ComponentDTO[]
  relatedFaultModes: FaultModeDTO[]
  recentMaintenance: MaintenanceRecordDTO[]
}

export interface ComponentDTO {
  id: string
  name: string
  category: string
  criticalityLevel: string
  associatedFaultModes: FaultModeDTO[]
}

export interface FaultModeDTO {
  id: string
  name: string
  code: string
  symptom: string
  rpn: number
  probability: number | null
  recommendedAction: string
}

export interface MaintenanceRecordDTO {
  id: string
  maintenanceType: string
  description: string
  technician: string
  result: string
  maintenanceDate: string
}

export const faultModeApi = {
  list: (params?: { equipmentType?: string; minRpn?: number }) =>
    get<FaultMode[]>('/fault-modes', { params }),

  create: (data: Partial<FaultMode>) =>
    post<FaultMode>('/fault-modes', data),

  match: (data: FaultModeMatchRequest) =>
    post<FaultMode[]>('/fault-modes/match', data),

  getEquipmentKnowledgeGraph: (equipmentId: string) =>
    get<KnowledgeGraphDTO>(`/fault-modes/equipment/${equipmentId}/knowledge-graph`),
}

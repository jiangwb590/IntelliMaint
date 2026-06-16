import { get, post, put, del } from './api'

export interface Equipment {
  id: string
  name: string
  equipmentCode?: string
  equipmentType?: string
  model?: string
  manufacturer?: string
  location?: string
  purchaseDate?: string
  description?: string
  technicalParams?: Record<string, any>
  status?: string
  faultCount?: number
  workspaceId?: string
  createdAt?: string
  updatedAt?: string
}

export const equipmentApi = {
  list(workspaceId?: string, page?: number, size?: number, filters?: Record<string, any>) {
    return get<Equipment[]>('/equipment', { ...filters, page, size })
  },

  get(id: string) {
    return get<Equipment>(`/equipment/${id}`)
  },

  create(workspaceId: string, data: Partial<Equipment>) {
    return post<Equipment>('/equipment', data)
  },

  update(id: string, workspaceId: string, data: Partial<Equipment>) {
    return put<Equipment>(`/equipment/${id}`, data)
  },

  delete(id: string) {
    return del<void>(`/equipment/${id}`)
  },

  importFromExcel(file: File) {
    const formData = new FormData()
    formData.append('file', file)
    return post<{ successCount: number; failCount: number; errors: string[] }>('/equipment/import', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  syncFromMES(equipmentList: Partial<Equipment>[]) {
    return post<{ successCount: number; failCount: number; errors: string[] }>('/equipment/sync', equipmentList)
  },
}

/** 设备类型选项（用于下拉选择） */
export interface EquipmentTypeOption {
  value: string
  label: string
}

/** 设备类型字典条目（用于管理） */
export interface EquipmentTypeDictItem {
  id: string
  code: string
  label: string
  description?: string
  sortOrder: number
  isActive: boolean
}

export const equipmentTypeDictApi = {
  /** 获取活跃设备类型选项（下拉选择用） */
  listOptions: async () => {
    return await get<EquipmentTypeOption[]>('/equipment-type-dict/options')
  },

  /** 获取所有设备类型（管理用） */
  listAll: async () => {
    return await get<EquipmentTypeDictItem[]>('/equipment-type-dict')
  },

  /** 创建设备类型 */
  create: async (data: { code: string; label: string; description?: string; sortOrder?: number; isActive?: boolean }) => {
    return await post<EquipmentTypeDictItem>('/equipment-type-dict', data)
  },

  /** 更新设备类型 */
  update: async (code: string, data: Partial<EquipmentTypeDictItem>) => {
    return await put<EquipmentTypeDictItem>(`/equipment-type-dict/${encodeURIComponent(code)}`, data)
  },

  /** 删除设备类型 */
  delete: async (code: string) => {
    return await del<void>(`/equipment-type-dict/${encodeURIComponent(code)}`)
  },
}

import { get, post, put, del } from './api'

// ==================== 类型定义 ====================

export type EdgeDeviceType = 'GATEWAY' | 'CONTROLLER' | 'SENSOR' | 'PLC'
export type EdgeDeviceStatus = 'ONLINE' | 'OFFLINE' | 'MAINTENANCE' | 'DECOMMISSIONED'
export type EdgeCommandType = 'READ' | 'WRITE' | 'RESTART' | 'CONFIGURE' | 'CUSTOM'
export type EdgeCommandStatus = 'PENDING' | 'SENT' | 'ACKNOWLEDGED' | 'COMPLETED' | 'FAILED' | 'TIMEOUT'

export interface DeviceSummary {
  id: string
  name: string
  deviceCode: string
  type?: EdgeDeviceType
  status: EdgeDeviceStatus
  ipAddress?: string
  protocol?: string
  firmwareVersion?: string
  location?: string
  streamCount: number
  lastHeartbeatAt?: string
  createdAt?: string
}

export interface DeviceDetail {
  id: string
  name: string
  deviceCode: string
  type?: EdgeDeviceType
  status: EdgeDeviceStatus
  ipAddress?: string
  macAddress?: string
  protocol?: string
  firmwareVersion?: string
  configData?: Record<string, unknown>
  lastHeartbeatAt?: string
  location?: string
  description?: string
  streams: DataStreamItem[]
  createdAt?: string
  updatedAt?: string
}

export interface CreateDeviceRequest {
  name: string
  deviceCode: string
  type?: EdgeDeviceType
  ipAddress?: string
  macAddress?: string
  protocol?: string
  firmwareVersion?: string
  configData?: Record<string, unknown>
  location?: string
  description?: string
}

export interface DataStreamItem {
  id: string
  deviceId: string
  name: string
  streamCode: string
  dataType?: string
  unitOfMeasure?: string
  samplingIntervalMs?: number
  alertRules?: Record<string, unknown>[]
  isEnabled?: boolean
  lastValue?: number
  lastValueAt?: string
}

export interface CommandSummary {
  id: string
  deviceId: string
  deviceName: string
  name: string
  commandType: EdgeCommandType
  status: EdgeCommandStatus
  sentByName?: string
  sentAt?: string
  completedAt?: string
  errorMessage?: string
}

export interface SendCommandRequest {
  deviceId: string
  name: string
  commandType: EdgeCommandType
  payload?: Record<string, unknown>
}

// ==================== 标签映射 ====================

export const deviceTypeLabels: Record<string, string> = {
  GATEWAY: '网关',
  CONTROLLER: '控制器',
  SENSOR: '传感器',
  PLC: 'PLC',
}

export const deviceStatusLabels: Record<string, string> = {
  ONLINE: '在线',
  OFFLINE: '离线',
  MAINTENANCE: '维护中',
  DECOMMISSIONED: '已停用',
}

export const deviceStatusColors: Record<string, string> = {
  ONLINE: 'green',
  OFFLINE: 'default',
  MAINTENANCE: 'orange',
  DECOMMISSIONED: 'red',
}

export const commandTypeLabels: Record<string, string> = {
  READ: '读取',
  WRITE: '写入',
  RESTART: '重启',
  CONFIGURE: '配置',
  CUSTOM: '自定义',
}

export const commandStatusLabels: Record<string, string> = {
  PENDING: '待发送',
  SENT: '已发送',
  ACKNOWLEDGED: '已确认',
  COMPLETED: '已完成',
  FAILED: '失败',
  TIMEOUT: '超时',
}

// ==================== API ====================

export const edgeApi = {
  // 设备管理
  getDevices: (params?: { type?: string; status?: string }) =>
    get<DeviceSummary[]>('/edge/devices', params),

  getDeviceDetail: (deviceId: string) =>
    get<DeviceDetail>(`/edge/devices/${deviceId}`),

  createDevice: (data: CreateDeviceRequest) =>
    post<DeviceDetail>('/edge/devices', data),

  updateDevice: (deviceId: string, data: Partial<CreateDeviceRequest & { status: string }>) =>
    put<DeviceDetail>(`/edge/devices/${deviceId}`, data),

  deleteDevice: (deviceId: string) =>
    del(`/edge/devices/${deviceId}`),

  // 数据流
  getStreams: (deviceId?: string) =>
    get<DataStreamItem[]>('/edge/streams', { deviceId }),

  createStream: (data: { deviceId: string; name: string; streamCode: string; dataType?: string; unitOfMeasure?: string; samplingIntervalMs?: number }) =>
    post<DataStreamItem>('/edge/streams', data),

  deleteStream: (streamId: string) =>
    del(`/edge/streams/${streamId}`),

  // 命令
  sendCommand: (data: SendCommandRequest) =>
    post<CommandSummary>('/edge/commands', data),

  getCommands: (params?: { deviceId?: string; status?: string }) =>
    get<CommandSummary[]>('/edge/commands', params),
}

// api/edge.js - 边缘计算API

var api = require('../utils/api')
var get = api.get
var post = api.post
var put = api.put

/**
 * 获取边缘设备列表
 */
var getEdgeDevices = function(status) {
  return get('/edge/devices', { status: status || '' })
}

/**
 * 获取边缘设备详情
 */
var getEdgeDeviceDetail = function(deviceId) {
  return get('/edge/devices/' + deviceId)
}

/**
 * 获取设备数据流
 */
var getDeviceStreams = function(deviceId) {
  return get('/edge/streams', { deviceId: deviceId })
}

/**
 * 发送设备命令
 */
var sendDeviceCommand = function(deviceId, data) {
  data = data || {}
  data.deviceId = deviceId
  return post('/edge/commands', data)
}

/**
 * 获取设备命令列表
 */
var getDeviceCommands = function(deviceId) {
  return get('/edge/commands', { deviceId: deviceId })
}

/**
 * 获取设备类型标签
 */
var getDeviceTypeLabel = function(type) {
  var map = {
    'GATEWAY': '网关',
    'CONTROLLER': '控制器',
    'SENSOR': '传感器',
    'PLC': 'PLC'
  }
  return map[type] || type
}

/**
 * 获取设备状态标签
 */
var getDeviceStatusLabel = function(status) {
  var map = {
    'ONLINE': '在线',
    'OFFLINE': '离线',
    'MAINTENANCE': '维护中',
    'DECOMMISSIONED': '已退役'
  }
  return map[status] || status
}

/**
 * 获取设备状态颜色class
 */
var getDeviceStatusClass = function(status) {
  var map = {
    'ONLINE': 'online',
    'OFFLINE': 'offline',
    'MAINTENANCE': 'maintenance',
    'DECOMMISSIONED': 'decommissioned'
  }
  return map[status] || ''
}

module.exports = {
  getEdgeDevices: getEdgeDevices,
  getEdgeDeviceDetail: getEdgeDeviceDetail,
  getDeviceStreams: getDeviceStreams,
  sendDeviceCommand: sendDeviceCommand,
  getDeviceCommands: getDeviceCommands,
  getDeviceTypeLabel: getDeviceTypeLabel,
  getDeviceStatusLabel: getDeviceStatusLabel,
  getDeviceStatusClass: getDeviceStatusClass
}

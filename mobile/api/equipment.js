// api/equipment.js - 设备API

var api = require('../utils/api')
var get = api.get

/**
 * 根据编码获取设备信息
 */
var getEquipmentByCode = function(code) {
  return get('/equipment/by-code', { code: code })
}

/**
 * 获取设备详情
 */
var getEquipmentDetail = function(id) {
  return get('/equipment/' + id)
}

/**
 * 获取设备健康数据
 */
var getEquipmentHealth = function(id) {
  return get('/equipment/' + id + '/health')
}

/**
 * 获取设备预测信息
 */
var getEquipmentPrediction = function(id) {
  return get('/prediction/equipment/' + id + '/latest')
}

/**
 * 获取设备历史故障
 */
var getEquipmentFaults = function(id, params) {
  return get('/equipment/' + id + '/faults', params)
}

/**
 * 获取设备传感器实时数据
 */
var getEquipmentSensorData = function(id) {
  return get('/equipment/' + id + '/sensor-data')
}

/**
 * 获取设备维护记录
 */
var getEquipmentMaintenance = function(id, params) {
  return get('/equipment/' + id + '/maintenance', params)
}

/**
 * 搜索设备
 */
var searchEquipment = function(keyword) {
  return get('/equipment/search', { keyword: keyword })
}

module.exports = {
  getEquipmentByCode: getEquipmentByCode,
  getEquipmentDetail: getEquipmentDetail,
  getEquipmentHealth: getEquipmentHealth,
  getEquipmentPrediction: getEquipmentPrediction,
  getEquipmentFaults: getEquipmentFaults,
  getEquipmentSensorData: getEquipmentSensorData,
  getEquipmentMaintenance: getEquipmentMaintenance,
  searchEquipment: searchEquipment
}

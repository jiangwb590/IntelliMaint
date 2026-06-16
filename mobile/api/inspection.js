// api/inspection.js - 巡检API

var api = require('../utils/api')
var get = api.get
var post = api.post
var put = api.put

/**
 * 获取我的巡检任务
 */
var getMyInspectionTasks = function(status) {
  return get('/inspection/records/my', { status: status || '' })
}

/**
 * 获取巡检路线列表
 */
var getInspectionRoutes = function(status) {
  return get('/inspection/routes', { status: status || '' })
}

/**
 * 获取巡检路线详情
 */
var getRouteDetail = function(routeId) {
  return get('/inspection/routes/' + routeId)
}

/**
 * 开始巡检
 */
var startInspection = function(routeId) {
  return post('/inspection/records', { routeId: routeId })
}

/**
 * 获取巡检详情
 */
var getInspectionDetail = function(recordId) {
  return get('/inspection/records/' + recordId)
}

/**
 * 打卡检查
 */
var checkCheckpoint = function(recordId, data) {
  return post('/inspection/records/' + recordId + '/check', data)
}

/**
 * 异常上报
 */
var reportAbnormal = function(recordId, data) {
  return post('/inspection/records/' + recordId + '/abnormal', data)
}

/**
 * 完成巡检
 */
var completeInspection = function(recordId) {
  return put('/inspection/records/' + recordId + '/complete')
}

module.exports = {
  getMyInspectionTasks: getMyInspectionTasks,
  getInspectionRoutes: getInspectionRoutes,
  getRouteDetail: getRouteDetail,
  startInspection: startInspection,
  getInspectionDetail: getInspectionDetail,
  checkCheckpoint: checkCheckpoint,
  reportAbnormal: reportAbnormal,
  completeInspection: completeInspection
}

// api/factory.js - 工厂地图API

var api = require('../utils/api')
var get = api.get
var post = api.post
var put = api.put

/**
 * 获取工厂概览
 */
var getFactoryOverview = function() {
  return get('/factory-map/overview')
}

/**
 * 获取楼层地图视图
 */
var getFloorView = function(floorId) {
  return get('/factory-map/view/' + floorId)
}

/**
 * 获取车间列表
 */
var getWorkshops = function() {
  return get('/factory-map/workshops')
}

/**
 * 获取楼层设备位置
 */
var getFloorPositions = function(floorId) {
  return get('/factory-map/floors/' + floorId + '/positions')
}

/**
 * 自动布局
 */
var autoLayout = function(floorId) {
  return post('/factory-map/floors/' + floorId + '/auto-layout')
}

module.exports = {
  getFactoryOverview: getFactoryOverview,
  getFloorView: getFloorView,
  getWorkshops: getWorkshops,
  getFloorPositions: getFloorPositions,
  autoLayout: autoLayout
}

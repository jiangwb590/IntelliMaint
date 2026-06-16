// api/dashboard.js - 数据概览API

var api = require('../utils/api')
var get = api.get

/**
 * 获取数据概览
 */
var getDashboardData = function() {
  return get('/mobile/dashboard')
}

module.exports = {
  getDashboardData: getDashboardData
}

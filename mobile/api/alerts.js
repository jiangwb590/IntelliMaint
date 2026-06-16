// api/alerts.js - 告警中心API

var api = require('../utils/api')
var get = api.get

/**
 * 获取告警列表
 */
var getAlerts = function(level) {
  return get('/mobile/alerts', { level: level || 'all' })
}

/**
 * 告警级别标签
 */
var LEVEL_MAP = {
  'high': { text: '高风险', color: 'red', tagColor: 'red' },
  'medium': { text: '中风险', color: 'orange', tagColor: 'orange' },
  'low': { text: '低风险', color: 'blue', tagColor: 'blue' },
  'resolved': { text: '已解决', color: 'green', tagColor: 'green' }
}

var getLevelInfo = function(level) {
  return LEVEL_MAP[level] || LEVEL_MAP['medium']
}

module.exports = {
  getAlerts: getAlerts,
  LEVEL_MAP: LEVEL_MAP,
  getLevelInfo: getLevelInfo
}

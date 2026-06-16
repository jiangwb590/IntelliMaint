// api/report.js - 报表API

var api = require('../utils/api')
var get = api.get
var post = api.post

/**
 * 获取报表模板列表
 */
var getReportTemplates = function(category) {
  return get('/report/templates', { category: category || '' })
}

/**
 * 获取报表模板详情
 */
var getReportTemplateDetail = function(templateId) {
  return get('/report/templates/' + templateId)
}

/**
 * 生成报表
 */
var generateReport = function(data) {
  return post('/report/instances/generate', data)
}

/**
 * 获取报表实例列表
 */
var getReportInstances = function(status) {
  return get('/report/instances', { status: status || '' })
}

/**
 * 获取报表实例详情
 */
var getReportInstanceDetail = function(instanceId) {
  return get('/report/instances/' + instanceId)
}

/**
 * 获取报表分类标签
 */
var getCategoryLabel = function(category) {
  var map = {
    'MAINTENANCE': '维保报表',
    'INSPECTION': '巡检报表',
    'FAULT': '故障报表',
    'EQUIPMENT': '设备报表',
    'COMPLIANCE': '合规报表',
    'PERFORMANCE': '绩效报表'
  }
  return map[category] || category
}

/**
 * 获取状态标签
 */
var getStatusLabel = function(status) {
  var map = {
    'GENERATING': '生成中',
    'COMPLETED': '已完成',
    'FAILED': '生成失败'
  }
  return map[status] || status
}

/**
 * 获取格式标签
 */
var getFormatLabel = function(format) {
  var map = {
    'PDF': 'PDF',
    'EXCEL': 'Excel',
    'WORD': 'Word',
    'HTML': 'HTML'
  }
  return map[format] || format
}

module.exports = {
  getReportTemplates: getReportTemplates,
  getReportTemplateDetail: getReportTemplateDetail,
  generateReport: generateReport,
  getReportInstances: getReportInstances,
  getReportInstanceDetail: getReportInstanceDetail,
  getCategoryLabel: getCategoryLabel,
  getStatusLabel: getStatusLabel,
  getFormatLabel: getFormatLabel
}

// api/compliance.js - 合规审计API

var api = require('../utils/api')
var get = api.get
var post = api.post
var put = api.put

/**
 * 获取合规条款列表
 */
var getComplianceClauses = function(category) {
  return get('/compliance/clauses', { category: category || '' })
}

/**
 * 获取审计列表
 */
var getComplianceAudits = function(status) {
  return get('/compliance/audits', { status: status || '' })
}

/**
 * 获取审计详情
 */
var getAuditDetail = function(auditId) {
  return get('/compliance/audits/' + auditId)
}

/**
 * 创建审计
 */
var createAudit = function(data) {
  return post('/compliance/audits', data)
}

/**
 * 开始审计
 */
var startAudit = function(auditId) {
  return post('/compliance/audits/' + auditId + '/start')
}

/**
 * 评估条款
 */
var assessClause = function(auditId, clauseId, data) {
  data = data || {}
  data.clauseId = clauseId
  return post('/compliance/audits/' + auditId + '/assess', data)
}

/**
 * 获取分类标签
 */
var getCategoryLabel = function(category) {
  var map = {
    'CONTEXT': '组织环境',
    'LEADERSHIP': '领导作用',
    'PLANNING': '策划',
    'SUPPORT': '支持',
    'OPERATION': '运行',
    'PERFORMANCE_EVALUATION': '绩效评价',
    'IMPROVEMENT': '改进'
  }
  return map[category] || category
}

/**
 * 获取审计状态标签
 */
var getAuditStatusLabel = function(status) {
  var map = {
    'PLANNED': '计划中',
    'IN_PROGRESS': '进行中',
    'COMPLETED': '已完成'
  }
  return map[status] || status
}

/**
 * 获取评估结果标签
 */
var getAssessmentResultLabel = function(result) {
  var map = {
    'COMPLIANT': '合规',
    'PARTIAL': '部分合规',
    'NON_COMPLIANT': '不合规',
    'NOT_ASSESSED': '未评估'
  }
  return map[result] || result
}

/**
 * 获取评估结果颜色class
 */
var getAssessmentResultClass = function(result) {
  var map = {
    'COMPLIANT': 'compliant',
    'PARTIAL': 'partial',
    'NON_COMPLIANT': 'non-compliant',
    'NOT_ASSESSED': 'not-assessed'
  }
  return map[result] || ''
}

module.exports = {
  getComplianceClauses: getComplianceClauses,
  getComplianceAudits: getComplianceAudits,
  getAuditDetail: getAuditDetail,
  createAudit: createAudit,
  startAudit: startAudit,
  assessClause: assessClause,
  getCategoryLabel: getCategoryLabel,
  getAuditStatusLabel: getAuditStatusLabel,
  getAssessmentResultLabel: getAssessmentResultLabel,
  getAssessmentResultClass: getAssessmentResultClass
}

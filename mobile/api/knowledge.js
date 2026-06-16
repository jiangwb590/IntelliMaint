// api/knowledge.js - 知识库API

var api = require('../utils/api')
var get = api.get
var post = api.post

/**
 * 搜索知识
 */
var searchKnowledge = function(query, options) {
  options = options || {}
  return get('/knowledge/search', {
    query: query,
    limit: options.limit || 10,
    type: options.type
  })
}

/**
 * 获取知识详情
 */
var getKnowledgeDetail = function(id) {
  return get('/knowledge/' + id)
}

/**
 * 获取故障知识
 */
var getFaultKnowledge = function(params) {
  return get('/knowledge/faults', params)
}

/**
 * 根据故障类型获取解决方案
 */
var getSolutionByFaultType = function(faultType, equipmentId) {
  return get('/knowledge/solution', { faultType: faultType, equipmentId: equipmentId })
}

/**
 * 获取热门知识
 */
var getHotKnowledge = function(limit) {
  return get('/knowledge/hot', { limit: limit || 10 })
}

/**
 * 知识反馈（有用/无用）
 */
var feedbackKnowledge = function(knowledgeId, useful) {
  return post('/knowledge/' + knowledgeId + '/feedback', { useful: useful })
}

module.exports = {
  searchKnowledge: searchKnowledge,
  getKnowledgeDetail: getKnowledgeDetail,
  getFaultKnowledge: getFaultKnowledge,
  getSolutionByFaultType: getSolutionByFaultType,
  getHotKnowledge: getHotKnowledge,
  feedbackKnowledge: feedbackKnowledge
}
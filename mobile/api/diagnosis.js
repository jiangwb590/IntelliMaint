// api/diagnosis.js - 诊断API

var api = require('../utils/api')
var get = api.get
var post = api.post
var upload = api.upload

/**
 * 创建诊断请求
 */
var createDiagnosis = function(data) {
  return post('/diagnosis', data)
}

/**
 * 获取诊断列表
 */
var getDiagnosisList = function(params) {
  return get('/diagnosis', params)
}

/**
 * 获取诊断详情
 */
var getDiagnosisDetail = function(id) {
  return get('/diagnosis/' + id)
}

/**
 * 触发AI诊断
 */
var triggerDiagnosis = function(diagnosisId) {
  return post('/diagnosis/' + diagnosisId + '/trigger')
}

/**
 * 获取诊断结果
 */
var getDiagnosisResult = function(diagnosisId) {
  return get('/diagnosis/' + diagnosisId + '/result')
}

/**
 * 评分诊断结果
 */
var rateDiagnosis = function(diagnosisId, rating, comment) {
  return post('/diagnosis/' + diagnosisId + '/rate', { rating: rating, comment: comment })
}

/**
 * 图片诊断
 */
var imageDiagnosis = function(imagePath, equipmentId) {
  return upload('/diagnosis/image', imagePath, { equipmentId: equipmentId })
}

/**
 * 语音诊断
 */
var voiceDiagnosis = function(voicePath, equipmentId) {
  return upload('/diagnosis/voice', voicePath, { equipmentId: equipmentId })
}

module.exports = {
  createDiagnosis: createDiagnosis,
  getDiagnosisList: getDiagnosisList,
  getDiagnosisDetail: getDiagnosisDetail,
  triggerDiagnosis: triggerDiagnosis,
  getDiagnosisResult: getDiagnosisResult,
  rateDiagnosis: rateDiagnosis,
  imageDiagnosis: imageDiagnosis,
  voiceDiagnosis: voiceDiagnosis
}
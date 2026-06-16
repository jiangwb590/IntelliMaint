// api/workorder.js - 工单/故障案例API

var api = require('../utils/api')
var get = api.get
var post = api.post
var put = api.put

/**
 * 获取故障案例列表
 */
var getFaultCaseList = function(params) {
  return get('/fault-cases', params)
}

/**
 * 获取我的工单（按状态筛选）
 */
var getMyWorkOrders = function(status) {
  var statusMap = {
    'pending': 'PENDING_DIAGNOSIS',
    'processing': 'IN_PROGRESS',
    'verifying': 'TO_VERIFY',
    'closed': 'CLOSED'
  }
  return get('/fault-cases', { 
    status: statusMap[status] || status 
  })
}

/**
 * 获取故障案例详情
 */
var getFaultCaseDetail = function(id) {
  return get('/fault-cases/' + id)
}

/**
 * 创建故障案例（手动报修）
 */
var createFaultCase = function(data) {
  return post('/fault-case', data)
}

/**
 * 状态流转
 */
var transitionStatus = function(id, toStatus, remark) {
  return post('/fault-cases/' + id + '/transition', {
    toStatus: toStatus,
    remark: remark
  })
}

/**
 * 接单（开始处理）
 */
var acceptWorkOrder = function(id) {
  return transitionStatus(id, 'IN_PROGRESS', '接单开始处理')
}

/**
 * 提交验证（完成维修）
 */
var submitForVerify = function(id, remark) {
  return transitionStatus(id, 'TO_VERIFY', remark || '维修完成，待验证')
}

/**
 * 确认闭环
 */
var confirmClose = function(id, reviewData) {
  return post('/fault-cases/' + id + '/review', reviewData)
}

/**
 * 更新SOP进度
 */
var updateSopProgress = function(id, sopProgress, sopSteps, remark) {
  return put('/fault-cases/' + id + '/sop-progress', {
    sopProgress: sopProgress,
    sopSteps: sopSteps,
    remark: remark
  })
}

/**
 * 完成SOP步骤
 */
var completeSopStep = function(id, stepIndex, remark) {
  return post('/fault-cases/' + id + '/sop-step/' + stepIndex + '/complete', { remark: remark })
}

/**
 * 获取操作日志
 */
var getActionLogs = function(id) {
  return get('/fault-cases/' + id + '/logs')
}

/**
 * 评分诊断结果
 */
var rateDiagnosis = function(id, rating, comment) {
  return post('/fault-cases/' + id + '/rate-diagnosis', { rating: rating, comment: comment })
}

/**
 * 获取待处理工单数量
 */
var getPendingCount = function() {
  return get('/fault-cases', { status: 'PENDING_DIAGNOSIS' }).then(function(list) {
    return list ? list.length : 0
  })
}

/**
 * 快速报修
 */
var quickReport = function(equipmentId, title, description, priority) {
  return post('/fault-case', {
    equipmentId: equipmentId,
    title: title,
    description: description,
    riskLevel: priority || 'MEDIUM'
  })
}

/**
 * 工单签字确认
 */
var signWorkOrder = function(id, signerType, signatureBase64, signerName) {
  return post('/scheduling/work-orders/' + id + '/sign', {
    signerType: signerType,
    signatureBase64: signatureBase64,
    signerName: signerName
  })
}

/**
 * 获取工单签字信息
 */
var getWorkOrderSignature = function(id) {
  return get('/scheduling/work-orders/' + id + '/signature')
}

module.exports = {
  getFaultCaseList: getFaultCaseList,
  getMyWorkOrders: getMyWorkOrders,
  getFaultCaseDetail: getFaultCaseDetail,
  createFaultCase: createFaultCase,
  transitionStatus: transitionStatus,
  acceptWorkOrder: acceptWorkOrder,
  submitForVerify: submitForVerify,
  confirmClose: confirmClose,
  updateSopProgress: updateSopProgress,
  completeSopStep: completeSopStep,
  getActionLogs: getActionLogs,
  rateDiagnosis: rateDiagnosis,
  getPendingCount: getPendingCount,
  quickReport: quickReport,
  signWorkOrder: signWorkOrder,
  getWorkOrderSignature: getWorkOrderSignature,
  // 兼容旧名称
  getWorkOrderList: getFaultCaseList,
  getWorkOrderDetail: getFaultCaseDetail,
  startRepair: acceptWorkOrder,
  completeRepair: submitForVerify
}

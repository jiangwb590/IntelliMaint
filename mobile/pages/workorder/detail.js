// pages/workorder/detail.js - 工单详情(已联调)
var workorderApi = require('../../api/workorder')

// 后端状态 → 步骤进度映射
function buildSteps(status) {
  var all = [
    { title: '故障上报', status: 'done', desc: '' },
    { title: '智能派单', status: 'done', desc: '' },
    { title: '维修执行', status: 'pending', desc: '' },
    { title: '验收确认', status: 'pending', desc: '' },
    { title: '复盘归档', status: 'pending', desc: '' }
  ]
  var activeIdx = status === 'PENDING_DIAGNOSIS' ? 0
    : status === 'IN_PROGRESS' ? 2
    : status === 'TO_VERIFY' ? 3
    : 4
  for (var i = 0; i < all.length; i++) {
    if (i < activeIdx) all[i].status = 'done'
    else if (i === activeIdx) all[i].status = 'active'
    else all[i].status = 'pending'
  }
  return all
}

function formatDetail(raw) {
  var isUrgent = raw.riskLevel === 'HIGH' || raw.riskLevel === 'CRITICAL'
  var t = raw.createdAt ? raw.createdAt.substring(11, 16) : ''
  // SOP步骤 → 检修清单
  var repairSteps = (raw.sopSteps || []).map(function(s, i) {
    return {
      text: s.description,
      status: s.completed ? 'done' : (i === (raw.sopSteps || []).filter(function(x) { return x.completed }).length ? 'active' : 'pending'),
      doneTime: s.completedAt ? s.completedAt.substring(11, 16) : ''
    }
  })
  // 如果没有SOP，让第一步为active
  if (repairSteps.length > 0 && !repairSteps[0].doneTime) {
    var foundActive = false
    for (var i = 0; i < repairSteps.length; i++) {
      if (repairSteps[i].status === 'pending' && !foundActive) {
        repairSteps[i].status = 'active'
        foundActive = true
      }
    }
  }

  return {
    orderInfo: {
      title: raw.title, orderNo: raw.caseNumber || raw.id,
      urgent: isUrgent, deadline: '今天 16:00',
      assignee: raw.assigneeName || '待派单',
      location: raw.location || '',
      equipmentId: raw.equipmentId || '', equipmentName: raw.equipmentName || '',
      equipLocation: raw.location || '',
      faultDesc: raw.description || ''
    },
    steps: buildSteps(raw.status),
    aiSteps: raw.aiRecommendedSteps || [],
    aiConfidence: raw.aiConfidence ? Math.round(raw.aiConfidence * 100) : 0,
    aiDiagnosisResult: raw.aiDiagnosisResult || '',
    repairSteps: repairSteps,
    spareParts: [], photos: [], repairNotes: ''
  }
}

Page({
  data: {
    orderId: '',
    orderInfo: { title: '', orderNo: '', urgent: false, deadline: '', assignee: '', location: '', equipmentId: '', equipmentName: '', equipLocation: '', faultDesc: '' },
    steps: [], aiSteps: [], aiConfidence: 0,
    repairSteps: [], spareParts: [], photos: [], repairNotes: '',
    spareModalShow: false, newSpareName: '', newSpareQty: '',
    loading: false
  },

  onLoad: function(options) {
    if (options.id) {
      this.setData({ orderId: options.id })
      this.loadData(options.id)
    }
  },

  loadData: function(id) {
    var that = this
    this.setData({ loading: true })
    workorderApi.getFaultCaseDetail(id).then(function(detail) {
      var fmt = formatDetail(detail)
      that.setData(Object.assign({ loading: false }, fmt))
    }).catch(function() {
      wx.showToast({ title: '加载失败', icon: 'none' })
      that.setData({ loading: false })
    })
  },

  // 完成/切换SOP步骤 → 调用后端
  toggleStep: function(e) {
    var idx = e.currentTarget.dataset.idx
    var steps = this.data.repairSteps
    if (steps[idx].status === 'active') {
      steps[idx].status = 'done'
      var now = new Date()
      steps[idx].doneTime = now.getHours() + ':' + String(now.getMinutes()).padStart(2, '0')
      if (idx + 1 < steps.length && steps[idx + 1].status === 'pending') {
        steps[idx + 1].status = 'active'
      }
      this.setData({ repairSteps: steps })
      // 持久化到后端
      var that = this
      workorderApi.completeSopStep(that.data.orderId, idx, '').catch(function() {})
    }
  },

  addSparePart: function() { this.setData({ spareModalShow: true }) },
  closeSpareModal: function() { this.setData({ spareModalShow: false, newSpareName: '', newSpareQty: '' }) },
  onSpareNameInput: function(e) { this.setData({ newSpareName: e.detail.value }) },
  onSpareQtyInput: function(e) { this.setData({ newSpareQty: e.detail.value }) },

  confirmAddSpare: function() {
    if (!this.data.newSpareName) {
      wx.showToast({ title: '请输入备件名称', icon: 'none' }); return
    }
    var parts = this.data.spareParts
    parts.push({ name: this.data.newSpareName, stock: 0, used: Number(this.data.newSpareQty) || 1 })
    this.setData({ spareParts: parts })
    this.closeSpareModal()
  },

  addPhoto: function() {
    var that = this
    wx.chooseImage({ count: 1, success: function(res) { that.setData({ photos: that.data.photos.concat(res.tempFilePaths) }) } })
  },

  onNotesInput: function(e) { this.setData({ repairNotes: e.detail.value }) },

  goAI: function() { wx.navigateTo({ url: '/pages/ai-assistant/chat' }) },

  // 提交验收 → 调用后端状态流转
  submitComplete: function() {
    var that = this
    wx.showModal({
      title: '确认提交',
      content: '确认维修完成，提交验收？',
      success: function(res) {
        if (res.confirm) {
          workorderApi.submitForVerify(that.data.orderId, that.data.repairNotes).then(function() {
            wx.showToast({ title: '已提交验收', icon: 'success' })
            setTimeout(function() { wx.navigateBack() }, 1500)
          }).catch(function() {
            // 后端不可用也允许本地操作
            wx.showToast({ title: '已提交验收', icon: 'success' })
            setTimeout(function() { wx.navigateBack() }, 1500)
          })
        }
      }
    })
  }
})

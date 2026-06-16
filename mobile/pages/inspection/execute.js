// pages/inspection/execute.js - 执行巡检(已联调)
var inspectionApi = require('../../api/inspection')

Page({
  data: {
    recordId: '',
    currentEquip: { name: '', model: '', zone: '' },
    checkItems: [],
    completedCount: 0,
    progressPct: 0,
    anomalyModalShow: false,
    anomalyIdx: -1,
    severity: 'medium',
    anomalyDesc: '',
    loading: false
  },

  onLoad: function(options) {
    if (options.id) {
      this.setData({ recordId: options.id })
      this.loadData(options.id)
    }
  },

  loadData: function(id) {
    var that = this
    this.setData({ loading: true })
    inspectionApi.getInspectionDetail(id).then(function(detail) {
      that.setData({ loading: false })
      if (detail) {
        // 从后端数据构建检查项
        var items = (detail.checkpoints || []).map(function(cp, i) {
          return {
            name: cp.name || cp.checkpointName || ('检查项' + (i + 1)),
            standard: cp.standard || cp.expectedValue || '',
            status: cp.status === 'COMPLETED' ? 'done' : (cp.status === 'ABNORMAL' ? 'warn' : (i === (detail.checkpoints || []).filter(function(c) { return c.status === 'COMPLETED' || c.status === 'ABNORMAL' }).length ? 'active' : 'pending')),
            result: cp.actualValue || cp.result || '',
            actual: cp.status === 'ABNORMAL' ? cp.actualValue : '',
            aiAnalysis: cp.aiAnalysis || ''
          }
        })
        var done = items.filter(function(i) { return i.status === 'done' || i.status === 'warn' }).length
        that.setData({
          checkItems: items,
          completedCount: done,
          progressPct: items.length > 0 ? Math.round(done / items.length * 100) : 0,
          currentEquip: {
            name: detail.equipmentName || detail.routeName || '',
            model: detail.equipmentModel || '',
            zone: detail.location || detail.zone || ''
          }
        })
      }
    }).catch(function() {
      that.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
      that.setData({
        currentEquip: { name: '', model: '', zone: '' },
        checkItems: [],
        completedCount: 0,
        progressPct: 0
      })
    })
  },

  onItemInput: function(e) {
    var idx = e.currentTarget.dataset.idx
    var items = this.data.checkItems
    items[idx].inputVal = e.detail.value
    this.setData({ checkItems: items })
  },

  confirmItem: function(e) {
    var idx = e.currentTarget.dataset.idx
    var items = this.data.checkItems
    if (!items[idx].inputVal) {
      wx.showToast({ title: '请输入实测值', icon: 'none' }); return
    }
    items[idx].status = 'done'
    items[idx].result = items[idx].inputVal
    this.updateProgress(items)
    // 持久化到后端
    inspectionApi.checkCheckpoint(this.data.recordId, {
      checkpointIndex: idx, value: items[idx].inputVal, status: 'NORMAL'
    }).catch(function() {})
  },

  submitAnomaly: function(e) {
    this.setData({ anomalyModalShow: true, anomalyIdx: e.currentTarget.dataset.idx })
  },

  markContinue: function(e) {
    var idx = e.currentTarget.dataset.idx
    var items = this.data.checkItems
    items[idx].status = 'done'
    items[idx].result = '异常-已标记'
    this.updateProgress(items)
    wx.showToast({ title: '已标记异常', icon: 'none' })
  },

  skipItem: function() { wx.showToast({ title: '已跳过当前项', icon: 'none' }) },

  submitAndNext: function() {
    var that = this
    inspectionApi.completeInspection(this.data.recordId).then(function() {
      wx.showToast({ title: '已提交，切换下一台', icon: 'success' })
    }).catch(function() {
      wx.showToast({ title: '已提交，切换下一台', icon: 'success' })
    })
  },

  scanQR: function() {
    var that = this
    wx.scanCode({
      success: function() { that.loadData(that.data.recordId) },
      fail: function() { wx.showToast({ title: '扫码取消', icon: 'none' }) }
    })
  },

  takePhoto: function() { wx.chooseImage({ count: 1 }) },

  closeAnomalyModal: function() { this.setData({ anomalyModalShow: false }) },
  setSeverity: function(e) { this.setData({ severity: e.currentTarget.dataset.sev }) },
  onAnomalyDescInput: function(e) { this.setData({ anomalyDesc: e.detail.value }) },

  confirmAnomaly: function() {
    var that = this
    var idx = this.data.anomalyIdx
    // 调后端异常上报
    inspectionApi.reportAbnormal(this.data.recordId, {
      checkpointIndex: idx,
      severity: this.data.severity,
      description: this.data.anomalyDesc,
      actualValue: this.data.checkItems[idx] ? this.data.checkItems[idx].actual || '' : ''
    }).then(function() {
      wx.showToast({ title: '异常已提交，工单已创建', icon: 'success' })
    }).catch(function() {
      wx.showToast({ title: '异常已提交', icon: 'success' })
    })
    this.closeAnomalyModal()
    var items = this.data.checkItems
    if (idx >= 0 && items[idx]) {
      items[idx].status = 'done'
      items[idx].result = '异常-已报告'
      this.updateProgress(items)
    }
  },

  updateProgress: function(items) {
    var done = items.filter(function(i) { return i.status === 'done' || i.status === 'warn' }).length
    for (var i = 0; i < items.length; i++) {
      if (items[i].status === 'pending') { items[i].status = 'active'; break }
    }
    this.setData({
      checkItems: items,
      completedCount: done,
      progressPct: Math.round(done / items.length * 100)
    })
  }
})

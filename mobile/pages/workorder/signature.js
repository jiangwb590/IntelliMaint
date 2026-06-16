// pages/workorder/signature.js
var workorderApi = require('../../api/workorder')

Page({
  data: {
    workOrderId: '',
    workOrder: null,
    signerType: 'TECHNICIAN',
    signerName: '',
    showSignaturePad: false,
    signatureBase64: '',
    existingSignature: null,
    submitting: false,
    loading: true
  },

  onLoad: function(options) {
    if (options.id) {
      this.setData({ workOrderId: options.id })
    }
    if (options.type === 'supervisor') {
      this.setData({ signerType: 'SUPERVISOR' })
    }
    // 获取用户名
    var app = getApp()
    var userInfo = app.globalData.userInfo
    if (userInfo && userInfo.username) {
      this.setData({ signerName: userInfo.username })
    }
    this.loadData()
  },

  loadData: function() {
    var that = this
    this.setData({ loading: true })

    Promise.all([
      workorderApi.getWorkOrderDetail(this.data.workOrderId).catch(function() { return null }),
      workorderApi.getWorkOrderSignature(this.data.workOrderId).catch(function() { return null })
    ]).then(function(results) {
      var detail = results[0]
      var sigInfo = results[1]

      that.setData({
        workOrder: detail,
        existingSignature: sigInfo,
        loading: false
      })
    }).catch(function() {
      that.setData({ loading: false })
    })
  },

  onSignerTypeChange: function(e) {
    this.setData({ signerType: e.detail.value })
  },

  onSignerNameInput: function(e) {
    this.setData({ signerName: e.detail.value })
  },

  onOpenSignaturePad: function() {
    if (!this.data.signerName) {
      wx.showToast({ title: '请先填写签字人姓名', icon: 'none' })
      return
    }
    this.setData({ showSignaturePad: true })
  },

  onSignatureConfirm: function(e) {
    this.setData({
      signatureBase64: e.detail.signatureBase64,
      showSignaturePad: false
    })
  },

  onSignatureCancel: function() {
    this.setData({ showSignaturePad: false })
  },

  onClearSignature: function() {
    this.setData({ signatureBase64: '' })
  },

  onSubmit: function() {
    var that = this
    if (!this.data.signatureBase64) {
      wx.showToast({ title: '请先签字', icon: 'none' })
      return
    }
    if (!this.data.signerName) {
      wx.showToast({ title: '请填写签字人姓名', icon: 'none' })
      return
    }

    wx.showModal({
      title: '确认签字',
      content: '确认提交签字？签字后将无法修改。',
      success: function(res) {
        if (res.confirm) {
          that.submitSignature()
        }
      }
    })
  },

  submitSignature: function() {
    var that = this
    this.setData({ submitting: true })
    wx.showLoading({ title: '提交中...' })

    workorderApi.signWorkOrder(
      this.data.workOrderId,
      this.data.signerType,
      this.data.signatureBase64,
      this.data.signerName
    ).then(function(result) {
      wx.hideLoading()
      that.setData({ submitting: false })

      wx.showToast({ title: '签字成功', icon: 'success' })

      // 延迟返回上一页
      setTimeout(function() {
        wx.navigateBack()
      }, 1500)
    }).catch(function(error) {
      wx.hideLoading()
      that.setData({ submitting: false })
      wx.showToast({ title: error.message || '签字失败', icon: 'none' })
    })
  },

  formatTime: function(time) {
    if (!time) return ''
    var date = new Date(time)
    var y = date.getFullYear()
    var m = date.getMonth() + 1
    var d = date.getDate()
    var h = date.getHours()
    var min = date.getMinutes()
    return y + '/' + (m < 10 ? '0' + m : m) + '/' + (d < 10 ? '0' + d : d) + ' ' + (h < 10 ? '0' + h : h) + ':' + (min < 10 ? '0' + min : min)
  }
})

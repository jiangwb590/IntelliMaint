// pages/scan/scan.js
var equipmentApi = require('../../api/equipment')

Page({
  data: {
    scanning: false,
    scanHistory: [],
    loading: false
  },

  onLoad: function() {
    this.loadScanHistory()
  },

  onShow: function() {
    this.loadScanHistory()
  },

  loadScanHistory: function() {
    try {
      var history = wx.getStorageSync('scanHistory') || []
      this.setData({ scanHistory: history.slice(0, 10) })
    } catch (error) {
      console.error('加载扫描历史失败:', error)
    }
  },

  onStartScanTap: function() {
    var that = this
    this.setData({ scanning: true })
    
    wx.scanCode({
      scanType: ['qrCode', 'barCode'],
      success: function(res) {
        that.handleScanResult(res.result)
      },
      fail: function(err) {
        that.setData({ scanning: false })
        if (err.errMsg !== 'scanCode:fail cancel') {
          wx.showToast({ title: '扫码失败', icon: 'none' })
        }
      },
      complete: function() {
        that.setData({ scanning: false })
      }
    })
  },

  handleScanResult: function(code) {
    var that = this
    this.setData({ loading: true })
    
    equipmentApi.getEquipmentByCode(code).then(function(equipment) {
      if (equipment) {
        that.saveScanHistory(equipment)
        wx.navigateTo({ url: '/pages/equipment/detail?id=' + equipment.id })
      } else {
        wx.showModal({
          title: '未找到设备',
          content: '编码 ' + code + ' 未匹配到任何设备',
          showCancel: false
        })
      }
      that.setData({ loading: false })
    }).catch(function(error) {
      console.error('查询设备失败:', error)
      wx.showToast({ title: '查询失败', icon: 'none' })
      that.setData({ loading: false })
    })
  },

  saveScanHistory: function(equipment) {
    try {
      var history = wx.getStorageSync('scanHistory') || []
      history = history.filter(function(item) { return item.id !== equipment.id })
      history.unshift({
        id: equipment.id,
        name: equipment.name,
        code: equipment.equipmentCode,
        location: equipment.location,
        scannedAt: new Date().toISOString()
      })
      history = history.slice(0, 20)
      wx.setStorageSync('scanHistory', history)
      this.setData({ scanHistory: history.slice(0, 10) })
    } catch (error) {
      console.error('保存历史失败:', error)
    }
  },

  onHistoryTap: function(e) {
    var id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/equipment/detail?id=' + id })
  },

  onManualInputTap: function() {
    wx.navigateTo({ url: '/pages/equipment/search' })
  },

  onClearHistoryTap: function() {
    var that = this
    wx.showModal({
      title: '确认清空？',
      content: '确定要清空扫描历史吗？',
      success: function(res) {
        if (res.confirm) {
          wx.removeStorageSync('scanHistory')
          that.setData({ scanHistory: [] })
        }
      }
    })
  }
})
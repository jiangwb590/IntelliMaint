// pages/report/list.js - 效能报表
var dashboardApi = require('../../api/dashboard')

Page({
  data: {
    activePeriod: 'month',
    rankMode: 'top',
    exportShow: false,
    monthlyOee: [],
    workshops: [],
    rankDevices: [],
    topDevices: [],
    bottomDevices: [],
    faultDist: []
  },

  onLoad: function() { this.loadData() },

  loadData: function() {
    var that = this
    // 使用 /mobile/report/efficiency 接口
    var api = require('../../utils/api')
    api.get('/mobile/report/efficiency').then(function(data) {
      if (!data) {
        wx.showToast({ title: '暂无数据', icon: 'none' })
        return
      }
      that.applyData(data)
    }).catch(function() {
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  applyData: function(data) {
    this.setData({
      monthlyOee: data.monthlyOee || [],
      workshops: data.workshops || [],
      topDevices: data.topDevices || [],
      bottomDevices: data.bottomDevices || [],
      rankDevices: data.topDevices || [],
      faultDist: data.faultDist || [],
      rankMode: 'top'
    })
  },

  setPeriod: function(e) {
    this.setData({ activePeriod: e.currentTarget.dataset.p })
    this.loadData()
  },

  setRank: function(e) {
    var mode = e.currentTarget.dataset.m
    if (mode === 'bottom') {
      this.setData({
        rankMode: 'bottom',
        rankDevices: this.data.bottomDevices
      })
    } else {
      this.setData({
        rankMode: 'top',
        rankDevices: this.data.topDevices
      })
    }
  },

  showExport: function() { this.setData({ exportShow: true }) },
  closeExport: function() { this.setData({ exportShow: false }) },
  exportExcel: function() { wx.showToast({ title: 'Excel导出中...', icon: 'none' }); this.closeExport() },
  exportPDF: function() { wx.showToast({ title: 'PDF导出中...', icon: 'none' }); this.closeExport() },
  exportShare: function() { wx.showToast({ title: '分享功能', icon: 'none' }); this.closeExport() }
})

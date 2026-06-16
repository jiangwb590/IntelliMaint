// pages/data-overview/index.js - 数据概览
var dashboardApi = require('../../api/dashboard')

Page({
  data: {
    dateStr: '',
    chartPeriod: '7d',
    oee: 0, oeeChange: 0,
    onlineRate: 0, onlineCount: 0, totalDevices: 0,
    mtbf: 0, mtbfChange: 0,
    mttr: 0, mttrChange: 0,
    unplannedDowntime: 0, downtimeChange: 0,
    aiInterceptions: 0, aiAccuracy: 0,
    oeeData: [],
    zoneOee: [],
    workOrderStats: null,
    devices: [],
    aiBenefits: null
  },

  onLoad: function() {
    var d = new Date()
    this.setData({ dateStr: (d.getMonth() + 1) + '月' + d.getDate() + '日' })
    this.loadData()
  },

  loadData: function() {
    var that = this
    dashboardApi.getDashboardData().then(function(data) {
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
    var oeeData = (data.oeeTrend || []).map(function(p, i) {
      return { x: Math.round(i / Math.max(data.oeeTrend.length - 1, 1) * 90), y: p.value }
    })
    this.setData({
      oee: data.oee || 0,
      oeeChange: data.oeeChange || 0,
      onlineRate: data.onlineRate || 0,
      onlineCount: data.onlineCount || 0,
      totalDevices: data.totalDevices || 0,
      mtbf: data.mtbf || 0,
      mtbfChange: data.mtbfChange || 0,
      mttr: data.mttr || 0,
      mttrChange: data.mttrChange || 0,
      unplannedDowntime: data.unplannedDowntime || 0,
      downtimeChange: data.downtimeChange || 0,
      aiInterceptions: data.aiInterceptions || 0,
      aiAccuracy: data.aiAccuracy || 0,
      oeeData: oeeData,
      zoneOee: data.zoneOeeList || [],
      workOrderStats: data.workOrderStats || null,
      devices: (data.keyDevices || []).map(function(d) {
        return {
          id: d.id, name: d.name,
          dotColor: d.dotColor, statusText: d.statusText,
          oee: Math.round(d.oee)
        }
      }),
      aiBenefits: data.aiBenefits || null
    })
  },

  setPeriod: function(e) { this.setData({ chartPeriod: e.currentTarget.dataset.p }) },
  refreshData: function() {
    var that = this
    dashboardApi.getDashboardData().then(function(data) {
      if (data) that.applyData(data)
      wx.showToast({ title: '数据已刷新', icon: 'success' })
    }).catch(function() {
      wx.showToast({ title: '刷新失败，使用缓存', icon: 'none' })
    })
  },
  goEquip: function(e) { wx.navigateTo({ url: '/pages/equipment/search?id=' + e.currentTarget.dataset.id }) }
})

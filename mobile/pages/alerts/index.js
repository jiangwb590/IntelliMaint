// pages/alerts/index.js - 告警中心
var alertsApi = require('../../api/alerts')

Page({
  data: {
    activeFilter: 'all',
    alerts: [],
    filteredAlerts: []
  },

  onLoad: function() { this.loadData() },

  loadData: function() {
    var that = this
    alertsApi.getAlerts('all').then(function(data) {
      if (!data || data.length === 0) {
        that.setData({ alerts: [], filteredAlerts: [], activeFilter: 'all' })
        return
      }
      that.setData({
        alerts: data,
        filteredAlerts: data,
        activeFilter: 'all'
      })
    }).catch(function() {
      wx.showToast({ title: '加载失败', icon: 'none' })
      that.setData({ alerts: [], filteredAlerts: [] })
    })
  },

  setFilter: function(e) {
    var f = e.currentTarget.dataset.f
    this.setData({ activeFilter: f })
    if (f === 'all') {
      this.setData({ filteredAlerts: this.data.alerts })
    } else {
      this.setData({ filteredAlerts: this.data.alerts.filter(function(a) { return a.level === f }) })
    }
  },

  onAlertAction: function(e) {
    var id = e.currentTarget.dataset.id
    var act = e.currentTarget.dataset.act
    // 如果有faultCaseId，跳转到工单详情
    var alert = this.data.alerts.find(function(a) { return a.id === id })
    if (alert && alert.faultCaseId) {
      wx.navigateTo({ url: '/pages/workorder/detail?id=' + alert.faultCaseId })
    } else {
      wx.showToast({ title: act + ' - ' + id, icon: 'none' })
    }
  },

  onAlertDetail: function(e) {
    var id = e.currentTarget.dataset.id
    var alert = this.data.alerts.find(function(a) { return a.id === id })
    if (alert && alert.equipmentId) {
      wx.navigateTo({ url: '/pages/equipment/search?id=' + alert.equipmentId })
    } else {
      wx.navigateTo({ url: '/pages/equipment/search?id=' + id })
    }
  }
})

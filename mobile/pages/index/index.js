// pages/index/index.js - 首页(根据用户角色展示对应视图)
var workorderApi = require('../../api/workorder')
var userApi = require('../../api/user')

Page({
  data: {
    userRole: '', // owner/admin -> manager, engineer -> engineer, worker -> worker
    greeting: '',
    dateStr: '',
    alertDismissed: false,
    userName: '',
    pendingCount: 0,
    alertInfo: null,
    zoneOee: []
  },

  onLoad: function() {
    var app = getApp()
    if (!app || !app.globalData.isLoggedIn) {
      wx.reLaunch({ url: '/pages/login/login' }); return
    }
    this.setGreeting()
    this.setDateStr()
    if (app.globalData.userInfo) {
      var info = app.globalData.userInfo
      this.setData({
        userName: info.name || info.username || '',
        userRole: this.resolveRole(info.role)
      })
    }
  },

  onShow: function() {
    this.loadPendingCount()
    this.loadUserStats()
    this.loadAlertInfo()
  },

  /**
   * 将系统角色映射为首页视图类型
   * owner/admin -> manager(管理者)
   * engineer -> engineer(工程师)
   * worker -> worker(维修工)
   * member/其他 -> engineer(默认工程师视图)
   */
  resolveRole: function(role) {
    if (!role) return 'engineer'
    switch (role.toLowerCase()) {
      case 'owner':
      case 'admin':
        return 'manager'
      case 'engineer':
        return 'engineer'
      case 'worker':
        return 'worker'
      default:
        return 'engineer'
    }
  },

  setGreeting: function() {
    var hour = new Date().getHours()
    this.setData({ greeting: hour < 6 ? '夜深了' : hour < 12 ? '早上好' : hour < 18 ? '下午好' : '晚上好' })
  },

  setDateStr: function() {
    var d = new Date()
    this.setData({ dateStr: (d.getMonth() + 1) + '月' + d.getDate() + '日' })
  },

  loadPendingCount: function() {
    var that = this
    workorderApi.getPendingCount().then(function(count) {
      that.setData({ pendingCount: count || 0 })
    }).catch(function() {})
  },

  loadUserStats: function() {
    var that = this
    userApi.getUserStats().then(function(stats) {
      if (stats) {
        // 更新首页KPI
      }
    }).catch(function() {})
  },

  loadAlertInfo: function() {
    var that = this
    workorderApi.getMyWorkOrders('pending').then(function(list) {
      if (list && list.length > 0) {
        that.setData({
          alertInfo: {
            id: list[0].id,
            title: list[0].title,
            equipment: list[0].equipmentName
          }
        })
      }
    }).catch(function() {})
  },

  dismissAlert: function() { this.setData({ alertDismissed: true }) },

  onAlertTap: function() {
    if (this.data.alertInfo) {
      wx.navigateTo({ url: '/pages/workorder/detail?id=' + this.data.alertInfo.id })
    } else {
      wx.switchTab({ url: '/pages/workorder/list' })
    }
  },

  goDataOverview: function() { wx.navigateTo({ url: '/pages/data-overview/index' }) },
  goReports: function() { wx.navigateTo({ url: '/pages/report/list' }) },
  goWorkOrderApproval: function() { wx.switchTab({ url: '/pages/workorder/list' }) },
  goAlerts: function() { wx.navigateTo({ url: '/pages/alerts/index' }) },
  goWorkOrders: function() { wx.switchTab({ url: '/pages/workorder/list' }) },
  goInspections: function() { wx.switchTab({ url: '/pages/inspection/list' }) },
  goEquipment: function() { wx.navigateTo({ url: '/pages/equipment/search' }) },
  goAI: function() { wx.switchTab({ url: '/pages/ai-assistant/chat' }) },
  goScan: function() { wx.navigateTo({ url: '/pages/scan/scan' }) },
  goWorkOrderDetail: function(e) {
    wx.navigateTo({ url: '/pages/workorder/detail?id=' + (e.currentTarget.dataset.id || '') })
  }
})

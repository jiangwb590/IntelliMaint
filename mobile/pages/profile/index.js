// pages/profile/index.js
var userApi = require('../../api/user')
var messageApi = require('../../api/message')

Page({
  data: {
    userInfo: null,
    userName: '技师',
    userRole: '维修组',
    avatarText: '技',
    stats: {
      completed: 0,
      processing: 0,
      rating: 0,
      firstFixRate: 0
    },
    unreadCount: 0,
    unreadBadge: '',
    menuItems: [
      { icon: '📊', color: '#ede9fe', title: '工作统计', path: '/pages/profile/stats' },
      { icon: '📋', color: '#dbeafe', title: '工单历史', path: '/pages/profile/history' },
      { icon: '⭐', color: '#d1fae5', title: '我的收藏', path: '/pages/profile/favorites' },
      { icon: '⚙️', color: '#fef3c7', title: '设置', path: '/pages/profile/settings' },
      { icon: '💬', color: '#f0f9ff', title: '帮助与反馈', path: '/pages/profile/help' },
      { icon: '📱', color: '#f3f4f6', title: '关于我们', path: '/pages/profile/about' }
    ],
    loading: false
  },

  // 更新显示数据
  updateDisplayData: function() {
    var user = this.data.userInfo
    var unreadCount = this.data.unreadCount
    
    this.setData({
      userName: user && user.name || '技师',
      userRole: (user && user.department || '维修组') + (user && user.title ? ' · ' + user.title : ''),
      avatarText: user && user.name ? user.name[0] : '技',
      unreadBadge: unreadCount > 99 ? '99+' : String(unreadCount)
    })
  },

  onLoad: function() {
    this.loadAll()
  },

  onShow: function() {
    this.loadUnreadCount()
  },

  onPullDownRefresh: function() {
    var that = this
    this.loadAll().then(function() {
      wx.stopPullDownRefresh()
    })
  },

  loadAll: function() {
    var that = this
    
    // 使用 Promise.all，即使出错也确保页面正常显示
    return Promise.all([
      this.loadUserInfo().catch(function() { return null }),
      this.loadStats().catch(function() { return null }),
      this.loadUnreadCount().catch(function() { return null })
    ]).then(function() {
      // 确保至少有基本用户信息
      if (!that.data.userInfo) {
        var user = wx.getStorageSync('userInfo')
        if (user) {
          that.setData({ userInfo: user })
        } else {
          // 默认用户信息
          that.setData({ 
            userInfo: { name: '技师', department: '维修组', title: '技师' } 
          })
        }
      }
      // 更新显示数据
      that.updateDisplayData()
    }).catch(function() {
      // 即使出错也更新显示
      that.updateDisplayData()
    })
  },

  loadUserInfo: function() {
    var that = this
    return new Promise(function(resolve) {
      userApi.getUserInfo().then(function(user) {
        that.setData({ userInfo: user })
        var app = getApp()
        if (app && app.globalData) {
          app.globalData.userInfo = user
        }
        resolve()
      }).catch(function() {
        // 使用本地存储的用户信息
        var user = wx.getStorageSync('userInfo')
        if (user) {
          that.setData({ userInfo: user })
        }
        resolve()
      })
    })
  },

  loadStats: function() {
    var that = this
    return new Promise(function(resolve) {
      userApi.getUserStats().then(function(stats) {
        that.setData({ stats: stats || that.data.stats })
        resolve()
      }).catch(function() {
        // 使用默认数据
        that.setData({ 
          stats: { completed: 0, processing: 0, rating: 0, firstFixRate: 0 } 
        })
        resolve()
      })
    })
  },

  loadUnreadCount: function() {
    var that = this
    return new Promise(function(resolve) {
      messageApi.getMessageList({ unreadOnly: true }).then(function(messages) {
        that.setData({ unreadCount: messages ? messages.length : 0 })
        resolve()
      }).catch(function() {
        resolve()
      })
    })
  },

  // ==================== 菜单操作 ====================
  
  onMenuTap: function(e) {
    var path = e.currentTarget.dataset.path
    
    if (path === '/pages/profile/stats') {
      this.showStatsModal()
    } else if (path === '/pages/profile/history') {
      wx.navigateTo({ url: '/pages/profile/history/history' })
    } else if (path === '/pages/profile/favorites') {
      wx.navigateTo({ url: '/pages/profile/favorites/favorites' })
    } else if (path === '/pages/profile/settings') {
      wx.navigateTo({ url: '/pages/profile/settings/settings' })
    } else if (path === '/pages/profile/help') {
      wx.navigateTo({ url: '/pages/profile/help/help' })
    } else if (path === '/pages/profile/about') {
      this.showAboutModal()
    }
  },

  showStatsModal: function() {
    var stats = this.data.stats
    wx.showModal({
      title: '工作统计',
      content: '已完成工单：' + stats.completed + ' 个\n' +
               '处理中工单：' + stats.processing + ' 个\n' +
               '平均评分：' + stats.rating + ' 分\n' +
               '一次修复率：' + stats.firstFixRate + '%',
      showCancel: false,
      confirmText: '关闭'
    })
  },

  showAboutModal: function() {
    wx.showModal({
      title: '智维通',
      content: '版本：1.0.0\n\n智能设备运维管理平台\n提供设备管理、故障诊断、预测维护等一站式解决方案',
      showCancel: false,
      confirmText: '关闭'
    })
  },

  // ==================== 消息入口 ====================
  
  onMessageTap: function() {
    wx.navigateTo({ url: '/pages/message/list' })
  },

  // ==================== 退出登录 ====================
  
  onLogoutTap: function() {
    wx.showModal({
      title: '确认退出',
      content: '确定要退出登录吗？',
      success: function(res) {
        if (res.confirm) {
          // 清除本地存储
          wx.removeStorageSync('token')
          wx.removeStorageSync('userInfo')
          wx.removeStorageSync('workspaceId')
          
          // 跳转登录页
          wx.reLaunch({ url: '/pages/login/login' })
        }
      }
    })
  },

  // ==================== 联系客服 ====================
  
  onContactTap: function() {
    wx.showModal({
      title: '联系客服',
      content: '工作时间：周一至周五 9:00-18:00',
      showCancel: false,
      confirmText: '关闭'
    })
  }
})

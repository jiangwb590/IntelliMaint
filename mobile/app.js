// app.js
var offline = require('./utils/offline')

App({
  onLaunch() {
    // 检查登录状态
    this.checkLoginStatus()
    
    // 获取系统信息
    var systemInfo = wx.getSystemInfoSync()
    this.globalData.systemInfo = systemInfo
    this.globalData.statusBarHeight = systemInfo.statusBarHeight
    this.globalData.screenHeight = systemInfo.screenHeight
    
    // 初始化网络状态监听
    this.initNetworkMonitor()
    
    // 如果未登录，跳转到登录页
    if (!this.globalData.isLoggedIn) {
      wx.reLaunch({ url: '/pages/login/login' })
    }
  },

  initNetworkMonitor: function() {
    var that = this
    // 检查初始网络状态
    offline.checkNetwork().then(function(isConnected) {
      that.globalData.isOnline = isConnected
      if (!isConnected) {
        wx.showToast({
          title: '当前离线，部分数据来自缓存',
          icon: 'none',
          duration: 2000
        })
      }
    })
    
    // 监听网络变化
    offline.onNetworkChange(function(isConnected) {
      that.globalData.isOnline = isConnected
      if (isConnected) {
        wx.showToast({
          title: '网络已恢复',
          icon: 'success'
        })
        // 网络恢复时可以同步数据
      } else {
        wx.showToast({
          title: '网络已断开',
          icon: 'none'
        })
      }
    })
  },

  checkLoginStatus: function() {
    var token = wx.getStorageSync('token')
    var userInfo = wx.getStorageSync('userInfo')
    
    if (token && userInfo) {
      this.globalData.isLoggedIn = true
      this.globalData.token = token
      this.globalData.userInfo = userInfo
      this.globalData.workspaceId = userInfo.workspaceId
    } else {
      this.globalData.isLoggedIn = false
    }
  },

  // 登录方法
  login: function(userInfo, token) {
    this.globalData.isLoggedIn = true
    this.globalData.userInfo = userInfo
    this.globalData.token = token
    this.globalData.workspaceId = userInfo.workspaceId
    
    wx.setStorageSync('token', token)
    wx.setStorageSync('userInfo', userInfo)
  },

  // 登出方法
  logout: function() {
    this.globalData.isLoggedIn = false
    this.globalData.userInfo = null
    this.globalData.token = null
    this.globalData.workspaceId = null
    
    wx.removeStorageSync('token')
    wx.removeStorageSync('userInfo')
    
    // 清除离线缓存
    offline.clearAllCache()
  },

  globalData: {
    isLoggedIn: false,
    userInfo: null,
    token: null,
    workspaceId: null,
    systemInfo: null,
    statusBarHeight: 0,
    screenHeight: 0,
    isOnline: true,
    // API基础地址
    baseUrl: 'http://localhost:8080/api/v1'
  }
})

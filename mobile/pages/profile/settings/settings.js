// pages/profile/settings/settings.js

Page({
  data: {
    settings: {
      pushEnabled: true,
      soundEnabled: true,
      vibrationEnabled: true,
      autoUpdate: true
    }
  },

  onLoad: function() {
    this.loadSettings()
  },

  loadSettings: function() {
    var settings = wx.getStorageSync('appSettings')
    if (settings) {
      this.setData({ settings: settings })
    }
  },

  saveSettings: function() {
    wx.setStorageSync('appSettings', this.data.settings)
  },

  onSwitchChange: function(e) {
    var key = e.currentTarget.dataset.key
    var value = e.detail.value
    
    this.setData({
      ['settings.' + key]: value
    })
    
    this.saveSettings()
    
    // 应用设置
    if (key === 'pushEnabled') {
      if (value) {
        wx.requestSubscribeMessage({
          tmplIds: ['template_id_1', 'template_id_2'],
          success: function() {
            console.log('订阅消息成功')
          }
        })
      }
    }
  },

  onClearCacheTap: function() {
    var that = this
    wx.showModal({
      title: '清除缓存',
      content: '确定要清除本地缓存吗？这将清除临时文件和搜索历史。',
      success: function(res) {
        if (res.confirm) {
          wx.clearStorage({
            success: function() {
              that.loadSettings()
              wx.showToast({ title: '清除成功', icon: 'success' })
            }
          })
        }
      }
    })
  },

  onAboutTap: function() {
    wx.showModal({
      title: '关于智维通',
      content: '版本：1.0.0\n\n智能设备运维管理平台\n提供设备管理、故障诊断、预测维护等一站式解决方案\n\n© 2024 智维通团队',
      showCancel: false
    })
  },

  onFeedbackTap: function() {
    wx.navigateTo({ url: '/pages/profile/help/help?type=feedback' })
  }
})
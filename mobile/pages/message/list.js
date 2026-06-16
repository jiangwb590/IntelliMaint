// pages/message/list.js
var messageApi = require('../../api/message')

// 后端 notificationType 到页面分类的映射
var TYPE_TO_CATEGORY = {
  'TASK_CREATED': 'dispatch',
  'TASK_DUE_SOON': 'dispatch',
  'TASK_OVERDUE': 'alert',
  'TASK_ESCALATION': 'alert'
}

// 后端 level 到页面分类的补充映射
var LEVEL_TO_CATEGORY = {
  'CRITICAL': 'alert',
  'WARNING': 'alert',
  'INFO': 'system'
}

function getCategory(notificationType, level) {
  return TYPE_TO_CATEGORY[notificationType] || LEVEL_TO_CATEGORY[level] || 'system'
}

Page({
  data: {
    messages: [],
    filteredMessages: [],
    loading: false,
    unreadCount: 0,
    activeTab: 'all',
    tabs: [
      { key: 'all', name: '全部', unreadCount: 0 },
      { key: 'alert', name: '告警', unreadCount: 0 },
      { key: 'dispatch', name: '工单', unreadCount: 0 },
      { key: 'system', name: '系统', unreadCount: 0 }
    ],
    showDetailModal: false,
    currentMessage: null
  },

  onLoad: function() {
    this.filterMessages()
    this.loadMessages()
  },

  onShow: function() {
    this.loadMessages()
  },

  onPullDownRefresh: function() {
    var that = this
    this.loadMessages().then(function() {
      wx.stopPullDownRefresh()
    })
  },

  loadMessages: function() {
    var that = this
    this.setData({ loading: true })
    
    return messageApi.getMessageList({ unreadOnly: false }).then(function(messages) {
      var formatted = (messages || []).map(function(msg) {
        var category = getCategory(msg.notificationType, msg.level)
        return {
          id: msg.id,
          title: msg.title,
          content: msg.content,
          readFlag: msg.readFlag,
          category: category,
          level: msg.level,
          notificationType: msg.notificationType,
          taskId: msg.taskId,
          caseId: msg.caseId,
          createdAt: msg.createdAt,
          // 页面展示用字段
          icon: that.getCategoryIcon(category),
          typeText: that.getCategoryText(category),
          timeText: that.formatTime(msg.createdAt)
        }
      })
      
      var unreadCount = formatted.filter(function(m) { return !m.readFlag }).length
      
      that.setData({ 
        messages: formatted, 
        unreadCount: unreadCount,
        loading: false 
      })
      
      that.filterMessages()
    }).catch(function(error) {
      console.error('加载消息失败:', error)
      that.setData({ 
        messages: [],
        filteredMessages: [],
        loading: false 
      })
      that.filterMessages()
    })
  },

  getCategoryIcon: function(category) {
    var icons = {
      'dispatch': '📋',
      'alert': '⚠️',
      'system': '📢'
    }
    return icons[category] || '📨'
  },

  getCategoryText: function(category) {
    var texts = {
      'dispatch': '工单',
      'alert': '告警',
      'system': '系统'
    }
    return texts[category] || '消息'
  },

  formatTime: function(time) {
    if (!time) return ''
    var date = new Date(time)
    var now = new Date()
    var diff = now - date
    
    if (diff < 60000) return '刚刚'
    if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
    if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
    if (diff < 172800000) {
      var minutes = date.getMinutes()
      var minutesStr = minutes < 10 ? '0' + minutes : '' + minutes
      return '昨天 ' + date.getHours() + ':' + minutesStr
    }
    return (date.getMonth() + 1) + '/' + date.getDate()
  },

  // ==================== 分类筛选 ====================
  
  onTabTap: function(e) {
    var tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.filterMessages()
  },

  filterMessages: function() {
    var messages = this.data.messages
    var tab = this.data.activeTab
    
    var filtered = tab === 'all' 
      ? messages 
      : messages.filter(function(m) { return m.category === tab })
    
    // 更新 tabs 数组，添加未读数量
    var tabs = [
      { key: 'all', name: '全部', unreadCount: messages.filter(function(m) { return !m.readFlag }).length },
      { key: 'alert', name: '告警', unreadCount: messages.filter(function(m) { return m.category === 'alert' && !m.readFlag }).length },
      { key: 'dispatch', name: '工单', unreadCount: messages.filter(function(m) { return m.category === 'dispatch' && !m.readFlag }).length },
      { key: 'system', name: '系统', unreadCount: messages.filter(function(m) { return m.category === 'system' && !m.readFlag }).length }
    ]
    
    this.setData({ filteredMessages: filtered, tabs: tabs })
  },

  // ==================== 消息操作 ====================

  onMessageTap: function(e) {
    var id = e.currentTarget.dataset.id
    var message = this.data.messages.find(function(m) { return m.id === id })
    
    if (!message) return
    
    // 标记已读
    if (!message.readFlag) {
      this.markAsRead(id)
    }
    
    // 显示详情弹窗
    this.setData({ 
      showDetailModal: true, 
      currentMessage: message 
    })
  },

  onCloseDetailModal: function() {
    this.setData({ showDetailModal: false, currentMessage: null })
  },

  onDetailActionTap: function() {
    var msg = this.data.currentMessage
    if (!msg) return
    
    this.setData({ showDetailModal: false })
    
    // 跳转到关联的故障案例详情
    if (msg.caseId) {
      wx.navigateTo({ url: '/pages/workorder/detail?id=' + msg.caseId })
    } else if (msg.taskId) {
      wx.navigateTo({ url: '/pages/workorder/detail?id=' + msg.taskId })
    }
  },

  markAsRead: function(id) {
    var that = this
    messageApi.markAsRead(id).then(function() {
      var messages = that.data.messages.map(function(m) { 
        return m.id === id ? Object.assign({}, m, { readFlag: true }) : m
      })
      var unreadCount = messages.filter(function(m) { return !m.readFlag }).length
      that.setData({ messages: messages, unreadCount: unreadCount })
      that.filterMessages()
    }).catch(function(error) {
      console.error('标记已读失败:', error)
    })
  },

  onMarkAllReadTap: function() {
    var that = this
    messageApi.markAllAsRead().then(function() {
      var messages = that.data.messages.map(function(m) { return Object.assign({}, m, { readFlag: true }) })
      that.setData({ messages: messages, unreadCount: 0 })
      that.filterMessages()
      wx.showToast({ title: '已全部标记', icon: 'success' })
    }).catch(function(error) {
      wx.showToast({ title: '操作失败', icon: 'none' })
    })
  },

})

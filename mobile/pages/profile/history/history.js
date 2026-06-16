// pages/profile/history/history.js
var workorderApi = require('../../../api/workorder')

Page({
  data: {
    workOrders: [],
    activeTab: 'completed',
    tabs: [
      { key: 'processing', name: '处理中' },
      { key: 'completed', name: '已完成' }
    ],
    loading: false,
    page: 1,
    hasMore: true
  },

  onLoad: function() {
    this.loadWorkOrders()
  },

  onPullDownRefresh: function() {
    var that = this
    this.setData({ page: 1, hasMore: true })
    this.loadWorkOrders().then(function() {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom: function() {
    if (this.data.hasMore && !this.data.loading) {
      this.loadMore()
    }
  },

  onTabTap: function(e) {
    var tab = e.currentTarget.dataset.tab
    this.setData({ 
      activeTab: tab, 
      page: 1, 
      hasMore: true,
      workOrders: [] 
    })
    this.loadWorkOrders()
  },

  loadWorkOrders: function() {
    var that = this
    this.setData({ loading: true })
    
    var status = this.data.activeTab === 'completed' ? 'CLOSED' : 'IN_PROGRESS'
    
    return workorderApi.getMyWorkOrders(status).then(function(list) {
      var formatted = (list || []).map(function(item) {
        return Object.assign({}, item, {
          timeText: that.formatTime(item.createdAt || item.closedAt),
          statusText: that.getStatusText(item.status)
        })
      })
      
      that.setData({ 
        workOrders: formatted,
        loading: false,
        hasMore: (list || []).length >= 20
      })
    }).catch(function(error) {
      console.error('加载工单失败:', error)
      that.setData({ loading: false })
    })
  },

  loadMore: function() {
    var that = this
    this.setData({ 
      page: this.data.page + 1,
      loading: true 
    })
    
    var status = this.data.activeTab === 'completed' ? 'CLOSED' : 'IN_PROGRESS'
    
    workorderApi.getMyWorkOrders(status, { page: this.data.page }).then(function(list) {
      var formatted = (list || []).map(function(item) {
        return Object.assign({}, item, {
          timeText: that.formatTime(item.createdAt || item.closedAt),
          statusText: that.getStatusText(item.status)
        })
      })
      
      that.setData({
        workOrders: that.data.workOrders.concat(formatted),
        loading: false,
        hasMore: (list || []).length >= 20
      })
    }).catch(function() {
      that.setData({ loading: false })
    })
  },

  formatTime: function(time) {
    if (!time) return ''
    var date = new Date(time)
    var minutes = date.getMinutes()
    var minutesStr = minutes < 10 ? '0' + minutes : '' + minutes
    return (date.getMonth() + 1) + '/' + date.getDate() + ' ' + date.getHours() + ':' + minutesStr
  },

  getStatusText: function(status) {
    var map = {
      'PENDING_DIAGNOSIS': '待诊断',
      'IN_PROGRESS': '处理中',
      'TO_VERIFY': '待验证',
      'CLOSED': '已闭环'
    }
    return map[status] || status
  },

  onWorkOrderTap: function(e) {
    var id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/workorder/detail?id=' + id })
  }
})

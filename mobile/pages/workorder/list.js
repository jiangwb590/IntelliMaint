// pages/workorder/list.js - 工单列表(已联调)
var workorderApi = require('../../api/workorder')

// 后端状态 → 前端展示映射
var STATUS_MAP = {
  'PENDING_DIAGNOSIS': { priority: 'urgent', tagColor: 'red', statusText: '待派单' },
  'IN_PROGRESS': { priority: 'high', tagColor: 'orange', statusText: '处理中' },
  'TO_VERIFY': { priority: 'review', tagColor: 'green', statusText: '待验收' },
  'CLOSED': { priority: 'done', tagColor: 'green', statusText: '已完成' }
}

function formatOrder(raw) {
  var st = STATUS_MAP[raw.status] || { priority: 'normal', tagColor: 'blue', statusText: raw.status }
  var t = raw.createdAt ? raw.createdAt.substring(11, 16) : ''
  var card = {
    id: raw.id,
    orderNo: raw.caseNumber || raw.id,
    title: raw.title,
    equipment: raw.equipmentName || '',
    location: raw.location || '',
    priority: st.priority,
    tagColor: st.tagColor,
    statusText: st.statusText,
    time: t,
    progress: raw.sopProgress || 0,
    assignee: raw.assigneeName || '',
    aiTip: raw.aiDiagnosis || '',
    actionText: '', actionBtn: ''
  }
  // 操作按钮
  if (raw.status === 'PENDING_DIAGNOSIS') {
    card.actionText = '立即接单'; card.actionBtn = 'btn-danger'
  } else if (raw.status === 'TO_VERIFY') {
    card.actionText = '验收'; card.actionBtn = 'btn-success'
  }
  return card
}

Page({
  data: {
    activeTab: 'all',
    searchKey: '',
    counts: { all: 0, pending: 0, processing: 0, review: 0, done: 0 },
    orders: [],
    filteredOrders: [],
    loading: false
  },

  onLoad: function() { this.loadData() },

  onPullDownRefresh: function() {
    this.loadData()
    wx.stopPullDownRefresh()
  },

  onShow: function() { this.loadData() },

  loadData: function() {
    var that = this
    this.setData({ loading: true })
    workorderApi.getFaultCaseList().then(function(list) {
      var orders = (list || []).map(formatOrder)
      that.setData({ orders: orders, loading: false })
      that.computeCounts()
      that.filterOrders()
    }).catch(function() {
      that.setData({ orders: [], loading: false })
      that.computeCounts()
      that.filterOrders()
    })
  },

  computeCounts: function() {
    var orders = this.data.orders
    var c = { all: orders.length, pending: 0, processing: 0, review: 0, done: 0 }
    orders.forEach(function(o) {
      if (o.priority === 'urgent') c.pending++
      else if (o.priority === 'high' || o.priority === 'normal') c.processing++
      else if (o.priority === 'review') c.review++
      else if (o.priority === 'done') c.done++
    })
    this.setData({ counts: c })
  },

  switchTab: function(e) {
    this.setData({ activeTab: e.currentTarget.dataset.tab })
    this.filterOrders()
  },

  onSearch: function(e) {
    this.setData({ searchKey: e.detail.value })
    this.filterOrders()
  },

  filterOrders: function() {
    var tab = this.data.activeTab
    var key = this.data.searchKey.toLowerCase()
    var result = this.data.orders.filter(function(o) {
      var tabMatch = tab === 'all' || o.priority === tab
      var keyMatch = !key || o.title.toLowerCase().indexOf(key) > -1 || o.orderNo.toLowerCase().indexOf(key) > -1 || o.equipment.toLowerCase().indexOf(key) > -1
      return tabMatch && keyMatch
    })
    this.setData({ filteredOrders: result })
  },

  goDetail: function(e) {
    wx.navigateTo({ url: '/pages/workorder/detail?id=' + e.currentTarget.dataset.id })
  },

  onAction: function(e) {
    wx.navigateTo({ url: '/pages/workorder/detail?id=' + e.currentTarget.dataset.id })
  },

  goCreate: function() {
    wx.navigateTo({ url: '/pages/diagnosis/create' })
  }
})

// pages/inspection/list.js - 巡检任务列表(已联调)
var inspectionApi = require('../../api/inspection')

var STATUS_DISPLAY = {
  'PENDING': { status: 'pending', tagColor: 'gray', statusText: '待开始' },
  'IN_PROGRESS': { status: 'progress', tagColor: 'blue', statusText: '进行中' },
  'COMPLETED': { status: 'done', tagColor: 'green', statusText: '已完成' },
  'ABNORMAL': { status: 'anomaly', tagColor: 'orange', statusText: '有异常' }
}

function formatTask(raw) {
  var st = STATUS_DISPLAY[raw.status] || { status: 'pending', tagColor: 'gray', statusText: raw.status }
  var timeRange = ''
  if (raw.status === 'COMPLETED' && raw.completedAt) {
    timeRange = (raw.startedAt || '').substring(11, 16) + '-' + raw.completedAt.substring(11, 16)
  } else if (raw.status === 'IN_PROGRESS') {
    timeRange = '进行中'
  } else if (raw.startedAt) {
    timeRange = raw.startedAt.substring(11, 16) + '开始'
  } else {
    timeRange = '待开始'
  }
  return {
    id: raw.id,
    title: raw.routeName || '巡检任务',
    devices: raw.deviceCount || 0,
    checkpoints: raw.checkpointCount || 0,
    status: st.status,
    tagColor: st.tagColor,
    statusText: st.statusText,
    progress: raw.progress || 0,
    assignee: raw.assigneeName || '',
    timeRange: timeRange,
    alert: raw.abnormalNote || '',
    actionText: raw.status === 'IN_PROGRESS' ? '继续' : (raw.status === 'PENDING' ? '开始巡检' : ''),
    actionBtn: raw.status === 'IN_PROGRESS' ? 'btn-primary' : (raw.status === 'PENDING' ? 'btn-outline' : '')
  }
}

Page({
  data: {
    activeFilter: 'all',
    tasks: [],
    filteredTasks: [],
    loading: false
  },

  onLoad: function() { this.loadData() },

  onShow: function() { this.loadData() },

  loadData: function() {
    var that = this
    this.setData({ loading: true })
    inspectionApi.getMyInspectionTasks().then(function(list) {
      var tasks = (list || []).map(formatTask)
      that.setData({ tasks: tasks, filteredTasks: tasks, loading: false })
    }).catch(function() {
      wx.showToast({ title: '加载失败', icon: 'none' })
      that.setData({ tasks: [], filteredTasks: [], loading: false })
    })
  },

  switchFilter: function(e) {
    var filter = e.currentTarget.dataset.filter
    this.setData({ activeFilter: filter })
    if (filter === 'all') {
      this.setData({ filteredTasks: this.data.tasks })
    } else {
      var map = { 'pending': 'pending', 'progress': 'progress', 'anomaly': 'anomaly' }
      var s = map[filter] || filter
      this.setData({ filteredTasks: this.data.tasks.filter(function(t) { return t.status === s }) })
    }
  },

  goTask: function(e) {
    wx.navigateTo({ url: '/pages/inspection/execute?id=' + e.currentTarget.dataset.id })
  }
})

// pages/compliance/list.js
var complianceApi = require('../../api/compliance')

Page({
  data: {
    activeTab: 'all',
    tabs: [
      { key: 'all', name: '全部' },
      { key: 'IN_PROGRESS', name: '进行中' },
      { key: 'COMPLETED', name: '已完成' },
      { key: 'PLANNED', name: '计划中' }
    ],
    audits: [],
    loading: false,
    selectedAudit: null,
    showDetailModal: false,
    auditAssessments: []
  },

  onLoad: function() {
    this.loadAudits()
  },

  onShow: function() {
    this.loadAudits()
  },

  onPullDownRefresh: function() {
    var that = this
    this.loadAudits().then(function() { wx.stopPullDownRefresh() })
  },

  onTabTap: function(e) {
    var tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.loadAudits(tab === 'all' ? '' : tab)
  },

  loadAudits: function(status) {
    var that = this
    this.setData({ loading: true })
    return complianceApi.getComplianceAudits(status).then(function(list) {
      that.setData({
        audits: (list || []).map(function(a) {
          var totalClauses = a.totalClauses || 0
          var compliantClauses = a.compliantClauses || 0
          var overallScore = a.overallScore || 0
          return {
            id: a.id,
            auditName: a.auditName,
            status: a.status,
            statusText: complianceApi.getAuditStatusLabel(a.status),
            auditorName: a.auditorName || '未指定',
            overallScore: overallScore,
            totalClauses: totalClauses,
            compliantClauses: compliantClauses,
            nonCompliantClauses: a.nonCompliantClauses || 0,
            partialClauses: a.partialClauses || 0,
            notAssessedClauses: a.notAssessedClauses || 0,
            complianceRate: totalClauses > 0
              ? Math.round(compliantClauses / totalClauses * 100) : 0,
            createdAt: that.formatTime(a.createdAt)
          }
        }),
        loading: false
      })
    }).catch(function(error) {
      console.error('加载审计列表失败:', error)
      that.setData({ audits: [], loading: false })
    })
  },

  onAuditTap: function(e) {
    var that = this
    var id = e.currentTarget.dataset.id
    var audit = this.data.audits.find(function(a) { return a.id === id })
    if (!audit) return

    this.setData({ selectedAudit: audit, showDetailModal: true, auditAssessments: [] })

    // 加载审计详情
    complianceApi.getAuditDetail(id).then(function(detail) {
      if (detail && detail.assessments) {
        that.setData({
          auditAssessments: detail.assessments.map(function(a) {
            return {
              id: a.id,
              clauseNumber: a.clauseNumber || '',
              clauseTitle: a.clauseTitle || '',
              result: a.result,
              resultText: complianceApi.getAssessmentResultLabel(a.result),
              resultClass: complianceApi.getAssessmentResultClass(a.result),
              score: a.score !== null && a.score !== undefined ? a.score : '--',
              maxScore: a.maxScore || ''
            }
          })
        })
      }
    }).catch(function(err) {
      console.error('加载审计详情失败:', err)
    })
  },

  onCloseModal: function() {
    this.setData({ showDetailModal: false })
  },

  onStartAuditTap: function() {
    var that = this
    var audit = this.data.selectedAudit
    if (!audit || audit.status !== 'PLANNED') return

    wx.showModal({
      title: '开始审计',
      content: '确认开始审计 "' + audit.auditName + '"？',
      success: function(res) {
        if (res.confirm) {
          wx.showLoading({ title: '启动中...' })
          complianceApi.startAudit(audit.id).then(function() {
            wx.hideLoading()
            wx.showToast({ title: '审计已启动', icon: 'success' })
            that.setData({ showDetailModal: false })
            that.loadAudits()
          }).catch(function(err) {
            wx.hideLoading()
            wx.showToast({ title: '启动失败', icon: 'none' })
            console.error('启动审计失败:', err)
          })
        }
      }
    })
  },

  formatTime: function(time) {
    if (!time) return ''
    var date = new Date(time)
    var y = date.getFullYear()
    var m = date.getMonth() + 1
    var d = date.getDate()
    return y + '/' + (m < 10 ? '0' + m : m) + '/' + (d < 10 ? '0' + d : d)
  }
})

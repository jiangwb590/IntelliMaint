// pages/knowledge/detail/detail.js
var knowledgeApi = require('../../../api/knowledge')

Page({
  data: {
    id: '',
    knowledge: null,
    loading: true
  },

  onLoad: function(options) {
    if (options.id) {
      this.setData({ id: options.id })
      this.loadDetail()
    }
  },

  loadDetail: function() {
    var that = this
    this.setData({ loading: true })
    
    knowledgeApi.getKnowledgeDetail(this.data.id).then(function(knowledge) {
      that.setData({ knowledge: knowledge, loading: false })
    }).catch(function(error) {
      console.error('加载知识详情失败:', error)
      that.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  onFeedbackTap: function(e) {
    var that = this
    var useful = e.currentTarget.dataset.useful
    
    knowledgeApi.feedbackKnowledge(this.data.id, useful).then(function() {
      wx.showToast({ 
        title: useful ? '感谢反馈' : '已记录', 
        icon: 'success' 
      })
    }).catch(function() {
      wx.showToast({ title: '反馈失败', icon: 'none' })
    })
  },

  onShareTap: function() {
    wx.showShareMenu({
      withShareTicket: true,
      menus: ['shareAppMessage', 'shareTimeline']
    })
  },

  onCopyTap: function() {
    var that = this
    if (this.data.knowledge && this.data.knowledge.content) {
      wx.setClipboardData({
        data: that.data.knowledge.content,
        success: function() {
          wx.showToast({ title: '已复制', icon: 'success' })
        }
      })
    }
  }
})
// pages/profile/help/help.js
var userApi = require('../../../api/user')

Page({
  data: {
    type: 'help',
    faqList: [],
    feedback: {
      content: '',
      contact: ''
    },
    expandedIndex: -1,
    servicePhone: ''
  },

  onLoad: function(options) {
    if (options.type === 'feedback') {
      this.setData({ type: 'feedback' })
    }
  },

  onTabTap: function(e) {
    var type = e.currentTarget.dataset.type
    this.setData({ type: type })
  },

  // FAQ 展开/收起
  onFaqTap: function(e) {
    var index = e.currentTarget.dataset.index
    this.setData({
      expandedIndex: this.data.expandedIndex === index ? -1 : index
    })
  },

  // 反馈输入
  onContentInput: function(e) {
    this.setData({ 'feedback.content': e.detail.value })
  },

  onContactInput: function(e) {
    this.setData({ 'feedback.contact': e.detail.value })
  },

  // 提交反馈
  onSubmitTap: function() {
    if (!this.data.feedback.content) {
      wx.showToast({ title: '请输入反馈内容', icon: 'none' })
      return
    }

    var that = this
    wx.showLoading({ title: '提交中...' })

    userApi.submitFeedback(this.data.feedback.content, this.data.feedback.contact).then(function() {
      wx.hideLoading()
      wx.showToast({ title: '感谢反馈', icon: 'success' })
      that.setData({
        'feedback.content': '',
        'feedback.contact': ''
      })
    }).catch(function() {
      wx.hideLoading()
      wx.showToast({ title: '提交失败，请稍后重试', icon: 'none' })
    })
  },

  // 联系客服
  onContactServiceTap: function() {
    if (!this.data.servicePhone) {
      wx.showToast({ title: '暂无客服电话', icon: 'none' })
      return
    }
    wx.makePhoneCall({
      phoneNumber: this.data.servicePhone
    })
  }
})

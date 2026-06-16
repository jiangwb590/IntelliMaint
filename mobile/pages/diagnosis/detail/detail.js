// pages/diagnosis/detail/detail.js
var diagnosisApi = require('../../../api/diagnosis')

Page({
  data: {
    id: '',
    diagnosis: null,
    loading: true,
    rating: 0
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
    
    diagnosisApi.getDiagnosisDetail(this.data.id).then(function(diagnosis) {
      that.setData({ 
        diagnosis: diagnosis, 
        loading: false,
        rating: diagnosis && diagnosis.rating || 0
      })
    }).catch(function(error) {
      console.error('加载诊断详情失败:', error)
      that.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    })
  },

  onRateTap: function(e) {
    var that = this
    var rating = e.currentTarget.dataset.rating
    
    diagnosisApi.rateDiagnosis(this.data.id, rating, '').then(function() {
      that.setData({ rating: rating })
      wx.showToast({ title: '评分成功', icon: 'success' })
    }).catch(function() {
      wx.showToast({ title: '评分失败', icon: 'none' })
    })
  },

  onViewEquipmentTap: function() {
    if (this.data.diagnosis && this.data.diagnosis.equipmentId) {
      wx.navigateTo({ 
        url: '/pages/equipment/detail?id=' + this.data.diagnosis.equipmentId 
      })
    }
  },

  onViewKnowledgeTap: function(e) {
    var id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/knowledge/detail/detail?id=' + id })
  }
})
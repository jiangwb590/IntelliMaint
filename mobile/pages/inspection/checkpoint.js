// pages/inspection/checkpoint.js
var inspectionApi = require('../../api/inspection')

Page({
  data: {
    recordId: '',
    checkpointId: '',
    resultId: '',
    readonly: false,
    checkItems: [],
    checkResults: [],
    photos: [],
    remark: '',
    latitude: null,
    longitude: null,
    geofencePassed: null,
    submitting: false
  },

  onLoad: function(options) {
    this.setData({
      recordId: options.recordId,
      checkpointId: options.checkpointId,
      resultId: options.resultId,
      readonly: options.readonly === 'true'
    })
    this.loadCheckpointDetail()
    this.getCurrentLocation()
  },

  loadCheckpointDetail: function() {
    var that = this
    inspectionApi.getInspectionDetail(this.data.recordId).then(function(detail) {
      var result = (detail.results || []).find(function(r) {
        return r.checkpointId === that.data.checkpointId
      })

      if (result) {
        that.setData({
          checkResults: result.checkResults || [],
          photos: result.photos || [],
          remark: result.remark || '',
          geofencePassed: result.geofencePassed
        })
      }
    }).catch(function(error) {
      console.error('加载检查点详情失败:', error)
    })
  },

  getCurrentLocation: function() {
    var that = this
    wx.getLocation({
      type: 'gcj02',
      success: function(res) {
        that.setData({
          latitude: res.latitude,
          longitude: res.longitude
        })
      },
      fail: function() {
        // 定位失败不影响检查，仅记录
        console.warn('获取定位失败')
      }
    })
  },

  onCheckItemInput: function(e) {
    var index = e.currentTarget.dataset.index
    var value = e.detail.value
    var results = this.data.checkResults.slice()

    if (!results[index]) {
      results[index] = { itemName: '', value: '', isNormal: true }
    }
    results[index].value = value

    this.setData({ checkResults: results })
  },

  onNormalSelect: function(e) {
    var index = e.currentTarget.dataset.index
    var isNormal = e.currentTarget.dataset.normal === 'true'
    var results = this.data.checkResults.slice()

    if (!results[index]) {
      results[index] = { itemName: '', value: '', isNormal: isNormal }
    }
    results[index].isNormal = isNormal

    this.setData({ checkResults: results })
  },

  onChoosePhoto: function() {
    var that = this
    wx.chooseImage({
      count: 3,
      sizeType: ['compressed'],
      success: function(res) {
        that.setData({
          photos: that.data.photos.concat(res.tempFilePaths)
        })
      }
    })
  },

  onRemovePhoto: function(e) {
    var index = e.currentTarget.dataset.index
    var photos = this.data.photos.slice()
    photos.splice(index, 1)
    this.setData({ photos: photos })
  },

  onRemarkInput: function(e) {
    this.setData({ remark: e.detail.value })
  },

  onSubmitCheck: function() {
    var that = this
    if (this.data.submitting) return

    this.setData({ submitting: true })

    var data = {
      checkpointId: this.data.checkpointId,
      checkResults: this.data.checkResults,
      photos: this.data.photos,
      remark: this.data.remark,
      latitude: this.data.latitude,
      longitude: this.data.longitude
    }

    // 判断是否有异常
    var hasAbnormal = this.data.checkResults.some(function(r) {
      return r.isNormal === false
    })

    if (hasAbnormal) {
      this.setData({ submitting: false })
      wx.showModal({
        title: '发现异常',
        content: '检查结果中存在异常项，是否上报异常？',
        confirmText: '上报异常',
        cancelText: '仅记录',
        success: function(res) {
          if (res.confirm) {
            that.reportAbnormal()
          } else {
            that.doCheck(data)
          }
        }
      })
    } else {
      this.doCheck(data)
    }
  },

  doCheck: function(data) {
    var that = this
    inspectionApi.checkCheckpoint(this.data.recordId, data).then(function() {
      that.setData({ submitting: false })
      wx.showToast({ title: '检查完成', icon: 'success' })
      setTimeout(function() {
        wx.navigateBack()
      }, 1500)
    }).catch(function(error) {
      console.error('打卡检查失败:', error)
      that.setData({ submitting: false })
      wx.showToast({ title: '操作失败', icon: 'none' })
    })
  },

  reportAbnormal: function() {
    var that = this
    var data = {
      checkpointId: this.data.checkpointId,
      abnormalDescription: this.data.remark || '巡检发现异常',
      checkResults: this.data.checkResults,
      photos: this.data.photos,
      latitude: this.data.latitude,
      longitude: this.data.longitude,
      priority: 'MEDIUM'
    }

    inspectionApi.reportAbnormal(this.data.recordId, data).then(function() {
      that.setData({ submitting: false })
      wx.showToast({ title: '异常已上报', icon: 'success' })
      setTimeout(function() {
        wx.navigateBack()
      }, 1500)
    }).catch(function(error) {
      console.error('异常上报失败:', error)
      that.setData({ submitting: false })
      wx.showToast({ title: '上报失败', icon: 'none' })
    })
  }
})

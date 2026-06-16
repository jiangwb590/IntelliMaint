// pages/diagnosis/create.js
var diagnosisApi = require('../../api/diagnosis')
var equipmentApi = require('../../api/equipment')
var knowledgeApi = require('../../api/knowledge')

Page({
  data: {
    equipmentId: '',
    equipment: null,
    diagnosisType: 'manual',
    description: '',
    photos: [],
    voicePath: '',
    voiceDuration: 0,
    isRecording: false,
    submitting: false,
    faultTypes: [],
    selectedFaultType: ''
  },

  onLoad: function(options) {
    if (options.equipmentId) {
      this.setData({ equipmentId: options.equipmentId })
      this.loadEquipment()
    }
    if (options.type) {
      this.setData({ diagnosisType: options.type })
    }
    this.loadFaultTypes()
  },

  loadFaultTypes: function() {
    var that = this
    knowledgeApi.getFaultKnowledge({ type: 'categories' }).then(function(results) {
      var types = (results || []).map(function(item) {
        return {
          id: item.id || item.code || item.type || '',
          name: item.name || item.label || '',
          icon: item.icon || ''
        }
      }).filter(function(t) { return t.id !== '' && t.name !== '' })
      that.setData({ faultTypes: types })
    }).catch(function(error) {
      console.error('加载故障类型失败:', error)
      that.setData({ faultTypes: [] })
    })
  },

  loadEquipment: function() {
    var that = this
    equipmentApi.getEquipmentDetail(this.data.equipmentId).then(function(equipment) {
      that.setData({ equipment: equipment })
    }).catch(function(error) {
      console.error('加载设备失败:', error)
    })
  },

  onFaultTypeTap: function(e) {
    var type = e.currentTarget.dataset.type
    this.setData({ 
      selectedFaultType: this.data.selectedFaultType === type ? '' : type 
    })
  },

  onDescriptionInput: function(e) {
    this.setData({ description: e.detail.value })
  },

  onTakePhotoTap: function() {
    var that = this
    wx.chooseMedia({
      count: 3,
      mediaType: ['image'],
      sourceType: ['camera', 'album'],
      success: function(res) {
        var photos = res.tempFiles.map(function(f) { return f.tempFilePath })
        that.setData({ 
          photos: that.data.photos.concat(photos).slice(0, 5)
        })
      }
    })
  },

  onRemovePhotoTap: function(e) {
    var index = e.currentTarget.dataset.index
    var photos = this.data.photos.filter(function(_, i) { return i !== index })
    this.setData({ photos: photos })
  },

  onPreviewPhotoTap: function(e) {
    var url = e.currentTarget.dataset.url
    wx.previewImage({
      current: url,
      urls: this.data.photos
    })
  },

  onStartRecordTap: function() {
    var that = this
    this.setData({ isRecording: true })
    
    wx.startRecord({
      success: function(res) {
        that.setData({
          voicePath: res.tempFilePath,
          voiceDuration: Math.floor(res.duration / 1000),
          isRecording: false
        })
      },
      fail: function() {
        that.setData({ isRecording: false })
        wx.showToast({ title: '录音失败', icon: 'none' })
      }
    })
    
    setTimeout(function() {
      if (that.data.isRecording) {
        wx.stopRecord()
      }
    }, 60000)
  },

  onStopRecordTap: function() {
    wx.stopRecord()
    this.setData({ isRecording: false })
  },

  onPlayVoiceTap: function() {
    if (this.data.voicePath) {
      wx.playVoice({ filePath: this.data.voicePath })
    }
  },

  onRemoveVoiceTap: function() {
    this.setData({ voicePath: '', voiceDuration: 0 })
  },

  onSubmitTap: function() {
    var that = this
    
    if (!this.data.equipmentId) {
      wx.showToast({ title: '请选择设备', icon: 'none' })
      return
    }
    
    if (!this.data.description && !this.data.selectedFaultType) {
      wx.showToast({ title: '请描述故障情况', icon: 'none' })
      return
    }
    
    this.setData({ submitting: true })
    
    // 构建诊断请求
    var faultTypeName = ''
    for (var i = 0; i < this.data.faultTypes.length; i++) {
      if (this.data.faultTypes[i].id === this.data.selectedFaultType) {
        faultTypeName = this.data.faultTypes[i].name
        break
      }
    }
    
    var description = faultTypeName 
      ? '[' + faultTypeName + '] ' + this.data.description 
      : this.data.description
    
    diagnosisApi.createDiagnosis({
      equipmentId: this.data.equipmentId,
      title: description.substring(0, 50),
      description: description,
      faultType: this.data.selectedFaultType
    }).then(function(result) {
      that.setData({ submitting: false })
      
      wx.showModal({
        title: '诊断已创建',
        content: 'AI正在分析中，请稍后查看诊断结果',
        confirmText: '查看结果',
        cancelText: '返回',
        success: function(res) {
          if (res.confirm && result && result.id) {
            wx.redirectTo({ url: '/pages/diagnosis/detail/detail?id=' + result.id })
          } else {
            wx.navigateBack()
          }
        }
      })
    }).catch(function(error) {
      that.setData({ submitting: false })
      wx.showToast({ title: error && error.message || '创建失败', icon: 'none' })
    })
  }
})
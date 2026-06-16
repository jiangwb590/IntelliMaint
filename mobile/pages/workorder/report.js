// pages/workorder/report.js
const { post, upload } = require('../../utils/api')

Page({
  data: {
    type: 'photo', // photo or voice
    form: {
      equipmentCode: '',
      title: '',
      description: '',
      priority: 'medium',
      images: [],
      audioPath: ''
    },
    submitting: false,
    recording: false,
    recordDuration: 0,
    recordTimer: null
  },

  onLoad(options) {
    const { type } = options
    if (type) {
      this.setData({ type })
    }
  },

  // 扫码获取设备编码
  onScanTap() {
    wx.scanCode({
      scanType: ['qrCode', 'barCode'],
      success: (res) => {
        this.setData({
          'form.equipmentCode': res.result
        })
      }
    })
  },

  // 选择图片
  onChooseImageTap() {
    const images = this.data.form.images
    const remain = 9 - images.length
    
    if (remain <= 0) {
      wx.showToast({ title: '最多上传9张图片', icon: 'none' })
      return
    }

    wx.chooseImage({
      count: remain,
      sizeType: ['compressed'],
      sourceType: ['camera', 'album'],
      success: (res) => {
        this.setData({
          'form.images': [...images, ...res.tempFilePaths]
        })
      }
    })
  },

  // 预览图片
  onPreviewImage(e) {
    const { url } = e.currentTarget.dataset
    wx.previewImage({
      current: url,
      urls: this.data.form.images
    })
  },

  // 删除图片
  onDeleteImage(e) {
    const { index } = e.currentTarget.dataset
    const images = this.data.form.images.filter((_, i) => i !== index)
    this.setData({ 'form.images': images })
  },

  // 开始录音
  onStartRecordTap() {
    this.setData({ recording: true, recordDuration: 0 })
    
    this.recordTimer = setInterval(() => {
      this.setData({ recordDuration: this.data.recordDuration + 1 })
    }, 1000)

    wx.startRecord({
      success: (res) => {
        this.setData({ 'form.audioPath': res.tempFilePath })
      },
      fail: () => {
        this.stopRecord()
      }
    })
  },

  // 停止录音
  onStopRecordTap() {
    this.stopRecord()
    wx.stopRecord()
  },

  stopRecord() {
    if (this.recordTimer) {
      clearInterval(this.recordTimer)
      this.recordTimer = null
    }
    this.setData({ recording: false })
  },

  // 播放录音
  onPlayAudioTap() {
    if (this.data.form.audioPath) {
      wx.playVoice({
        filePath: this.data.form.audioPath
      })
    }
  },

  // 提交报修
  async onSubmitTap() {
    const { form, type } = this.data

    // 验证
    if (!form.equipmentCode) {
      wx.showToast({ title: '请输入设备编码', icon: 'none' })
      return
    }
    if (!form.title) {
      wx.showToast({ title: '请输入故障描述', icon: 'none' })
      return
    }

    this.setData({ submitting: true })

    try {
      // 上传图片
      let imageUrls = []
      if (form.images.length > 0) {
        for (const path of form.images) {
          const url = await upload('/upload', path)
          imageUrls.push(url)
        }
      }

      // 上传音频
      let audioUrl = ''
      if (form.audioPath) {
        audioUrl = await upload('/upload', form.audioPath)
      }

      // 提交工单
      await post('/fault-cases', {
        equipmentCode: form.equipmentCode,
        title: form.title,
        description: form.description,
        priority: form.priority,
        images: imageUrls,
        audio: audioUrl,
        reportType: type
      })

      wx.showToast({ title: '提交成功', icon: 'success' })
      
      setTimeout(() => {
        wx.navigateBack()
      }, 1500)
    } catch (error) {
      wx.showToast({ title: '提交失败', icon: 'none' })
    } finally {
      this.setData({ submitting: false })
    }
  }
})

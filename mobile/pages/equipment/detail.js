// pages/equipment/detail.js
const equipmentApi = require('../../api/equipment')
const workorderApi = require('../../api/workorder')
const diagnosisApi = require('../../api/diagnosis')

Page({
  data: {
    equipmentId: '',
    equipment: null,
    health: null,
    prediction: null,
    recentFaults: [],
    sensorData: null,
    loading: false,
    
    // 健康状态映射
    healthStatusMap: {
      'excellent': { text: '优秀', color: 'green' },
      'good': { text: '良好', color: 'blue' },
      'warning': { text: '注意', color: 'orange' },
      'critical': { text: '警告', color: 'red' }
    },
    
    // 风险级别映射
    riskLevelMap: {
      'low': { text: '低风险', color: 'green' },
      'medium': { text: '中风险', color: 'orange' },
      'high': { text: '高风险', color: 'red' },
      'critical': { text: '紧急', color: 'red' }
    }
  },

  onLoad(options) {
    const { id } = options
    if (id) {
      this.setData({ equipmentId: id })
      this.loadDetail()
    }
  },

  onShow() {
    if (this.data.equipmentId && this.data.equipment) {
      this.loadHealthAndPrediction()
    }
  },

  onPullDownRefresh() {
    this.loadDetail().then(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadDetail() {
    this.setData({ loading: true })
    
    try {
      const equipment = await equipmentApi.getEquipmentDetail(this.data.equipmentId)
      
      this.setData({ equipment })
      
      // 并行加载健康度、预测、故障历史
      await this.loadHealthAndPrediction()
      await this.loadRecentFaults()
      
      this.setData({ loading: false })
    } catch (error) {
      console.error('加载设备详情失败:', error)
      this.setData({ loading: false })
      wx.showToast({ title: '加载失败', icon: 'none' })
    }
  },

  async loadHealthAndPrediction() {
    try {
      const [health, prediction] = await Promise.all([
        equipmentApi.getEquipmentHealth(this.data.equipmentId).catch(() => null),
        equipmentApi.getEquipmentPrediction(this.data.equipmentId).catch(() => null)
      ])
      
      // 格式化健康状态
      if (health) {
        const statusInfo = this.data.healthStatusMap[health.status] || { text: '未知', color: 'gray' }
        health.statusText = statusInfo.text
        health.statusColor = statusInfo.color
      }
      
      // 格式化风险级别
      if (prediction) {
        const riskInfo = this.data.riskLevelMap[prediction.riskLevel] || { text: '未知', color: 'gray' }
        prediction.riskText = riskInfo.text
        prediction.riskColor = riskInfo.color
      }
      
      this.setData({ health, prediction })
    } catch (error) {
      console.error('加载健康度失败:', error)
    }
  },

  async loadRecentFaults() {
    try {
      const faults = await equipmentApi.getEquipmentFaults(this.data.equipmentId, { limit: 5 })
      this.setData({ recentFaults: faults || [] })
    } catch (error) {
      console.error('加载故障历史失败:', error)
    }
  },

  // ==================== 操作 ====================

  // 快速报修
  onReportTap() {
    wx.navigateTo({
      url: `/pages/workorder/report?equipmentId=${this.data.equipmentId}&equipmentCode=${this.data.equipment.equipmentCode}&equipmentName=${this.data.equipment.name}`
    })
  },

  // 创建诊断
  onCreateDiagnosisTap() {
    wx.navigateTo({
      url: `/pages/diagnosis/create?equipmentId=${this.data.equipmentId}`
    })
  },

  // 查看故障详情
  onFaultTap(e) {
    const { id } = e.currentTarget.dataset
    wx.navigateTo({ url: `/pages/workorder/detail?id=${id}` })
  },

  // 查看全部故障
  onViewAllFaultsTap() {
    wx.navigateTo({ 
      url: `/pages/equipment/faults?id=${this.data.equipmentId}` 
    })
  },

  // 拍照诊断
  onPhotoDiagnosisTap() {
    const that = this
    wx.chooseMedia({
      count: 1,
      mediaType: ['image'],
      sourceType: ['camera', 'album'],
      success(res) {
        const tempFilePath = res.tempFiles[0].tempFilePath
        that.doPhotoDiagnosis(tempFilePath)
      }
    })
  },

  doPhotoDiagnosis(imagePath) {
    wx.showLoading({ title: 'AI识别中...' })
    
    diagnosisApi.imageDiagnosis(imagePath, this.data.equipmentId).then(result => {
      wx.hideLoading()
      
      if (result && result.diagnosisId) {
        wx.showModal({
          title: '诊断完成',
          content: result.summary || '已生成诊断报告',
          confirmText: '查看详情',
          success(res) {
            if (res.confirm) {
              wx.navigateTo({ url: `/pages/diagnosis/detail?id=${result.diagnosisId}` })
            }
          }
        })
      } else {
        wx.showToast({ title: '识别完成', icon: 'success' })
      }
    }).catch(error => {
      wx.hideLoading()
      wx.showToast({ title: '识别失败', icon: 'none' })
    })
  },

  // 查看预测详情
  onViewPredictionTap() {
    wx.navigateTo({
      url: `/pages/prediction/detail?equipmentId=${this.data.equipmentId}`
    })
  },

  // 查看传感器数据
  onViewSensorTap() {
    wx.navigateTo({
      url: `/pages/equipment/sensor?id=${this.data.equipmentId}`
    })
  },

  // 刷新
  onRefreshTap() {
    this.loadDetail()
  }
})
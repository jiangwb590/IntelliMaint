// pages/factory/map.js
var factoryApi = require('../../api/factory')

Page({
  data: {
    workshops: [],
    selectedWorkshopIndex: 0,
    floors: [],
    selectedFloorIndex: 0,
    markers: [],
    stats: null,
    loading: false,
    floorPlanWidth: 1200,
    floorPlanHeight: 800,
    floorPlanSvg: '',
    showWorkshopPicker: false
  },

  onLoad: function() {
    this.loadOverview()
  },

  onPullDownRefresh: function() {
    var that = this
    this.loadOverview().then(function() {
      wx.stopPullDownRefresh()
    })
  },

  loadOverview: function() {
    var that = this
    this.setData({ loading: true })
    return factoryApi.getFactoryOverview().then(function(data) {
      var workshops = data.workshops || []
      var stats = data.workspaceStats || {}
      that.setData({
        workshops: workshops.map(function(ws) {
          return {
            id: ws.id,
            name: ws.name,
            workshopCode: ws.workshopCode,
            totalEquipment: ws.totalEquipment || 0,
            floors: (ws.floors || []).map(function(f) {
              return {
                id: f.id,
                name: f.name,
                floorNumber: f.floorNumber,
                equipmentCount: f.equipmentCount || 0,
                healthyCount: f.healthyCount || 0,
                warningCount: f.warningCount || 0,
                criticalCount: f.criticalCount || 0
              }
            })
          }
        }),
        stats: stats,
        loading: false
      })
      if (workshops.length > 0 && workshops[0].floors && workshops[0].floors.length > 0) {
        that.setData({ selectedWorkshopIndex: 0, selectedFloorIndex: 0 })
        that.loadFloorView(workshops[0].floors[0].id)
      }
    }).catch(function(err) {
      console.error('加载工厂概览失败:', err)
      that.setData({ loading: false })
    })
  },

  loadFloorView: function(floorId) {
    var that = this
    if (!floorId) return
    this.setData({ loading: true })
    factoryApi.getFloorView(floorId).then(function(data) {
      that.setData({
        floorPlanSvg: data.floorPlanSvg || '',
        floorPlanWidth: data.floorPlanWidth || 1200,
        floorPlanHeight: data.floorPlanHeight || 800,
        stats: data.statistics || that.data.stats,
        markers: (data.equipmentMarkers || []).map(function(m) {
          var healthScore = m.healthScore
          var healthLevel = m.healthLevel || ''
          var status = m.status || 'unknown'
          return {
            id: m.positionId || m.equipmentId,
            equipmentId: m.equipmentId,
            equipmentName: m.equipmentName,
            equipmentCode: m.equipmentCode,
            positionX: m.positionX,
            positionY: m.positionY,
            markerSize: m.markerSize || 28,
            markerType: m.markerType || 'GENERIC',
            zoneLabel: m.zoneLabel || '',
            healthScore: healthScore,
            healthLevel: healthLevel,
            status: status,
            healthColor: that.getHealthColor(healthScore, status),
            healthLabel: that.getHealthLabel(healthScore, healthLevel, status),
            healthBarWidth: healthScore != null ? healthScore : 0
          }
        }),
        loading: false
      })
    }).catch(function(err) {
      console.error('加载楼层视图失败:', err)
      that.setData({ loading: false })
    })
  },

  onWorkshopTap: function(e) {
    var index = e.currentTarget.dataset.index
    var workshop = this.data.workshops[index]
    if (!workshop) return

    if (workshop.floors.length === 0) {
      this.setData({
        selectedWorkshopIndex: index,
        selectedFloorIndex: 0,
        markers: [],
        floorPlanSvg: ''
      })
      return
    }

    this.setData({ selectedWorkshopIndex: index, selectedFloorIndex: 0 })
    this.loadFloorView(workshop.floors[0].id)
  },

  onFloorTap: function(e) {
    var floorIndex = e.currentTarget.dataset.index
    var workshop = this.data.workshops[this.data.selectedWorkshopIndex]
    if (!workshop || !workshop.floors[floorIndex]) return

    this.setData({ selectedFloorIndex: floorIndex })
    this.loadFloorView(workshop.floors[floorIndex].id)
  },

  onMarkerTap: function(e) {
    var id = e.currentTarget.dataset.id
    var that = this
    var marker = this.data.markers.find(function(m) { return m.id === id })
    if (!marker) return

    var scoreText = marker.healthScore != null ? marker.healthScore + '分' : '无数据'
    wx.showModal({
      title: marker.equipmentName,
      content: '编码: ' + (marker.equipmentCode || '-') + '\n健康度: ' + scoreText + ' (' + marker.healthLabel + ')' + '\n等级: ' + (marker.healthLevel || '-') + '\n区域: ' + (marker.zoneLabel || '-'),
      confirmText: '查看详情',
      cancelText: '关闭',
      success: function(res) {
        if (res.confirm) {
          wx.navigateTo({ url: '/pages/equipment/detail?id=' + marker.equipmentId })
        }
      }
    })
  },

  getHealthColor: function(healthScore, status) {
    if (healthScore != null) {
      if (healthScore >= 80) return '#52c41a'
      if (healthScore >= 60) return '#faad14'
      return '#f5222d'
    }
    if (status === 'warning') return '#faad14'
    if (status === 'fault') return '#f5222d'
    return '#8c8c8c'
  },

  getHealthLabel: function(healthScore, healthLevel, status) {
    if (healthScore != null) {
      if (healthScore >= 80) return '健康'
      if (healthScore >= 60) return '关注'
      return '危险'
    }
    if (status === 'warning') return '关注'
    if (status === 'fault') return '危险'
    return '未知'
  }
})

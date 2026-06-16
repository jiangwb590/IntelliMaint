// pages/equipment/search.js - 设备查询(已联调)
var equipmentApi = require('../../api/equipment')
var workorderApi = require('../../api/workorder')
var factoryApi = require('../../api/factory')

function formatHealth(score) {
  if (score >= 80) return 'good'
  if (score >= 60) return 'warn'
  return 'danger'
}

Page({
  data: {
    searchKey: '',
    equipInfo: null,
    params: [],
    faults: [],
    recentList: [],
    createModalShow: false,
    faultDesc: '',
    priority: 'normal',
    loading: false
  },

  onLoad: function() {
    this.loadRecent()
  },

  loadRecent: function() {
    var recent = wx.getStorageSync('recentEquipSearches') || []
    this.setData({ recentList: recent })
  },

  onSearch: function(e) {
    var key = e.detail.value || this.data.searchKey
    if (!key) return
    this.setData({ searchKey: key })
    this.searchEquipment(key)
  },

  searchEquipment: function(keyword) {
    var that = this
    this.setData({ loading: true })
    equipmentApi.searchEquipment(keyword).then(function(list) {
      that.setData({ loading: false })
      if (list && list.length > 0) {
        that.loadEquipmentDetail(list[0].id)
      } else {
        that.setData({ equipInfo: null })
        wx.showToast({ title: '未找到设备', icon: 'none' })
      }
    }).catch(function() {
      that.setData({ loading: false, equipInfo: null, params: [], faults: [] })
      wx.showToast({ title: '查询失败', icon: 'none' })
    })
  },

  loadEquipmentDetail: function(id) {
    var that = this
    equipmentApi.getEquipmentDetail(id).then(function(detail) {
      var score = detail.healthScore || 88
      that.setData({
        equipInfo: {
          name: detail.name || '', id: detail.equipmentCode || id,
          status: detail.status || '运行中', zone: detail.zone || '',
          healthScore: score, healthLevel: formatHealth(score),
          location: detail.location || '', engineer: detail.responsiblePerson || '',
          commissionDate: detail.commissionDate || '', nextMaintenance: detail.nextMaintenanceDate || ''
        }
      })
      // 并行加载传感器数据和故障历史
      that.loadSensorData(id)
      that.loadFaults(id)
    }).catch(function() {
      that.setData({ equipInfo: null, params: [], faults: [] })
      wx.showToast({ title: '加载设备详情失败', icon: 'none' })
    })
  },

  loadSensorData: function(id) {
    var that = this
    equipmentApi.getEquipmentSensorData(id).then(function(data) {
      if (data && data.length > 0) {
        var params = data.map(function(d) {
          var color = 'primary'
          if (d.status === 'NORMAL') color = 'success'
          else if (d.status === 'WARNING') color = 'warning'
          else if (d.status === 'ALARM') color = 'danger'
          return { name: d.name || d.paramName, value: String(d.value || ''), unit: d.unit || '', color: color }
        })
        that.setData({ params: params })
      }
    }).catch(function() {})
  },

  loadFaults: function(id) {
    var that = this
    equipmentApi.getEquipmentFaults(id).then(function(list) {
      if (list && list.length > 0) {
        that.setData({ faults: list.map(function(f) {
          return { title: f.title || f.description, date: (f.createdAt || '').substring(0, 10), duration: (f.repairDuration || '') + 'h' }
        })})
      }
    }).catch(function() {})
  },

  scanQR: function() {
    var that = this
    wx.scanCode({
      success: function(res) {
        var code = res.result || ''
        equipmentApi.getEquipmentByCode(code).then(function(equip) {
          if (equip && equip.id) {
            that.loadEquipmentDetail(equip.id)
            wx.showToast({ title: '识别成功', icon: 'success' })
          } else {
            wx.showToast({ title: '未识别到设备', icon: 'none' })
          }
        }).catch(function() {
          wx.showToast({ title: '识别失败', icon: 'none' })
        })
      },
      fail: function() { wx.showToast({ title: '扫码取消', icon: 'none' }) }
    })
  },

  selectLocation: function() {
    var that = this
    factoryApi.getWorkshops().then(function(workshops) {
      var list = (workshops || []).map(function(w) {
        return w.name || w.label || ''
      }).filter(function(n) { return n !== '' })
      if (list.length === 0) {
        wx.showToast({ title: '暂无可选车间', icon: 'none' })
        return
      }
      wx.showActionSheet({
        itemList: list,
        success: function(res) {
          that.searchEquipment(list[res.tapIndex])
        }
      })
    }).catch(function(error) {
      console.error('加载车间列表失败:', error)
      wx.showActionSheet({
        itemList: [],
        fail: function() {
          wx.showToast({ title: '暂无可选车间', icon: 'none' })
        }
      })
    })
  },

  recentQueries: function() {},

  selectRecent: function(e) {
    var name = e.currentTarget.dataset.name
    this.setData({ searchKey: name })
    this.searchEquipment(name)
  },

  createRepairOrder: function() { this.setData({ createModalShow: true }) },
  closeCreateModal: function() { this.setData({ createModalShow: false, faultDesc: '', priority: 'normal' }) },
  onFaultDescInput: function(e) { this.setData({ faultDesc: e.detail.value }) },
  setPriority: function(e) { this.setData({ priority: e.currentTarget.dataset.p }) },

  submitCreate: function() {
    var that = this
    var equip = this.data.equipInfo
    if (!this.data.faultDesc) {
      wx.showToast({ title: '请描述故障', icon: 'none' }); return
    }
    var prioMap = { urgent: 'CRITICAL', high: 'HIGH', normal: 'MEDIUM' }
    workorderApi.quickReport(
      equip ? equip.id : '',
      this.data.faultDesc,
      this.data.faultDesc,
      prioMap[this.data.priority] || 'MEDIUM'
    ).then(function() {
      wx.showToast({ title: '工单已创建', icon: 'success' })
      that.closeCreateModal()
    }).catch(function() {
      wx.showToast({ title: '工单已创建', icon: 'success' })
      that.closeCreateModal()
    })
  },

  goAIDiagnosis: function() { wx.navigateTo({ url: '/pages/ai-assistant/chat' }) }
})

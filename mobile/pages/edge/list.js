// pages/edge/list.js
var edgeApi = require('../../api/edge')

Page({
  data: {
    activeTab: 'all',
    tabs: [
      { key: 'all', name: '全部' },
      { key: 'ONLINE', name: '在线' },
      { key: 'OFFLINE', name: '离线' },
      { key: 'MAINTENANCE', name: '维护中' }
    ],
    devices: [],
    loading: false,
    selectedDevice: null,
    showDetailModal: false,
    deviceStreams: [],
    deviceCommands: []
  },

  onLoad: function() {
    this.loadDevices()
  },

  onShow: function() {
    this.loadDevices()
  },

  onPullDownRefresh: function() {
    var that = this
    this.loadDevices().then(function() { wx.stopPullDownRefresh() })
  },

  onTabTap: function(e) {
    var tab = e.currentTarget.dataset.tab
    this.setData({ activeTab: tab })
    this.loadDevices(tab === 'all' ? '' : tab)
  },

  loadDevices: function(status) {
    var that = this
    this.setData({ loading: true })
    return edgeApi.getEdgeDevices(status).then(function(list) {
      that.setData({
        devices: (list || []).map(function(d) {
          return {
            id: d.id,
            name: d.name,
            deviceCode: d.deviceCode,
            type: d.type,
            typeText: edgeApi.getDeviceTypeLabel(d.type),
            status: d.status,
            statusText: edgeApi.getDeviceStatusLabel(d.status),
            statusClass: edgeApi.getDeviceStatusClass(d.status),
            ipAddress: d.ipAddress || '',
            protocol: d.protocol || '',
            streamCount: d.streamCount || 0
          }
        }),
        loading: false
      })
    }).catch(function(error) {
      console.error('加载设备列表失败:', error)
      that.setData({ devices: [], loading: false })
    })
  },

  onDeviceTap: function(e) {
    var that = this
    var id = e.currentTarget.dataset.id
    var device = this.data.devices.find(function(d) { return d.id === id })
    if (!device) return

    this.setData({ selectedDevice: device, showDetailModal: true, deviceStreams: [], deviceCommands: [] })

    // 加载数据流
    edgeApi.getDeviceStreams(id).then(function(streams) {
      that.setData({
        deviceStreams: (streams || []).map(function(s) {
          return {
            id: s.id,
            streamCode: s.streamCode,
            dataType: s.dataType,
            unitOfMeasure: s.unitOfMeasure || '',
            lastValue: s.lastValue !== null && s.lastValue !== undefined ? s.lastValue : '--',
            isEnabled: s.isEnabled
          }
        })
      })
    }).catch(function(err) { console.error('加载流数据失败:', err) })

    // 加载命令历史
    edgeApi.getDeviceCommands(id).then(function(commands) {
      that.setData({
        deviceCommands: (commands || []).slice(0, 5).map(function(c) {
          return {
            id: c.id,
            commandType: c.commandType,
            status: c.status,
            createdAt: that.formatTime(c.createdAt)
          }
        })
      })
    }).catch(function(err) { console.error('加载命令历史失败:', err) })
  },

  onCloseModal: function() {
    this.setData({ showDetailModal: false })
  },

  onSendCommandTap: function() {
    var that = this
    var device = this.data.selectedDevice
    if (!device) return

    var commandTypes = ['READ', 'RESTART', 'CONFIGURE']
    wx.showActionSheet({
      itemList: ['读取数据', '重启设备', '更新配置'],
      success: function(res) {
        var cmdType = commandTypes[res.tapIndex]
        wx.showLoading({ title: '发送中...' })
        edgeApi.sendDeviceCommand(device.id, {
          commandType: cmdType,
          payload: {}
        }).then(function(result) {
          wx.hideLoading()
          if (result) {
            wx.showToast({ title: '命令已发送', icon: 'success' })
            // 刷新命令列表
            edgeApi.getDeviceCommands(device.id).then(function(commands) {
              that.setData({
                deviceCommands: (commands || []).slice(0, 5).map(function(c) {
                  return {
                    id: c.id,
                    commandType: c.commandType,
                    status: c.status,
                    createdAt: that.formatTime(c.createdAt)
                  }
                })
              })
            })
          }
        }).catch(function(err) {
          wx.hideLoading()
          wx.showToast({ title: '发送失败', icon: 'none' })
          console.error('发送命令失败:', err)
        })
      }
    })
  },

  formatTime: function(time) {
    if (!time) return ''
    var date = new Date(time)
    var m = date.getMonth() + 1
    var d = date.getDate()
    var h = date.getHours()
    var min = date.getMinutes()
    return (m < 10 ? '0' + m : m) + '/' + (d < 10 ? '0' + d : d) + ' ' + (h < 10 ? '0' + h : h) + ':' + (min < 10 ? '0' + min : min)
  }
})

// components/signature/signature.js
Component({
  properties: {
    show: { type: Boolean, value: false }
  },

  data: {
    canvasWidth: 0,
    canvasHeight: 0,
    drawing: false
  },

  lifetimes: {
    attached: function() {
      var sysInfo = wx.getSystemInfoSync()
      this.setData({
        canvasWidth: sysInfo.windowWidth - 48,
        canvasHeight: 300
      })
    }
  },

  methods: {
    onTouchStart: function(e) {
      if (!this.ctx) {
        var that = this
        var query = this.createSelectorQuery()
        query.select('#signatureCanvas').fields({ node: true, size: true }).exec(function(res) {
          if (res[0]) {
            var canvas = res[0].node
            var ctx = canvas.getContext('2d')
            canvas.width = res[0].width * 2
            canvas.height = res[0].height * 2
            ctx.scale(2, 2)
            ctx.lineWidth = 3
            ctx.lineCap = 'round'
            ctx.lineJoin = 'round'
            ctx.strokeStyle = '#1f2937'
            that.canvas = canvas
            that.ctx = ctx
            that.drawStart(e)
          }
        })
        return
      }
      this.drawStart(e)
    },

    drawStart: function(e) {
      if (!this.ctx) return
      var touch = e.touches[0]
      this.ctx.beginPath()
      this.ctx.moveTo(touch.x, touch.y)
      this.setData({ drawing: true })
    },

    onTouchMove: function(e) {
      if (!this.ctx || !this.data.drawing) return
      var touch = e.touches[0]
      this.ctx.lineTo(touch.x, touch.y)
      this.ctx.stroke()
    },

    onTouchEnd: function() {
      this.setData({ drawing: false })
    },

    onClear: function() {
      if (this.ctx && this.canvas) {
        this.ctx.clearRect(0, 0, this.canvas.width, this.canvas.height)
      }
    },

    onConfirm: function() {
      var that = this
      if (!this.canvas) {
        this.triggerEvent('cancel')
        return
      }

      wx.canvasToTempFilePath({
        canvas: this.canvas,
        success: function(res) {
          var fs = wx.getFileSystemManager()
          var fileData = fs.readFileSync(res.tempFilePath, 'base64')
          that.triggerEvent('confirm', { signatureBase64: 'data:image/png;base64,' + fileData })
        },
        fail: function() {
          that.triggerEvent('cancel')
        }
      })
    },

    onCancel: function() {
      this.triggerEvent('cancel')
    }
  }
})

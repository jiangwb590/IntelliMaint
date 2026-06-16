// pages/ai-assistant/chat.js - AI智能助手（RAG+Chat集成）
var chatApi = require('../../api/chat')

Page({
  data: {
    inputText: '',
    messages: [],
    typing: false,
    scrollTarget: '',
    quickQuestions: [
      '注塑机振动大怎么处理？',
      'CNC刀具磨损判断标准？',
      '液压油压力不足原因',
      '机器人关节异响处理',
      '轴承更换标准步骤'
    ],
    conversationId: null,
    ragContext: ''
  },

  onInput: function(e) {
    this.setData({ inputText: e.detail.value })
  },

  askQuick: function(e) {
    var q = e.currentTarget.dataset.q
    this.setData({ inputText: q })
    this.sendMessage()
  },

  sendMessage: function() {
    var text = this.data.inputText.trim()
    if (!text || this.data.typing) return

    var msgs = this.data.messages
    msgs.push({ role: 'user', content: text })
    this.setData({ messages: msgs, inputText: '', typing: true })
    this.scrollToBottom()

    var that = this
    var conversationId = this.data.conversationId

    // 构建历史消息（最近10条）
    var history = msgs.slice(-10).map(function(m) {
      return { role: m.role === 'ai' ? 'assistant' : 'user', content: m.content }
    })

    // 先尝试RAG知识检索增强
    chatApi.searchKnowledge(text, 3).then(function(knowledge) {
      var ragContext = ''
      if (knowledge && knowledge.length > 0) {
        ragContext = '【知识库检索结果】\n'
        knowledge.forEach(function(k, i) {
          ragContext += (i + 1) + '. ' + (k.title || '') + ': ' + (k.content || '') + '\n'
        })
        ragContext += '\n请基于以上知识库内容回答用户问题。'
      }
      that.callChatApi(text, history, conversationId, ragContext)
    }).catch(function() {
      // RAG检索失败，直接调用Chat
      that.callChatApi(text, history, conversationId, '')
    })
  },

  callChatApi: function(text, history, conversationId, ragContext) {
    var that = this

    var requestData = {
      content: text,
      conversationId: conversationId || undefined,
      history: history.slice(0, -1), // 不包含当前消息
      enableLongTermMemory: true
    }

    // 如果有RAG上下文，注入到系统提示
    if (ragContext) {
      requestData.systemPrompt = '你是设备运维AI助手，专注于制造设备的故障诊断、维修指导和知识问答。' + ragContext
    } else {
      requestData.systemPrompt = '你是设备运维AI助手，专注于制造设备的故障诊断、维修指导和知识问答。请用简洁专业的中文回答，必要时给出具体步骤和参数。'
    }

    chatApi.sendChatMessage(requestData).then(function(resp) {
      var reply = ''
      if (resp && resp.content) {
        reply = resp.content
      }

      // 保存会话ID
      if (resp && resp.conversationId) {
        that.setData({ conversationId: resp.conversationId })
      }

      // 如果后端返回了内容，添加到消息列表
      if (reply) {
        var newMsgs = that.data.messages
        newMsgs.push({ role: 'ai', content: reply })
        that.setData({ messages: newMsgs, typing: false })
        that.scrollToBottom()
      } else {
        // 后端无有效回复，返回提示
        that.fallbackLocalReply(text)
      }
    }).catch(function() {
      // API调用失败，返回提示
      that.fallbackLocalReply(text)
    })
  },

  fallbackLocalReply: function(question) {
    var reply = '抱歉，AI服务暂时不可用，请稍后重试。如需紧急帮助，请联系现场工程师或查阅设备运维手册。'

    var newMsgs = this.data.messages
    newMsgs.push({ role: 'ai', content: reply })
    this.setData({ messages: newMsgs, typing: false })
    this.scrollToBottom()
  },

  scrollToBottom: function() {
    var idx = this.data.messages.length - 1
    this.setData({ scrollTarget: 'msg-' + idx })
  },

  uploadImage: function() { wx.showToast({ title: '上传图片功能', icon: 'none' }) },
  attachFile: function() { wx.showToast({ title: '附件功能', icon: 'none' }) }
})

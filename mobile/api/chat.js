// api/chat.js - AI对话API

var api = require('../utils/api')
var post = api.post
var get = api.get

/**
 * 发送聊天消息（非流式，适合小程序环境）
 */
var sendChatMessage = function(data) {
  return post('/chat/debug', {
    appId: data.appId || undefined,
    conversationId: data.conversationId || undefined,
    content: data.content,
    systemPrompt: data.systemPrompt || undefined,
    history: data.history || undefined,
    enableLongTermMemory: data.enableLongTermMemory !== false
  })
}

/**
 * 获取建议问题
 */
var getSuggestions = function(conversationId, appId) {
  return post('/chat/suggestions', {
    conversationId: conversationId,
    appId: appId
  })
}

/**
 * 搜索知识库（RAG增强用）
 */
var searchKnowledge = function(query, limit) {
  return get('/mobile/knowledge/search', { query: query, limit: limit || 5 })
}

module.exports = {
  sendChatMessage: sendChatMessage,
  getSuggestions: getSuggestions,
  searchKnowledge: searchKnowledge
}

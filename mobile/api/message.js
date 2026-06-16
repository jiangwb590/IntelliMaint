// api/message.js - 消息通知API（对接后端 TaskNotificationController）

var api = require('../utils/api')
var get = api.get
var post = api.post

/**
 * 获取消息列表
 * 后端: GET /task-notifications?unreadOnly=false
 */
var getMessageList = function(params) {
  return get('/task-notifications', params || {})
}

/**
 * 标记消息已读
 * 后端: POST /task-notifications/{id}/read
 */
var markAsRead = function(messageId) {
  return post('/task-notifications/' + messageId + '/read')
}

/**
 * 标记所有消息已读
 * 后端: POST /task-notifications/read-all
 */
var markAllAsRead = function() {
  return post('/task-notifications/read-all')
}

module.exports = {
  getMessageList: getMessageList,
  markAsRead: markAsRead,
  markAllAsRead: markAllAsRead
}

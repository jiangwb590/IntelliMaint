// api/user.js - 用户API

var api = require('../utils/api')
var get = api.get
var post = api.post
var del = api.del

/**
 * 获取用户信息
 */
var getUserInfo = function() {
  return get('/users/me')
}

/**
 * 更新用户信息
 */
var updateUserInfo = function(data) {
  return post('/users/me', data)
}

/**
 * 获取用户统计数据
 */
var getUserStats = function() {
  return get('/users/me/stats')
}

/**
 * 获取我的工单列表
 */
var getMyWorkOrders = function(params) {
  return get('/fault-cases/my', params)
}

/**
 * 获取我的收藏
 */
var getMyFavorites = function(params) {
  return get('/users/me/favorites', params)
}

/**
 * 添加收藏
 */
var addFavorite = function(type, targetId) {
  return post('/users/me/favorites', { type: type, targetId: targetId })
}

/**
 * 移除收藏
 */
var removeFavorite = function(favoriteId) {
  return del('/users/me/favorites/' + favoriteId)
}

/**
 * 修改密码
 */
var changePassword = function(oldPassword, newPassword) {
  return post('/users/me/password', { oldPassword: oldPassword, newPassword: newPassword })
}

/**
 * 提交反馈
 */
var submitFeedback = function(content, contact) {
  return post('/feedback', { content: content, contact: contact })
}

module.exports = {
  getUserInfo: getUserInfo,
  updateUserInfo: updateUserInfo,
  getUserStats: getUserStats,
  getMyWorkOrders: getMyWorkOrders,
  getMyFavorites: getMyFavorites,
  addFavorite: addFavorite,
  removeFavorite: removeFavorite,
  changePassword: changePassword,
  submitFeedback: submitFeedback
}
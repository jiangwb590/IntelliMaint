// utils/api.js - API请求封装

/**
 * 封装请求方法
 */
const request = (options) => {
  return new Promise((resolve, reject) => {
    const { url, method = 'GET', data, header = {} } = options
    
    // 每次请求时动态获取 App 实例，确保拿到最新的 globalData
    const app = getApp()
    
    // 添加认证头
    const token = app.globalData.token
    const workspaceId = app.globalData.workspaceId
    
    if (token) {
      header['Authorization'] = `Bearer ${token}`
    }
    if (workspaceId) {
      header['X-Workspace-Id'] = workspaceId
    }
    
    wx.request({
      url: `${app.globalData.baseUrl}${url}`,
      method,
      data,
      header: {
        'Content-Type': 'application/json',
        ...header
      },
      success(res) {
        if (res.statusCode === 200) {
          // 后端统一响应格式 { code, message, data }
          if (res.data.code === 200) {
            resolve(res.data.data)
          } else {
            reject(new Error(res.data.message || '请求失败'))
          }
        } else if (res.statusCode === 401) {
          // 未授权，跳转登录
          app.logout()
          wx.reLaunch({ url: '/pages/login/login' })
          reject(new Error('请先登录'))
        } else if (res.statusCode === 400) {
          // 参数错误，可能是缺少必要请求头
          if (!token || !workspaceId) {
            // 未登录，跳转登录页
            wx.reLaunch({ url: '/pages/login/login' })
            reject(new Error('请先登录'))
          } else {
            reject(new Error(res.data.message || '请求参数错误'))
          }
        } else {
          reject(new Error(`请求错误: ${res.statusCode}`))
        }
      },
      fail(err) {
        reject(new Error('网络错误'))
      }
    })
  })
}

/**
 * GET请求
 */
const get = (url, params = {}) => {
  // 构建查询字符串
  const queryString = Object.keys(params)
    .filter(key => params[key] !== undefined && params[key] !== null)
    .map(key => `${encodeURIComponent(key)}=${encodeURIComponent(params[key])}`)
    .join('&')
  
  const fullUrl = queryString ? `${url}?${queryString}` : url
  return request({ url: fullUrl, method: 'GET' })
}

/**
 * POST请求
 */
const post = (url, data = {}) => {
  return request({ url, method: 'POST', data })
}

/**
 * PUT请求
 */
const put = (url, data = {}) => {
  return request({ url, method: 'PUT', data })
}

/**
 * DELETE请求
 */
const del = (url) => {
  return request({ url, method: 'DELETE' })
}

/**
 * 上传文件
 */
const upload = (url, filePath, formData = {}) => {
  return new Promise((resolve, reject) => {
    const app = getApp()
    const token = app.globalData.token
    const workspaceId = app.globalData.workspaceId
    
    wx.uploadFile({
      url: `${app.globalData.baseUrl}${url}`,
      filePath,
      name: 'file',
      formData,
      header: {
        'Authorization': `Bearer ${token}`,
        'X-Workspace-Id': workspaceId
      },
      success(res) {
        const data = JSON.parse(res.data)
        if (data.code === 200) {
          resolve(data.data)
        } else {
          reject(new Error(data.message || '上传失败'))
        }
      },
      fail(err) {
        reject(new Error('上传失败'))
      }
    })
  })
}

module.exports = {
  request,
  get,
  post,
  put,
  del,
  upload
}

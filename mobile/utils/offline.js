// utils/offline.js - 离线缓存工具

/**
 * 离线缓存管理器
 * 用于在网络不稳定时缓存关键数据，提供离线访问能力
 */

const CACHE_PREFIX = 'zhiweiton_cache_'
const CACHE_EXPIRY = 24 * 60 * 60 * 1000 // 24小时

/**
 * 设置缓存
 * @param {string} key 缓存键
 * @param {any} data 缓存数据
 * @param {number} expiry 过期时间（毫秒），默认24小时
 */
function setCache(key, data, expiry) {
  try {
    var cacheData = {
      data: data,
      timestamp: Date.now(),
      expiry: expiry || CACHE_EXPIRY
    }
    wx.setStorageSync(CACHE_PREFIX + key, cacheData)
    return true
  } catch (e) {
    console.error('设置缓存失败:', e)
    return false
  }
}

/**
 * 获取缓存
 * @param {string} key 缓存键
 * @returns {any} 缓存数据，过期或不存在返回null
 */
function getCache(key) {
  try {
    var cacheData = wx.getStorageSync(CACHE_PREFIX + key)
    if (!cacheData) {
      return null
    }
    
    // 检查是否过期
    if (Date.now() - cacheData.timestamp > cacheData.expiry) {
      wx.removeStorageSync(CACHE_PREFIX + key)
      return null
    }
    
    return cacheData.data
  } catch (e) {
    console.error('获取缓存失败:', e)
    return null
  }
}

/**
 * 移除缓存
 * @param {string} key 缓存键
 */
function removeCache(key) {
  try {
    wx.removeStorageSync(CACHE_PREFIX + key)
  } catch (e) {
    console.error('移除缓存失败:', e)
  }
}

/**
 * 清除所有缓存
 */
function clearAllCache() {
  try {
    var res = wx.getStorageInfoSync()
    var keys = res.keys || []
    keys.forEach(function(key) {
      if (key.indexOf(CACHE_PREFIX) === 0) {
        wx.removeStorageSync(key)
      }
    })
  } catch (e) {
    console.error('清除缓存失败:', e)
  }
}

/**
 * 离线请求包装器
 * 优先从网络获取，失败时从缓存读取
 * @param {Function} networkRequest 网络请求函数
 * @param {string} cacheKey 缓存键
 * @returns {Promise} 
 */
function offlineRequest(networkRequest, cacheKey) {
  return new Promise(function(resolve, reject) {
    // 先尝试网络请求
    networkRequest()
      .then(function(data) {
        // 网络成功，更新缓存
        setCache(cacheKey, data)
        resolve(data)
      })
      .catch(function(error) {
        console.warn('网络请求失败，尝试从缓存读取:', error)
        
        // 网络失败，尝试从缓存读取
        var cachedData = getCache(cacheKey)
        if (cachedData !== null) {
          console.log('从缓存读取数据:', cacheKey)
          resolve(cachedData)
        } else {
          reject(error)
        }
      })
  })
}

/**
 * 检查网络状态
 * @returns {Promise<boolean>} 
 */
function checkNetwork() {
  return new Promise(function(resolve) {
    wx.getNetworkType({
      success: function(res) {
        resolve(res.networkType !== 'none')
      },
      fail: function() {
        resolve(false)
      }
    })
  })
}

/**
 * 监听网络状态变化
 * @param {Function} callback 回调函数，参数为是否联网
 */
function onNetworkChange(callback) {
  wx.onNetworkStatusChange(function(res) {
    callback(res.isConnected)
  })
}

/**
 * 预缓存关键数据
 * 在网络良好时预先缓存常用数据
 */
function precacheData() {
  // 可以在这里预缓存设备列表、常用工单等
  console.log('预缓存数据...')
}

module.exports = {
  setCache: setCache,
  getCache: getCache,
  removeCache: removeCache,
  clearAllCache: clearAllCache,
  offlineRequest: offlineRequest,
  checkNetwork: checkNetwork,
  onNetworkChange: onNetworkChange,
  precacheData: precacheData
}

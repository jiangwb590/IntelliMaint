// pages/knowledge/search.js
const knowledgeApi = require('../../api/knowledge')

Page({
  data: {
    keyword: '',
    searchResults: [],
    hotKeywords: [],
    recentSearches: [],
    searchType: 'all',  // all, sop, case, manual
    loading: false,
    searched: false
  },

  onLoad() {
    this.loadRecentSearches()
    this.loadHotKeywords()
  },

  loadHotKeywords() {
    var that = this
    knowledgeApi.getHotKnowledge(5).then(function(results) {
      var keywords = (results || []).map(function(item) {
        return item.title || item.name || item.keyword || ''
      }).filter(function(k) { return k !== '' })
      that.setData({ hotKeywords: keywords })
    }).catch(function(error) {
      console.error('加载热门关键词失败:', error)
      that.setData({ hotKeywords: [] })
    })
  },

  onShow() {
    this.loadRecentSearches()
  },

  loadRecentSearches() {
    try {
      const recent = wx.getStorageSync('recentKnowledgeSearch') || []
      this.setData({ recentSearches: recent.slice(0, 5) })
    } catch (e) {
      console.error('加载最近搜索失败:', e)
    }
  },

  saveRecentSearch(keyword) {
    try {
      let recent = wx.getStorageSync('recentKnowledgeSearch') || []
      recent = recent.filter(k => k !== keyword)
      recent.unshift(keyword)
      recent = recent.slice(0, 10)
      wx.setStorageSync('recentKnowledgeSearch', recent)
      this.setData({ recentSearches: recent.slice(0, 5) })
    } catch (e) {
      console.error('保存搜索历史失败:', e)
    }
  },

  onInput(e) {
    this.setData({ keyword: e.detail.value })
  },

  onClear() {
    this.setData({ keyword: '', searchResults: [], searched: false })
  },

  onTypeChange(e) {
    const type = e.currentTarget.dataset.type
    this.setData({ searchType: type })
    if (this.data.searched && this.data.keyword) {
      this.doSearch()
    }
  },

  async onSearch() {
    if (!this.data.keyword.trim()) {
      wx.showToast({ title: '请输入搜索内容', icon: 'none' })
      return
    }
    this.doSearch()
  },

  async doSearch() {
    this.setData({ loading: true, searched: true })
    
    const keyword = this.data.keyword.trim()
    
    try {
      const results = await knowledgeApi.searchKnowledge(keyword, {
        type: this.data.searchType === 'all' ? null : this.data.searchType,
        limit: 20
      })
      
      // 格式化结果
      const formattedResults = (results || []).map(item => ({
        ...item,
        typeText: this.getTypeText(item.sourceType || item.type),
        typeIcon: this.getTypeIcon(item.sourceType || item.type)
      }))
      
      this.setData({
        searchResults: formattedResults,
        loading: false
      })
      
      this.saveRecentSearch(keyword)
    } catch (error) {
      console.error('搜索失败:', error)
      this.setData({ searchResults: [], loading: false })
      wx.showToast({ title: '搜索失败', icon: 'none' })
    }
  },

  getTypeText(type) {
    const map = {
      'sop': 'SOP标准',
      'case_review': '故障案例',
      'manual': '维修手册',
      'fault_knowledge': '故障知识',
      'process': '工艺知识'
    }
    return map[type] || '知识文档'
  },

  getTypeIcon(type) {
    const map = {
      'sop': '📋',
      'case_review': '📦',
      'manual': '📖',
      'fault_knowledge': '⚡',
      'process': '🔧'
    }
    return map[type] || '📄'
  },

  // 快捷搜索
  onKeywordTap(e) {
    const keyword = e.currentTarget.dataset.keyword
    this.setData({ keyword })
    this.doSearch()
  },

  // 查看详情
  onViewDetail(e) {
    const { id } = e.currentTarget.dataset
    wx.navigateTo({ url: `/pages/knowledge/detail?id=${id}` })
  },

  // 知识反馈
  onFeedbackTap(e) {
    const { id, useful } = e.currentTarget.dataset
    
    knowledgeApi.feedbackKnowledge(id, useful).then(() => {
      wx.showToast({ 
        title: useful ? '感谢反馈' : '已记录', 
        icon: 'success' 
      })
    }).catch(() => {
      wx.showToast({ title: '反馈失败', icon: 'none' })
    })
  },

  // 清除搜索历史
  onClearHistoryTap() {
    wx.removeStorageSync('recentKnowledgeSearch')
    this.setData({ recentSearches: [] })
  }
})
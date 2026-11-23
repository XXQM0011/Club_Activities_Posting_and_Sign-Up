const { activityApi } = require('../../utils/request')
const util = require('../../utils/util')

Page({
  data: {
    banners: [],
    categories: [],
    activeCategory: null,
    keyword: '',
    sortBy: 'createTime',
    list: [],
    current: 1,
    size: 10,
    total: 0,
    loading: false,
    hasMore: true,
    latestNotices: [],
  },

  onLoad() {
    this.loadCategories()
    this.loadNotices()
    this.loadList(true)
  },

  onShow() {
    // 从详情页返回时刷新，保证报名状态与人数最新
    if (this.data.list.length > 0) {
      this.loadList(true, true)
    }
  },

  onPullDownRefresh() {
    Promise.all([this.loadList(true), this.loadNotices()]).then(() => {
      wx.stopPullDownRefresh()
    })
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loading) return
    this.loadList(false)
  },

  async loadCategories() {
    try {
      const list = await activityApi.categories()
      this.setData({ categories: list || [] })
    } catch (e) {
      // ignore
    }
  },

  async loadNotices() {
    try {
      const { noticeApi } = require('../../utils/request')
      const list = await noticeApi.latest(4)
      this.setData({
        latestNotices: (list || []).map((n) => ({
          ...n,
          shortTime: util.formatDate(n.publishTime || n.createTime),
        })),
      })
    } catch (e) {
      // ignore
    }
  },

  async loadList(reset = false, silent = false) {
    if (this.data.loading) return
    if (reset) {
      this.setData({ current: 1, hasMore: true })
    }
    if (!silent) this.setData({ loading: true })

    const params = {
      current: reset ? 1 : this.data.current,
      size: this.data.size,
      keyword: this.data.keyword || undefined,
      categoryId: this.data.activeCategory || undefined,
      sortBy: this.data.sortBy,
    }

    try {
      const page = await activityApi.page(params)
      const records = (page.records || []).map((a) => this.decorate(a))
      const list = reset ? records : this.data.list.concat(records)
      const total = page.total || 0
      this.setData({
        list,
        total,
        current: (reset ? 1 : this.data.current) + 1,
        hasMore: list.length < total,
        banners: reset ? this.pickBanners(records) : this.data.banners,
      })
    } catch (e) {
      // ignore
    } finally {
      this.setData({ loading: false })
    }
  },

  decorate(a) {
    return {
      ...a,
      statusText: util.activityStatusText(a.status),
      statusColor: util.activityStatusColor(a.status),
      startText: util.formatDate(a.startTime, true),
      remain: util.remainCount(a),
      percent: a.capacity ? Math.min(100, Math.round((a.enrolledCount / a.capacity) * 100)) : 0,
      summaryText: util.stripHtml(a.summary || '').slice(0, 60),
    }
  },

  pickBanners(records) {
    return records.filter((a) => a.cover).slice(0, 3)
  },

  onCategoryTap(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ activeCategory: this.data.activeCategory === id ? null : id })
    this.loadList(true)
  },

  onSortChange(e) {
    this.setData({ sortBy: e.currentTarget.dataset.sort })
    this.loadList(true)
  },

  onKeywordInput(e) {
    this.setData({ keyword: e.detail.value })
  },

  onSearch() {
    this.loadList(true)
  },

  onClearKeyword() {
    this.setData({ keyword: '' })
    this.loadList(true)
  },

  goDetail(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: `/pages/activity/detail?id=${id}` })
  },

  goNotice(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: `/pages/notice/detail?id=${id}` })
  },

  goMoreNotices() {
    wx.switchTab({ url: '/pages/notice/list' })
  },

  goCheckin() {
    wx.navigateTo({ url: '/pages/checkin/scan' })
  },
})

const { noticeApi, notificationApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

Page({
  data: {
    list: [],
    page: 1,
    size: 10,
    total: 0,
    hasMore: true,
    loading: false,
    type: null,
    unreadTotal: 0,
  },

  onLoad() {
    this.loadList(true)
  },

  onShow() {
    this.loadUnread()
  },

  onPullDownRefresh() {
    Promise.all([this.loadList(true), this.loadUnread()]).then(() => wx.stopPullDownRefresh())
  },

  async loadUnread() {
    if (!app.isLogin()) {
      this.setData({ unreadTotal: 0 })
      return
    }
    try {
      const res = await notificationApi.unreadCount()
      this.setData({ unreadTotal: res.total || 0 })
    } catch (e) {
      // ignore
    }
  },

  goCenter() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/notice/center' })
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) {
      this.loadList(false)
    }
  },

  async loadList(reset = false) {
    if (this.data.loading) return
    this.setData({ loading: true })
    const page = reset ? 1 : this.data.page
    try {
      const res = await noticeApi.page({
        current: page,
        size: this.data.size,
        type: this.data.type || undefined,
      })
      const records = (res.records || []).map((n) => ({
        ...n,
        timeText: util.formatDate(n.publishTime || n.createTime, true),
        summary: util.stripHtml(n.content || '').slice(0, 60),
      }))
      const list = reset ? records : this.data.list.concat(records)
      this.setData({
        list,
        total: res.total || 0,
        page: page + 1,
        hasMore: list.length < (res.total || 0),
      })
    } catch (e) {
      // ignore
    } finally {
      this.setData({ loading: false })
    }
  },

  onTypeTap(e) {
    const type = e.currentTarget.dataset.type
    this.setData({ type: this.data.type === type ? null : type })
    this.loadList(true)
  },

  goDetail(e) {
    wx.navigateTo({ url: `/pages/notice/detail?id=${e.currentTarget.dataset.id}` })
  },
})

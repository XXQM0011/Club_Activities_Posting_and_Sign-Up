const { commentApi } = require('../../utils/request')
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
  },

  onLoad() {
    if (!app.requireLogin()) return
    this.loadList(true)
  },

  onPullDownRefresh() {
    this.loadList(true).then(() => wx.stopPullDownRefresh())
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
      const res = await commentApi.my({ current: page, size: this.data.size })
      const records = (res.records || []).map((c) => ({
        ...c,
        timeText: util.formatDate(c.createTime, true),
        replyTimeText: c.replyTime ? util.formatDate(c.replyTime, true) : '',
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

  goActivity(e) {
    wx.navigateTo({ url: `/pages/activity/detail?id=${e.currentTarget.dataset.id}` })
  },

  async handleDelete(e) {
    const { id } = e.currentTarget.dataset
    const ok = await new Promise((resolve) =>
      wx.showModal({
        title: '删除评价',
        content: '确定删除这条评价吗？',
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!ok) return
    try {
      await commentApi.remove(id)
      wx.showToast({ title: '已删除', icon: 'success' })
      this.loadList(true)
    } catch (err) {
      // ignore
    }
  },
})

const { checkinApi } = require('../../utils/request')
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
      const res = await checkinApi.my({ current: page, size: this.data.size })
      const records = (res.records || []).map((c) => ({
        ...c,
        timeText: util.formatDate(c.checkinTime, true),
        typeText: c.checkinType === 2 ? '人工补签' : '扫码签到',
        typeClass: c.checkinType === 2 ? 'manual' : 'scan',
        dayText: c.checkinTime ? String(c.checkinTime).substring(8, 10) : '--',
        monthText: c.checkinTime ? String(c.checkinTime).substring(5, 7) + '月' : '',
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

  goScan() {
    wx.navigateTo({ url: '/pages/checkin/scan' })
  },
})

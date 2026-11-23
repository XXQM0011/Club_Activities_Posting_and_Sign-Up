const { signupApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

const TABS = [
  { key: null, label: '全部' },
  { key: 0, label: '待审核' },
  { key: 1, label: '已通过' },
  { key: 3, label: '候补中' },
  { key: 2, label: '已取消' },
]

Page({
  data: {
    tabs: TABS,
    status: null,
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

  onShow() {
    if (app.isLogin() && this.data.list.length > 0) {
      this.loadList(true)
    }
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
      const res = await signupApi.my({
        current: page,
        size: this.data.size,
        status: this.data.status === null ? undefined : this.data.status,
      })
      const records = (res.records || []).map((s) => ({
        ...s,
        statusText: util.signupStatusText(s.status),
        statusColor: util.signupStatusColor(s.status),
        startText: util.formatDate(s.activityStartTime, true),
        activityStatusText: util.activityStatusText(s.activityStatus),
        checkinButtonText: util.checkinButtonText(s.checkinMode),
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

  onTabTap(e) {
    const status = e.currentTarget.dataset.status
    this.setData({ status: status === '' || status === undefined ? null : Number(status) })
    this.loadList(true)
  },

  goActivity(e) {
    wx.navigateTo({ url: `/pages/activity/detail?id=${e.currentTarget.dataset.id}` })
  },

  async handleCancel(e) {
    const { id } = e.currentTarget.dataset
    const ok = await new Promise((resolve) =>
      wx.showModal({
        title: '取消报名',
        content: '确定取消该活动的报名吗？',
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!ok) return
    try {
      await signupApi.cancel(id)
      wx.showToast({ title: '已取消', icon: 'success' })
      this.loadList(true)
    } catch (err) {
      // ignore
    }
  },

  goCheckinPage(e) {
    const { activity } = e.currentTarget.dataset
    wx.navigateTo({ url: activity ? `/pages/checkin/scan?id=${activity}` : '/pages/checkin/scan' })
  },
})

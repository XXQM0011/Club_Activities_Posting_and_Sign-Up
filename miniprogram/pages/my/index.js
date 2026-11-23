const { signupApi, checkinApi, commentApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

Page({
  data: {
    userInfo: null,
    stats: { signupCount: 0, checkinCount: 0, commentCount: 0 },
    recentSignups: [],
    loading: true,
  },

  onShow() {
    const userInfo = app.globalData.userInfo || wx.getStorageSync('club_user') || null
    this.setData({ userInfo })
    if (userInfo) {
      this.loadStats()
    } else {
      this.setData({ loading: false })
    }
  },

  onPullDownRefresh() {
    this.loadStats().then(() => wx.stopPullDownRefresh())
  },

  async loadStats() {
    try {
      const [signups, checkins, comments] = await Promise.all([
        signupApi.my({ current: 1, size: 3 }),
        checkinApi.my({ current: 1, size: 1 }),
        commentApi.my({ current: 1, size: 1 }),
      ])
      this.setData({
        stats: {
          signupCount: signups.total || 0,
          checkinCount: checkins.total || 0,
          commentCount: comments.total || 0,
        },
        recentSignups: (signups.records || []).map((s) => ({
          ...s,
          statusText: util.signupStatusText(s.status),
          statusColor: util.signupStatusColor(s.status),
          startText: util.formatDate(s.activityStartTime, true),
        })),
        loading: false,
      })
    } catch (e) {
      this.setData({ loading: false })
    }
  },

  goLogin() {
    wx.navigateTo({ url: '/pages/login/login' })
  },

  goSignups() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/my/signups' })
  },

  goCheckins() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/my/checkins' })
  },

  goComments() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/my/comments' })
  },

  goProfile() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/my/profile' })
  },

  goCheckin() {
    if (!app.requireLogin()) return
    wx.navigateTo({ url: '/pages/checkin/scan' })
  },

  goActivity(e) {
    wx.navigateTo({ url: `/pages/activity/detail?id=${e.currentTarget.dataset.id}` })
  },

  async handleLogout() {
    const ok = await new Promise((resolve) =>
      wx.showModal({
        title: '退出登录',
        content: '确定退出当前账号吗？',
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!ok) return
    app.logout()
    this.setData({ userInfo: null, recentSignups: [], stats: { signupCount: 0, checkinCount: 0, commentCount: 0 } })
    wx.showToast({ title: '已退出', icon: 'success' })
  },
})

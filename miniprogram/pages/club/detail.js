const { clubApi, activityApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

Page({
  data: {
    id: null,
    club: null,
    members: [],
    activities: [],
    loading: true,
    isMember: false,
    memberCount: 0,
  },

  onLoad(options) {
    this.setData({ id: options.id })
    this.loadDetail()
    this.loadActivities()
  },

  onPullDownRefresh() {
    Promise.all([this.loadDetail(), this.loadActivities()]).then(() =>
      wx.stopPullDownRefresh()
    )
  },

  async loadDetail() {
    try {
      const club = await clubApi.detail(this.data.id)
      let members = []
      try {
        members = (await clubApi.members(this.data.id)) || []
      } catch (e) {
        members = []
      }
      const userId = (app.globalData.userInfo || {}).id
      this.setData({
        club,
        members,
        memberCount: members.length,
        isMember: members.some((m) => m.userId === userId),
        loading: false,
      })
    } catch (e) {
      this.setData({ loading: false })
    }
  },

  async loadActivities() {
    try {
      const res = await activityApi.page({ current: 1, size: 5, clubId: this.data.id })
      const activities = (res.records || []).map((a) => ({
        ...a,
        statusText: util.activityStatusText(a.status),
        statusColor: util.activityStatusColor(a.status),
        startText: util.formatDate(a.startTime, true),
        percent: a.capacity ? Math.min(100, Math.round((a.enrolledCount / a.capacity) * 100)) : 0,
      }))
      this.setData({ activities })
    } catch (e) {
      // ignore
    }
  },

  async handleJoin() {
    if (!app.requireLogin()) return
    if (this.data.isMember) {
      const ok = await new Promise((resolve) =>
        wx.showModal({
          title: '退出社团',
          content: '确定退出该社团吗？',
          success: (r) => resolve(r.confirm),
          fail: () => resolve(false),
        })
      )
      if (!ok) return
      try {
        await clubApi.quit(this.data.id)
        wx.showToast({ title: '已退出社团', icon: 'success' })
        this.loadDetail()
      } catch (e) {
        // ignore
      }
      return
    }
    try {
      await clubApi.join(this.data.id)
      wx.showToast({ title: '加入成功', icon: 'success' })
      this.loadDetail()
    } catch (e) {
      // ignore
    }
  },

  goActivity(e) {
    wx.navigateTo({ url: `/pages/activity/detail?id=${e.currentTarget.dataset.id}` })
  },

  previewLogo() {
    const logo = this.data.club?.logo
    if (logo) wx.previewImage({ urls: [logo], current: logo })
  },
})

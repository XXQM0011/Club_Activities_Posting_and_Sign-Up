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
    // 我的入社申请状态：null 未申请 / 0 待审核 / 1 已通过 / 2 已拒绝
    myApply: null,
    applyStatus: null,
    applyRemark: '',
    canApply: true,
  },

  onLoad(options) {
    this.setData({ id: options.id })
    this.loadDetail()
    this.loadActivities()
    this.loadMyApply()
  },

  onPullDownRefresh() {
    Promise.all([this.loadDetail(), this.loadActivities(), this.loadMyApply()]).then(() =>
      wx.stopPullDownRefresh()
    )
  },

  /** 查询我对该社团的申请状态，决定按钮文案 */
  async loadMyApply() {
    if (!app.isLogin()) {
      this.setData({ myApply: null, applyStatus: null })
      return
    }
    try {
      const res = await clubApi.myApply(this.data.id)
      this.setData({
        myApply: res || null,
        applyStatus: res ? res.status : null,
      })
    } catch (e) {
      this.setData({ myApply: null, applyStatus: null })
    }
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
        this.loadMyApply()
      } catch (e) {
        // ignore
      }
      return
    }

    // 待审核中不允许重复提交
    if (this.data.applyStatus === 0) {
      wx.showToast({ title: '申请已提交，等待负责人审核', icon: 'none' })
      return
    }

    // 申请理由可选
    const remark = await new Promise((resolve) => {
      wx.showModal({
        title: '申请加入社团',
        editable: true,
        placeholderText: '可填写申请理由（选填）',
        success: (r) => resolve(r.confirm ? (r.content || '') : null),
        fail: () => resolve(null),
      })
    })
    if (remark === null) return

    try {
      await clubApi.join(this.data.id, remark ? { applyRemark: remark } : {})
      wx.showToast({ title: '申请已提交', icon: 'success' })
      this.setData({ applyStatus: 0 })
      this.loadMyApply()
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

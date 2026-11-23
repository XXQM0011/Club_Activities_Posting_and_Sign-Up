const { activityApi, signupApi, commentApi } = require('../../utils/request')
const util = require('../../utils/util')

Page({
  data: {
    id: null,
    activity: null,
    loading: true,
    mySignup: null,
    comments: [],
    commentTotal: 0,
    commentPage: 1,
    commentSize: 5,
    commentHasMore: true,
    commentLoading: false,
    showCommentForm: false,
    commentForm: { score: 5, content: '', anonymous: false },
    submitting: false,
    canComment: false,
    remainText: '',
    statusText: '',
    statusColor: '',
    nowText: '',
    /** 签到按钮文案，按负责人发起的签到方式分流 */
    checkinButtonText: '去签到',
  },

  onLoad(options) {
    this.setData({ id: options.id })
    this.loadDetail()
    this.loadComments(true)
  },

  onShow() {
    if (this.data.activity) {
      this.loadDetail(true)
    }
  },

  onPullDownRefresh() {
    Promise.all([this.loadDetail(true), this.loadComments(true)]).then(() =>
      wx.stopPullDownRefresh()
    )
  },

  onReachBottom() {
    if (this.data.commentHasMore && !this.data.commentLoading) {
      this.loadComments(false)
    }
  },

  async loadDetail(silent = false) {
    if (!silent) this.setData({ loading: true })
    try {
      const a = await activityApi.detail(this.data.id)
      const remain = util.remainCount(a)
      this.setData({
        activity: {
          ...a,
          summaryText: util.stripHtml(a.summary || ''),
          startText: util.formatDate(a.startTime, true),
          endText: util.formatDate(a.endTime, true),
          signupStartText: util.formatDate(a.signupStartTime, true),
          signupEndText: util.formatDate(a.signupEndTime, true),
          percent: a.capacity ? Math.min(100, Math.round((a.enrolledCount / a.capacity) * 100)) : 0,
        },
        statusText: util.activityStatusText(a.status),
        statusColor: util.activityStatusColor(a.status),
        remainText: remain === 0 ? '名额已满' : `剩余 ${remain} 个名额`,
        canComment:
          a.mySignupStatus === 1 && a.myCheckinStatus === 1 && a.status === 5,
        nowText: util.countdown(a.startTime),
      })
      if (a.mySignupId) {
        await this.loadMySignup(a.mySignupId)
      } else {
        this.setData({ mySignup: null })
      }
    } catch (e) {
      // ignore
    } finally {
      this.setData({ loading: false })
    }
  },

  async loadMySignup(signupId) {
    try {
      const s = await signupApi.myOfActivity(this.data.id)
      if (s) {
        this.setData({
          mySignup: {
            ...s,
            statusText: util.signupStatusText(s.status),
            statusColor: util.signupStatusColor(s.status),
            signupTimeText: util.formatDate(s.signupTime, true),
            checkinTimeText: s.checkinTime ? util.formatDate(s.checkinTime, true) : '',
            checkinModeText: util.checkinModeText(s.checkinMode),
            checkinWindowStatus: s.checkinWindowStatus || '未发起',
          },
          checkinButtonText: util.checkinButtonText(s.checkinMode),
        })
      }
    } catch (e) {
      // ignore
    }
  },

  async loadComments(reset = false) {
    if (this.data.commentLoading) return
    this.setData({ commentLoading: true })
    const page = reset ? 1 : this.data.commentPage
    try {
      const res = await commentApi.page(this.data.id, { current: page, size: this.data.commentSize })
      const records = (res.records || []).map((c) => ({
        ...c,
        timeText: util.formatDate(c.createTime, true),
        replyTimeText: c.replyTime ? util.formatDate(c.replyTime, true) : '',
      }))
      const comments = reset ? records : this.data.comments.concat(records)
      this.setData({
        comments,
        commentTotal: res.total || 0,
        commentPage: page + 1,
        commentHasMore: comments.length < (res.total || 0),
      })
    } catch (e) {
      // ignore
    } finally {
      this.setData({ commentLoading: false })
    }
  },

  /* ============ 报名 ============ */
  async handleSignup() {
    if (!getApp().requireLogin()) return
    const a = this.data.activity
    if (!a) return

    const remain = util.remainCount(a)
    const isFull = remain === 0
    const tip = isFull
      ? '当前名额已满，报名将进入候补队列，有人取消时按顺序自动转正。是否继续？'
      : a.needAudit === 1
      ? '该活动报名后需要负责人审核，是否提交报名申请？'
      : '确认报名该活动吗？'

    const res = await new Promise((resolve) =>
      wx.showModal({
        title: isFull ? '加入候补' : '确认报名',
        content: tip,
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!res) return

    try {
      const result = await signupApi.signup(a.id)
      let msg = '报名成功'
      if (result.status === 3) msg = `已加入候补，候补序号 ${result.waitlistNo}`
      else if (result.status === 0) msg = '已提交，等待负责人审核'
      wx.showToast({ title: msg, icon: 'none', duration: 2000 })
      await this.loadDetail(true)
      this.loadComments(true)
    } catch (e) {
      // ignore
    }
  },

  async handleCancel() {
    const s = this.data.mySignup
    if (!s) return
    const ok = await new Promise((resolve) =>
      wx.showModal({
        title: '取消报名',
        content: '确定取消本次报名吗？取消后名额将释放给候补同学。',
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!ok) return
    try {
      await signupApi.cancel(s.id)
      wx.showToast({ title: '已取消报名', icon: 'success' })
      await this.loadDetail(true)
    } catch (e) {
      // ignore
    }
  },

  goCheckin() {
    const id = this.data.id
    wx.navigateTo({ url: `/pages/checkin/scan?id=${id}` })
  },

  goClub() {
    const a = this.data.activity
    if (a && a.clubId) {
      wx.navigateTo({ url: `/pages/club/detail?id=${a.clubId}` })
    }
  },

  previewCover() {
    const cover = this.data.activity?.cover
    if (cover) wx.previewImage({ urls: [cover], current: cover })
  },

  /* ============ 评价 ============ */
  openCommentForm() {
    if (!getApp().requireLogin()) return
    if (!this.data.canComment) {
      wx.showToast({ title: '需已签到才能评价', icon: 'none' })
      return
    }
    this.setData({
      showCommentForm: true,
      commentForm: { score: 5, content: '', anonymous: false },
    })
  },

  closeCommentForm() {
    this.setData({ showCommentForm: false })
  },

  noop() {},

  onScoreChange(e) {
    this.setData({ 'commentForm.score': Number(e.detail.value) })
  },

  setScore(e) {
    this.setData({ 'commentForm.score': Number(e.currentTarget.dataset.score) })
  },

  onCommentInput(e) {
    this.setData({ 'commentForm.content': e.detail.value })
  },

  onAnonymousChange(e) {
    this.setData({ 'commentForm.anonymous': e.detail.value })
  },

  async submitComment() {
    const { score, content, anonymous } = this.data.commentForm
    if (!content.trim()) {
      wx.showToast({ title: '请填写评价内容', icon: 'none' })
      return
    }
    if (content.length < 5) {
      wx.showToast({ title: '评价内容至少 5 个字', icon: 'none' })
      return
    }
    this.setData({ submitting: true })
    try {
      await commentApi.save(this.data.id, {
        score,
        content: content.trim(),
        anonymous: anonymous ? 1 : 0,
      })
      wx.showToast({ title: '评价成功', icon: 'success' })
      this.setData({ showCommentForm: false })
      await Promise.all([this.loadDetail(true), this.loadComments(true)])
    } catch (e) {
      // ignore
    } finally {
      this.setData({ submitting: false })
    }
  },
})

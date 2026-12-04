const { notificationApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

// 分类元信息兜底：接口失败时也能正常渲染
const FALLBACK_CATEGORIES = [
  { code: 1, text: '校级通知', roles: [] },
  { code: 2, text: '社团通知', roles: [] },
  { code: 3, text: '活动通知', roles: [] },
  { code: 4, text: '管理通知', roles: ['ADMIN', 'LEADER'] },
]

Page({
  data: {
    tabs: [], // [{ code, text, unread }]，code=0 表示全部
    activeCategory: 0,
    isRead: '', // '' 全部 / 0 未读
    keyword: '',
    list: [],
    page: 1,
    size: 10,
    total: 0,
    hasMore: true,
    loading: false,
    unreadTotal: 0,
    unreadMap: {},
    categories: [],
  },

  onLoad(options) {
    // 支持从首页弹窗带着分类跳进来
    const cate = Number(options.category || 0) || 0
    this.setData({ activeCategory: cate })
    this.loadCategories()
    this.loadUnread()
    this.loadList(true)
  },

  onShow() {
    // 从详情页返回时刷新已读状态
    if (this.data.list.length > 0) {
      this.loadUnread()
      this.loadList(true, true)
    }
  },

  onPullDownRefresh() {
    Promise.all([this.loadUnread(), this.loadList(true)]).then(() => wx.stopPullDownRefresh())
  },

  onReachBottom() {
    if (!this.data.hasMore || this.data.loading) return
    this.loadList(false)
  },

  /** 分类元信息 + 该用户可见的分类 */
  async loadCategories() {
    let categories = FALLBACK_CATEGORIES
    try {
      const res = await notificationApi.categories()
      if (res && res.length) categories = res
    } catch (e) {
      // ignore，用兜底
    }
    const myRoles = (app.globalData.userInfo || {}).roles || []
    const visible = categories.filter((c) => {
      const roles = c.roles || []
      if (!roles.length) return true
      return roles.some((r) => myRoles.indexOf(r) >= 0)
    })
    this.setData({ categories: visible })
    this.buildTabs()
  },

  /** 各分类未读数 */
  async loadUnread() {
    try {
      const res = await notificationApi.unreadCount()
      this.setData({
        unreadTotal: res.total || 0,
        unreadMap: {
          1: res.school || 0,
          2: res.club || 0,
          3: res.activity || 0,
          4: res.manage || 0,
        },
      })
      this.buildTabs()
    } catch (e) {
      // ignore
    }
  },

  buildTabs() {
    const map = this.data.unreadMap || {}
    const tabs = [{ code: 0, text: '全部', unread: this.data.unreadTotal || 0 }].concat(
      (this.data.categories || []).map((c) => ({
        code: c.code,
        text: c.text || util.noticeCategoryText(c.code),
        unread: map[c.code] || 0,
      }))
    )
    this.setData({ tabs })
  },

  async loadList(reset = false, silent = false) {
    if (this.data.loading) return
    if (reset) this.setData({ page: 1, hasMore: true })
    if (!silent) this.setData({ loading: true })

    const params = {
      current: reset ? 1 : this.data.page,
      size: this.data.size,
      category: this.data.activeCategory || undefined,
      isRead: this.data.isRead === '' ? undefined : this.data.isRead,
      keyword: this.data.keyword || undefined,
    }

    try {
      const res = await notificationApi.page(params)
      const records = (res.records || []).map((n) => ({
        ...n,
        timeText: util.formatDate(n.createTime, true),
        cateText: n.categoryText || util.noticeCategoryText(n.category),
        cateColor: util.noticeCategoryColor(n.category),
        cateIcon: util.noticeCategoryIcon(n.category),
      }))
      const list = reset ? records : this.data.list.concat(records)
      const total = res.total || 0
      this.setData({
        list,
        total,
        page: (reset ? 1 : this.data.page) + 1,
        hasMore: list.length < total,
      })
    } catch (e) {
      // ignore
    } finally {
      this.setData({ loading: false })
    }
  },

  onTabTap(e) {
    const code = Number(e.currentTarget.dataset.code) || 0
    if (this.data.activeCategory === code) return
    this.setData({ activeCategory: code })
    this.loadList(true)
  },

  onReadFilterTap(e) {
    const v = e.currentTarget.dataset.read
    this.setData({ isRead: v === 'unread' ? 0 : v === 'read' ? 1 : '' })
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

  /** 点击一条通知：标记已读后按 linkType 跳转 */
  async onItemTap(e) {
    const index = e.currentTarget.dataset.index
    const item = this.data.list[index]
    if (!item) return

    if (item.isRead !== 1) {
      try {
        await notificationApi.read(item.id)
        const list = this.data.list.slice()
        list[index] = { ...item, isRead: 1 }
        this.setData({ list })
        app.refreshNoticeBadge && app.refreshNoticeBadge()
        this.loadUnread()
      } catch (err) {
        // 标记失败不阻断跳转
      }
    }

    const url = util.noticeLink(item)
    if (!url) return
    // 报名结果在我的报名页，属于 tabBar 外的普通页，用 navigateTo
    wx.navigateTo({
      url,
      fail: () => wx.switchTab({ url }),
    })
  },

  async onReadAll() {
    const ok = await new Promise((resolve) =>
      wx.showModal({
        title: '全部已读',
        content: this.data.activeCategory
          ? '确定把该分类下的通知全部标记为已读吗？'
          : '确定把所有通知标记为已读吗？',
        success: (r) => resolve(r.confirm),
        fail: () => resolve(false),
      })
    )
    if (!ok) return
    try {
      await notificationApi.readAll(this.data.activeCategory || undefined)
      wx.showToast({ title: '已全部标为已读', icon: 'success' })
      app.refreshNoticeBadge && app.refreshNoticeBadge()
      this.loadUnread()
      this.loadList(true, true)
    } catch (e) {
      // ignore
    }
  },

  goNoticeList() {
    wx.switchTab({ url: '/pages/notice/list' })
  },
})

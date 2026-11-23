const { clubApi } = require('../../utils/request')

Page({
  data: {
    categories: [],
    categoryId: null,
    keyword: '',
    list: [],
    page: 1,
    size: 10,
    total: 0,
    hasMore: true,
    loading: false,
  },

  onLoad() {
    this.loadCategories()
    this.loadList(true)
  },

  onPullDownRefresh() {
    Promise.all([this.loadCategories(), this.loadList(true)]).then(() =>
      wx.stopPullDownRefresh()
    )
  },

  onReachBottom() {
    if (this.data.hasMore && !this.data.loading) {
      this.loadList(false)
    }
  },

  async loadCategories() {
    try {
      const list = await clubApi.categories()
      this.setData({ categories: list || [] })
    } catch (e) {
      // ignore
    }
  },

  async loadList(reset = false) {
    if (this.data.loading) return
    this.setData({ loading: true })
    const page = reset ? 1 : this.data.page
    try {
      const res = await clubApi.page({
        current: page,
        size: this.data.size,
        categoryId: this.data.categoryId || undefined,
        keyword: this.data.keyword || undefined,
      })
      const records = res.records || []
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

  onSearchInput(e) {
    this.setData({ keyword: e.detail.value })
  },

  onSearch() {
    this.loadList(true)
  },

  onCategoryTap(e) {
    const id = e.currentTarget.dataset.id
    this.setData({ categoryId: this.data.categoryId === id ? null : id })
    this.loadList(true)
  },

  goDetail(e) {
    wx.navigateTo({ url: `/pages/club/detail?id=${e.currentTarget.dataset.id}` })
  },
})

const { noticeApi } = require('../../utils/request')
const util = require('../../utils/util')

Page({
  data: {
    id: null,
    notice: null,
    loading: true,
  },

  onLoad(options) {
    this.setData({ id: options.id })
    this.loadDetail()
  },

  onShareAppMessage() {
    const n = this.data.notice
    return {
      title: n ? n.title : '公告通知',
      path: `/pages/notice/detail?id=${this.data.id}`,
    }
  },

  async loadDetail() {
    try {
      const notice = await noticeApi.detail(this.data.id)
      this.setData({
        notice: {
          ...notice,
          timeText: util.formatDate(notice.publishTime || notice.createTime, true),
          typeText: notice.typeText || (notice.type === 1 ? '系统公告' : '社团通知'),
        },
        loading: false,
      })
    } catch (e) {
      this.setData({ loading: false })
    }
  },
})

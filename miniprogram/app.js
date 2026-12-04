const { authApi, clearAuth } = require('./utils/request')

App({
  globalData: {
    userInfo: null,
    token: '',
    noticeUnread: null,
  },

  onLaunch() {
    const token = wx.getStorageSync('club_token')
    const user = wx.getStorageSync('club_user')
    if (token) {
      this.globalData.token = token
      this.globalData.userInfo = user || null
      // 静默刷新用户信息，失败则清理登录态
      authApi.me()
        .then((info) => {
          this.globalData.userInfo = info
          wx.setStorageSync('club_user', info)
          this.refreshNoticeBadge()
        })
        .catch(() => {})
      this.refreshNoticeBadge()
    }
  },

  setLogin(loginData) {
    const { token, userId, username, realName, avatar, roles } = loginData
    const user = { userId, username, realName, avatar, roles }
    this.globalData.token = token
    this.globalData.userInfo = user
    wx.setStorageSync('club_token', token)
    wx.setStorageSync('club_user', user)
    this.refreshNoticeBadge()
  },

  logout() {
    clearAuth()
    this.globalData.token = ''
    this.globalData.userInfo = null
    this.globalData.noticeUnread = null
    this.setNoticeBadge(0)
  },

  isLogin() {
    return !!this.globalData.token
  },

  /**
   * 刷新未读通知数（tabBar 徽标 + 页面内提示都用它）
   * 返回 Promise<{ total, school, club, activity, manage }>
   */
  refreshNoticeBadge() {
    if (!this.globalData.token) {
      this.setNoticeBadge(0)
      return Promise.resolve({ total: 0 })
    }
    const { notificationApi } = require('./utils/request')
    return notificationApi
      .unreadCount()
      .then((res) => {
        const total = (res && res.total) || 0
        this.globalData.noticeUnread = res || { total: 0 }
        this.setNoticeBadge(total)
        return res || { total: 0 }
      })
      .catch(() => ({ total: 0 }))
  },

  /**
   * 给 tabBar 的「公告」加未读数字徽标（微信只支持数字/点）
   */
  setNoticeBadge(total) {
    const index = 2 // app.json tabBar 第 3 项是「公告」
    if (total > 0) {
      wx.setTabBarBadge({ index, text: total > 99 ? '99+' : String(total), fail() {} })
    } else {
      wx.removeTabBarBadge({ index, fail() {} })
    }
  },

  /**
   * 需要登录才能继续，返回是否已登录
   */
  requireLogin() {
    if (this.isLogin()) return true
    wx.showModal({
      title: '提示',
      content: '该功能需要登录后使用',
      confirmText: '去登录',
      success(res) {
        if (res.confirm) {
          wx.navigateTo({ url: '/pages/login/login' })
        }
      },
    })
    return false
  },
})

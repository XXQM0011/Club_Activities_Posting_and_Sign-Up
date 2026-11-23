const { authApi, clearAuth } = require('./utils/request')

App({
  globalData: {
    userInfo: null,
    token: '',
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
        })
        .catch(() => {})
    }
  },

  setLogin(loginData) {
    const { token, userId, username, realName, avatar, roles } = loginData
    const user = { userId, username, realName, avatar, roles }
    this.globalData.token = token
    this.globalData.userInfo = user
    wx.setStorageSync('club_token', token)
    wx.setStorageSync('club_user', user)
  },

  logout() {
    clearAuth()
    this.globalData.token = ''
    this.globalData.userInfo = null
  },

  isLogin() {
    return !!this.globalData.token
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

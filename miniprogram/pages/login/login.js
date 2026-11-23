const { authApi } = require('../../utils/request')

Page({
  data: {
    mode: 'login', // login | register
    form: {
      username: '',
      password: '',
    },
    registerForm: {
      username: '',
      realName: '',
      studentNo: '',
      password: '',
      confirmPassword: '',
      phone: '',
    },
    loading: false,
    demoAccounts: [
      { label: '管理员', username: 'admin' },
      { label: '社团负责人', username: 'leader1' },
      { label: '学生', username: 'student1' },
    ],
  },

  switchMode(e) {
    this.setData({ mode: e.currentTarget.dataset.mode })
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [`form.${field}`]: e.detail.value })
  },

  onRegisterInput(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [`registerForm.${field}`]: e.detail.value })
  },

  fillDemo(e) {
    const { username } = e.currentTarget.dataset
    this.setData({
      mode: 'login',
      form: { username, password: '123456' },
    })
  },

  async handleLogin() {
    const { username, password } = this.data.form
    if (!username || !password) {
      wx.showToast({ title: '请输入账号和密码', icon: 'none' })
      return
    }
    this.setData({ loading: true })
    try {
      const data = await authApi.login({ username, password })
      getApp().setLogin(data)
      wx.showToast({ title: '登录成功', icon: 'success' })
      setTimeout(() => {
        const pages = getCurrentPages()
        if (pages.length > 1) {
          wx.navigateBack()
        } else {
          wx.switchTab({ url: '/pages/index/index' })
        }
      }, 600)
    } catch (e) {
      // 错误提示已在 request 中统一处理
    } finally {
      this.setData({ loading: false })
    }
  },

  async handleRegister() {
    const f = this.data.registerForm
    if (!f.username || !f.realName || !f.password) {
      wx.showToast({ title: '请填写账号、姓名和密码', icon: 'none' })
      return
    }
    if (f.password !== f.confirmPassword) {
      wx.showToast({ title: '两次输入的密码不一致', icon: 'none' })
      return
    }
    if (f.password.length < 6) {
      wx.showToast({ title: '密码至少 6 位', icon: 'none' })
      return
    }
    this.setData({ loading: true })
    try {
      await authApi.register({
        username: f.username,
        realName: f.realName,
        studentNo: f.studentNo,
        password: f.password,
        phone: f.phone,
      })
      wx.showToast({ title: '注册成功，请登录', icon: 'success' })
      this.setData({
        mode: 'login',
        form: { username: f.username, password: '' },
      })
    } catch (e) {
      // ignore
    } finally {
      this.setData({ loading: false })
    }
  },

  /**
   * 微信一键登录：wx.login 取 code -> 后端 code2session 换 openid -> 绑账号签发 JWT
   * 说明：后端默认 club.wechat.enabled=false，此按钮仅在配置 AppID 后可用
   */
  handleWxLogin() {
    wx.login({
      success: async (res) => {
        if (!res.code) {
          wx.showToast({ title: '获取微信凭证失败', icon: 'none' })
          return
        }
        this.setData({ loading: true })
        try {
          const data = await authApi.wxLogin({ code: res.code })
          if (data && data.token) {
            getApp().setLogin(data)
            wx.showToast({ title: '登录成功', icon: 'success' })
            setTimeout(() => wx.switchTab({ url: '/pages/index/index' }), 600)
            return
          }
          // 未绑定账号：需要先用账号密码登录后再绑定
          wx.showModal({
            title: '未绑定账号',
            content: '该微信尚未绑定平台账号，请先使用账号密码登录，登录后自动完成绑定。',
            showCancel: false,
          })
        } catch (e) {
          // ignore
        } finally {
          this.setData({ loading: false })
        }
      },
      fail: () => {
        wx.showToast({ title: '微信登录不可用', icon: 'none' })
      },
    })
  },
})

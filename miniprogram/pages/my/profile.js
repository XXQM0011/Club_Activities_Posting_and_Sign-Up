const { authApi, fileApi } = require('../../utils/request')
const app = getApp()

Page({
  data: {
    form: {
      realName: '',
      phone: '',
      email: '',
      college: '',
      major: '',
      className: '',
      gender: 1,
      avatar: '',
    },
    username: '',
    studentNo: '',
    saving: false,
    showPwdModal: false,
    pwdForm: { oldPassword: '', newPassword: '', confirmPassword: '' },
  },

  onLoad() {
    if (!app.requireLogin()) return
    this.loadProfile()
  },

  async loadProfile() {
    try {
      const me = await authApi.me()
      app.globalData.userInfo = me
      wx.setStorageSync('club_user', me)
      this.setData({
        username: me.username,
        studentNo: me.studentNo,
        form: {
          realName: me.realName || '',
          phone: me.phone || '',
          email: me.email || '',
          college: me.college || '',
          major: me.major || '',
          className: me.className || '',
          gender: me.gender === 0 ? 0 : 1,
          avatar: me.avatar || '',
        },
      })
    } catch (e) {
      // ignore
    }
  },

  onInput(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [`form.${field}`]: e.detail.value })
  },

  onGenderChange(e) {
    this.setData({ 'form.gender': Number(e.detail.value) })
  },

  async chooseAvatar() {
    try {
      const res = await wx.chooseMedia({ count: 1, mediaType: ['image'], sizeType: ['compressed'] })
      const filePath = res.tempFiles[0].tempFilePath
      wx.showLoading({ title: '上传中', mask: true })
      const data = await fileApi.uploadImage(filePath)
      wx.hideLoading()
      this.setData({ 'form.avatar': data.url })
    } catch (e) {
      wx.hideLoading()
    }
  },

  async handleSave() {
    const { form } = this.data
    if (!form.realName.trim()) {
      wx.showToast({ title: '请填写姓名', icon: 'none' })
      return
    }
    if (form.phone && !/^1[3-9]\d{9}$/.test(form.phone)) {
      wx.showToast({ title: '手机号格式不正确', icon: 'none' })
      return
    }
    this.setData({ saving: true })
    try {
      await authApi.updateProfile(form)
      wx.showToast({ title: '保存成功', icon: 'success' })
      await this.loadProfile()
    } catch (e) {
      // ignore
    } finally {
      this.setData({ saving: false })
    }
  },

  openPwdModal() {
    this.setData({
      showPwdModal: true,
      pwdForm: { oldPassword: '', newPassword: '', confirmPassword: '' },
    })
  },

  closePwdModal() {
    this.setData({ showPwdModal: false })
  },

  noop() {},

  onPwdInput(e) {
    const field = e.currentTarget.dataset.field
    this.setData({ [`pwdForm.${field}`]: e.detail.value })
  },

  async submitPassword() {
    const { oldPassword, newPassword, confirmPassword } = this.data.pwdForm
    if (!oldPassword || !newPassword) {
      wx.showToast({ title: '请填写完整', icon: 'none' })
      return
    }
    if (newPassword.length < 6) {
      wx.showToast({ title: '新密码至少 6 位', icon: 'none' })
      return
    }
    if (newPassword !== confirmPassword) {
      wx.showToast({ title: '两次密码不一致', icon: 'none' })
      return
    }
    try {
      await authApi.changePassword({ oldPassword, newPassword })
      wx.showToast({ title: '修改成功，请重新登录', icon: 'none' })
      this.setData({ showPwdModal: false })
      setTimeout(() => {
        app.logout()
        wx.reLaunch({ url: '/pages/login/login' })
      }, 1200)
    } catch (e) {
      // ignore
    }
  },
})

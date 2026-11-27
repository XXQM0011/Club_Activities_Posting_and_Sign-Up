const { checkinApi } = require('../../utils/request')
const util = require('../../utils/util')
const app = getApp()

Page({
  data: {
    /** 从活动详情/我的报名带过来的活动ID；为空表示通用扫码入口 */
    activityId: null,
    title: '',
    /** 签到方式 1无条件 2签到码 3二维码，null 表示负责人未发起 */
    mode: null,
    modeText: '',
    needCode: false,
    needScan: false,
    /** 二维码签到途径：由后端 club.checkin.qr-scan-mode 下发 */
    allowImageScan: true,
    allowCameraScan: false,
    qrScanModeText: '上传图片识别',
    /** 是否运行在微信开发者工具（工具没有摄像头，scanCode 用选图模拟） */
    isDevtools: false,
    inWindow: false,
    windowStatus: '',
    startText: '',
    endText: '',
    windowText: '',
    myCheckinTime: '',
    loadingSession: true,
    checking: false,
    codeInput: '',
    result: null,
    recentList: [],
  },

  onLoad(options) {
    if (!app.requireLogin()) return
    const id = options && options.id ? options.id : null
    this.setData({ activityId: id })
    // 开发者工具没有摄像头，wx.scanCode 只能选图模拟，界面要说明清楚
    try {
      const sys = wx.getDeviceInfo ? wx.getDeviceInfo() : wx.getSystemInfoSync()
      this.setData({ isDevtools: sys.platform === 'devtools' || sys.brand === 'devtools' })
    } catch (e) {
      // 取不到环境信息就当真机
    }
    wx.setNavigationBarTitle({ title: id ? '活动签到' : '扫码签到' })
    if (id) {
      this.loadSession()
    } else {
      // 通用入口（首页/我的-扫码签到）：进来时还不知道会扫到哪个活动，
      // 但界面必须先按后端全局配置决定展示「上传图片识别」还是「调用摄像头扫码」
      this.setData({
        loadingSession: false,
        mode: 3,
        modeText: '扫码签到',
        needScan: true,
        inWindow: true,
        windowStatus: '进行中',
      })
      this.loadScanMode()
    }
    this.loadRecent()
  },

  onShow() {
    if (!app.isLogin()) return
    if (this.data.activityId) {
      this.loadSession(true)
    } else {
      // 通用入口：负责人可能刚切换了扫码途径，回前台时同步一次
      this.loadScanMode()
    }
  },

  onPullDownRefresh() {
    const task = this.data.activityId ? this.loadSession(true) : this.loadScanMode()
    task.then(() => this.loadRecent()).then(() => wx.stopPullDownRefresh())
  },

  /**
   * 拉取该活动的签到会话：负责人发起的签到方式 + 时间窗 + 我是否已签到
   */
  async loadSession(silent = false) {
    if (!silent) this.setData({ loadingSession: true })
    try {
      const s = await checkinApi.session(this.data.activityId)
      const mode = s.checkinMode || null
      const windowStatus = s.windowStatus || '未发起'
      const inWindow = windowStatus === '进行中'
      let windowText = ''
      if (!mode) {
        windowText = '负责人还没有发起签到，请稍后再试'
      } else if (windowStatus === '未开始') {
        windowText = `签到将于 ${s.openTime || ''} 开始`
      } else if (windowStatus === '已结束') {
        windowText = `签到已于 ${s.closeTime || ''} 结束，请联系负责人补签`
      } else {
        windowText = `签到时间 ${s.openTime || ''} ~ ${s.closeTime || ''}`
      }
      this.setData({
        title: s.title || '',
        mode,
        modeText: util.checkinModeText(mode),
        needCode: !!s.needCode,
        needScan: !!s.needScan,
        allowImageScan: s.allowImageScan !== false,
        allowCameraScan: s.allowCameraScan === true,
        qrScanModeText: s.qrScanModeText || '上传图片识别',
        inWindow,
        windowStatus,
        startText: s.openTime || '',
        endText: s.closeTime || '',
        windowText,
        myCheckinTime: s.myCheckinTime ? util.formatDate(s.myCheckinTime, true) : '',
      })
    } catch (e) {
      // 错误提示已由 request 统一处理
    } finally {
      this.setData({ loadingSession: false })
    }
  },

  /**
   * 通用扫码入口：拉取全局扫码途径配置
   * 之前这里硬编码「两种途径都显示」，导致切换成摄像头后仍然出现上传图片入口
   */
  async loadScanMode() {
    try {
      const s = await checkinApi.scanMode()
      this.setData({
        allowImageScan: s.allowImageScan !== false,
        allowCameraScan: s.allowCameraScan === true,
        qrScanModeText: s.qrScanModeText || '上传图片识别',
      })
    } catch (e) {
      // 拉不到配置时退回「两种都显示」，不阻塞签到
      this.setData({ allowImageScan: true, allowCameraScan: true })
    }
  },

  async loadRecent() {
    try {
      const res = await checkinApi.my({ current: 1, size: 3 })
      this.setData({
        recentList: (res.records || []).map((c) => ({
          ...c,
          timeText: util.formatDate(c.checkinTime, true),
          typeText: c.checkinTypeText || util.checkinTypeText(c.checkinType),
        })),
      })
    } catch (e) {
      // ignore
    }
  },

  onCodeInput(e) {
    this.setData({ codeInput: e.detail.value })
  },

  /* ==================== 三种签到方式 ==================== */

  /** 方式1：无条件签到，点一下即可 */
  async handleFreeCheckin() {
    if (!this.data.inWindow) {
      wx.showToast({ title: this.data.windowText || '当前不在签到时间内', icon: 'none' })
      return
    }
    await this.doCheckin('')
  },

  /** 方式2：签到码签到 */
  async handleCodeCheckin() {
    const code = (this.data.codeInput || '').trim()
    if (!code) {
      wx.showToast({ title: '请输入签到码', icon: 'none' })
      return
    }
    await this.doCheckin(code)
  },

  /**
   * 方式3-A：从相册选择二维码图片，上传后端识别
   * 不需要摄像头权限，兼容性最好，是当前默认途径
   */
  async handleChooseImage() {
    if (this.data.checking) return
    if (!this.data.inWindow) {
      wx.showToast({ title: this.data.windowText || '当前不在签到时间内', icon: 'none' })
      return
    }
    let filePath = ''
    try {
      const res = await wx.chooseMedia({
        count: 1,
        mediaType: ['image'],
        sourceType: ['album', 'camera'],
        sizeType: ['compressed'],
      })
      filePath = res.tempFiles?.[0]?.tempFilePath || ''
    } catch (e) {
      return // 用户取消
    }
    if (!filePath) return

    this.setData({ checking: true })
    try {
      const info = await checkinApi.decodeQr(filePath)
      if (!info || !info.code) {
        wx.showToast({ title: '未识别出签到码', icon: 'none' })
        return
      }
      await this.doCheckin(info.code, info.activityId || this.data.activityId)
    } catch (e) {
      // 错误提示已由 decodeQr / request 统一处理
    } finally {
      this.setData({ checking: false })
    }
  },

  /**
   * 方式3-B：调用摄像头实时扫码
   */
  async handleScan() {
    if (this.data.checking) return
    if (!this.data.inWindow) {
      wx.showToast({ title: this.data.windowText || '当前不在签到时间内', icon: 'none' })
      return
    }
    try {
      const res = await wx.scanCode({ scanType: ['qrCode'] })
      const raw = res.result || ''
      let code = raw
      let activityId = this.data.activityId
      try {
        const parsed = JSON.parse(raw)
        if (parsed && parsed.type === 'club-checkin' && parsed.code) {
          code = parsed.code
          if (parsed.activityId) activityId = parsed.activityId
        }
      } catch (e) {
        // 非 JSON，直接用原始内容
      }
      if (!code) {
        wx.showToast({ title: '二维码内容无效', icon: 'none' })
        return
      }
      if (!activityId) {
        wx.showToast({ title: '二维码不属于活动签到', icon: 'none' })
        return
      }
      await this.doCheckin(code, activityId)
    } catch (e) {
      // 用户取消扫码
    }
  },

  /**
   * 提交签到
   * @param {string} code 无条件签到传空串
   * @param {number} activityIdOverride 扫码时从二维码解析出的活动ID
   */
  async doCheckin(code, activityIdOverride) {
    const activityId = activityIdOverride || this.data.activityId
    if (!activityId) {
      wx.showToast({ title: '缺少活动信息', icon: 'none' })
      return
    }
    this.setData({ checking: true })
    try {
      const data = await checkinApi.doCheckin(activityId, code || undefined)
      this.setData({
        result: {
          ...data,
          timeText: util.formatDate(data.checkinTime, true),
          typeText: data.checkinTypeText || util.checkinTypeText(data.checkinType),
        },
        codeInput: '',
      })
      wx.showToast({ title: '签到成功', icon: 'success' })
      this.loadRecent()
    } catch (e) {
      // 错误提示已由 request 统一处理
    } finally {
      this.setData({ checking: false })
    }
  },

  reset() {
    this.setData({ result: null })
    if (this.data.activityId) {
      this.loadSession(true)
    }
    this.loadRecent()
  },

  goActivity(e) {
    wx.navigateTo({ url: `/pages/activity/detail?id=${e.currentTarget.dataset.id}` })
  },

  goSignups() {
    wx.navigateTo({ url: '/pages/my/signups' })
  },
})

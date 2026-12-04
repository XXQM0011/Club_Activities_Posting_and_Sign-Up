const { BASE_URL, API_PREFIX } = require('../config')

/**
 * 统一请求封装
 * - 自动携带 token
 * - 统一处理业务码与 401
 * - 返回 Promise<data>
 */
/**
 * 去掉值为 undefined / null 的字段
 * wx.request 会把 undefined 序列化成字符串 "undefined"，
 * 后端 Long 类型参数（如 categoryId）解析该字符串会直接返回 400，
 * 导致页面列表为空且只弹一个"请求失败"的 toast。
 */
function cleanParams(data) {
  if (!data || typeof data !== 'object' || Array.isArray(data)) return data
  const out = {}
  Object.keys(data).forEach((k) => {
    const v = data[k]
    if (v !== undefined && v !== null) out[k] = v
  })
  return out
}

function request(options) {
  const { url, method = 'GET', data = {}, showLoading = false, loadingText = '加载中' } = options

  if (showLoading) {
    wx.showLoading({ title: loadingText, mask: true })
  }

  return new Promise((resolve, reject) => {
    wx.request({
      url: BASE_URL + API_PREFIX + url,
      method,
      data: cleanParams(data),
      header: {
        'Content-Type': 'application/json',
        ...buildAuthHeader(),
      },
      success(res) {
        const body = res.data || {}
        if (res.statusCode === 200 && body.code === 200) {
          resolve(body.data)
          return
        }
        if (body.code === 401 || body.code === 1003) {
          clearAuth()
          wx.showToast({ title: '登录已过期，请重新登录', icon: 'none' })
          setTimeout(() => {
            wx.reLaunch({ url: '/pages/login/login' })
          }, 800)
          reject(new Error(body.message || '未登录'))
          return
        }
        wx.showToast({ title: body.message || '请求失败', icon: 'none' })
        reject(new Error(body.message || '请求失败'))
      },
      fail(err) {
        wx.showToast({ title: '网络异常，请检查后端服务', icon: 'none' })
        reject(err)
      },
      complete() {
        if (showLoading) wx.hideLoading()
      },
    })
  })
}

function buildAuthHeader() {
  const token = wx.getStorageSync('club_token')
  return token ? { Authorization: 'Bearer ' + token } : {}
}

function clearAuth() {
  wx.removeStorageSync('club_token')
  wx.removeStorageSync('club_user')
}

// ==================== 认证 ====================
const authApi = {
  login: (data) => request({ url: '/auth/login', method: 'POST', data, showLoading: true, loadingText: '登录中' }),
  register: (data) => request({ url: '/auth/register', method: 'POST', data, showLoading: true, loadingText: '注册中' }),
  wxLogin: (data) => request({ url: '/auth/wx-login', method: 'POST', data, showLoading: true }),
  me: () => request({ url: '/auth/me' }),
  updateProfile: (data) => request({ url: '/auth/profile', method: 'PUT', data }),
  changePassword: (data) => request({ url: '/auth/password', method: 'PUT', data }),
}

// ==================== 活动 ====================
const activityApi = {
  page: (params) => request({ url: '/activity/page', data: params }),
  detail: (id) => request({ url: `/activity/${id}` }),
  categories: () => request({ url: '/activity/category/list' }),
  latest: () => request({ url: '/activity/page', data: { current: 1, size: 6, sortBy: 'createTime' } }),
}

// ==================== 社团 ====================
const clubApi = {
  page: (params) => request({ url: '/club/page', data: params }),
  detail: (id) => request({ url: `/club/${id}` }),
  categories: () => request({ url: '/club/category/list' }),
  members: (id) => request({ url: `/club/${id}/members` }),
  /** 提交入社申请（负责人审核通过后才算成员） */
  join: (id, data) => request({ url: `/club/${id}/join`, method: 'POST', data }),
  quit: (id) => request({ url: `/club/${id}/quit`, method: 'POST' }),
  /** 当前用户对该社团最近一次申请，用于决定按钮文案 */
  myApply: (id) => request({ url: `/club/${id}/apply/my` }),
}

// ==================== 报名 ====================
const signupApi = {
  signup: (activityId) => request({ url: `/signup/${activityId}`, method: 'POST', showLoading: true, loadingText: '报名中' }),
  cancel: (signupId) => request({ url: `/signup/${signupId}/cancel`, method: 'POST', showLoading: true }),
  my: (params) => request({ url: '/signup/my', data: params }),
  myOfActivity: (activityId) => request({ url: `/signup/my/${activityId}` }),
}

// ==================== 签到 ====================
const checkinApi = {
  /** 查询某活动的签到会话（方式 / 时间窗 / 扫码途径 / 我是否已签到） */
  session: (activityId) => request({ url: `/checkin/session/${activityId}` }),
  /**
   * 查询当前生效的扫码途径（不依赖活动）
   * 通用扫码入口还不知道会扫到哪个活动，但要先按全局配置决定展示
   * 「上传图片识别」还是「调用摄像头扫码」
   */
  scanMode: () => request({ url: '/checkin/scan-mode' }),
  /** 无条件签到不传 code；签到码/二维码签到必须传 code */
  doCheckin: (activityId, code) =>
    request({
      url: '/checkin',
      method: 'POST',
      data: { activityId, code },
      showLoading: true,
      loadingText: '签到中',
    }),
  /**
   * 上传签到二维码图片，由后端识别出活动ID与签到码
   * 小程序无需摄像头权限即可完成二维码签到
   */
  decodeQr: (filePath) =>
    new Promise((resolve, reject) => {
      wx.uploadFile({
        url: `${BASE_URL}${API_PREFIX}/checkin/decode-qr`,
        filePath,
        name: 'file',
        header: buildAuthHeader(),
        success: (res) => {
          let body = {}
          try {
            body = JSON.parse(res.data)
          } catch (e) {
            reject(new Error('识别结果解析失败'))
            return
          }
          if (res.statusCode === 200 && body.code === 200) {
            resolve(body.data)
            return
          }
          if (body.code === 401 || body.code === 1003) {
            clearAuth()
            wx.reLaunch({ url: '/pages/login/login' })
          } else {
            wx.showToast({ title: body.message || '识别失败', icon: 'none' })
          }
          reject(new Error(body.message || '识别失败'))
        },
        fail: () => {
          wx.showToast({ title: '网络异常，请重试', icon: 'none' })
          reject(new Error('网络异常'))
        },
      })
    }),
  my: (params) => request({ url: '/checkin/my', data: params }),
}

// ==================== 评价 ====================
const commentApi = {
  save: (activityId, data) => request({ url: `/comment/${activityId}`, method: 'POST', data, showLoading: true }),
  page: (activityId, params) => request({ url: `/comment/activity/${activityId}`, data: params }),
  my: (params) => request({ url: '/comment/my', data: params }),
  remove: (id) => request({ url: `/comment/${id}`, method: 'DELETE', showLoading: true }),
}

// ==================== 公告 ====================
const noticeApi = {
  page: (params) => request({ url: '/notice/page', data: params }),
  latest: (limit = 5) => request({ url: '/notice/latest', data: { limit } }),
  detail: (id) => request({ url: `/notice/${id}` }),
}

// ==================== 通知中心 ====================
// 与「公告」不同：通知是发给具体某个人的，带已读状态与跳转目标
const notificationApi = {
  /** 分页：category 1校级 2社团 3活动 4管理；isRead 0未读 1已读 */
  page: (params) => request({ url: '/notification/page', data: params }),
  /** 各分类未读数：{ total, school, club, activity, manage } */
  unreadCount: () => request({ url: '/notification/unread-count' }),
  /** 首页弹窗用：最近未读通知 */
  latestUnread: (limit = 5) => request({ url: '/notification/latest-unread', data: { limit } }),
  /** 分类元信息（名称、可见角色） */
  categories: () => request({ url: '/notification/categories' }),
  read: (id) => request({ url: `/notification/${id}/read`, method: 'POST' }),
  readAll: (category) => request({ url: '/notification/read-all', method: 'POST', data: { category } }),
}

// ==================== 文件 ====================
const fileApi = {
  /**
   * 上传图片：小程序端使用 wx.uploadFile
   */
  uploadImage(filePath) {
    return new Promise((resolve, reject) => {
      wx.uploadFile({
        url: BASE_URL + API_PREFIX + '/file/upload',
        filePath,
        name: 'file',
        formData: { bizType: 'activity' },
        header: buildAuthHeader(),
        success(res) {
          try {
            const body = JSON.parse(res.data)
            if (body.code === 200) resolve(body.data)
            else reject(new Error(body.message || '上传失败'))
          } catch (e) {
            reject(e)
          }
        },
        fail: reject,
      })
    })
  },
}

module.exports = {
  request,
  authApi,
  activityApi,
  clubApi,
  signupApi,
  checkinApi,
  commentApi,
  noticeApi,
  notificationApi,
  fileApi,
  clearAuth,
}

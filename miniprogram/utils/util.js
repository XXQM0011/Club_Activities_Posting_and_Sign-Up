/**
 * 通用工具函数
 */

// 活动状态：0草稿 1待审核 2已驳回 3报名中 4进行中 5已结束 6已取消
const ACTIVITY_STATUS = {
  0: '草稿',
  1: '待审核',
  2: '已驳回',
  3: '报名中',
  4: '进行中',
  5: '已结束',
  6: '已取消',
}

const ACTIVITY_STATUS_COLOR = {
  0: '#909399',
  1: '#E6A23C',
  2: '#F56C6C',
  3: '#67C23A',
  4: '#409EFF',
  5: '#909399',
  6: '#F56C6C',
}

// 报名状态：0待审核 1已通过 2已取消 3候补中 4已拒绝
const SIGNUP_STATUS = {
  0: '待审核',
  1: '已通过',
  2: '已取消',
  3: '候补中',
  4: '已拒绝',
}

const SIGNUP_STATUS_COLOR = {
  0: '#E6A23C',
  1: '#67C23A',
  2: '#909399',
  3: '#409EFF',
  4: '#F56C6C',
}

// 签到方式：1无条件 2签到码 3二维码（null 表示负责人未发起签到）
const CHECKIN_MODE_TEXT = {
  1: '无条件签到',
  2: '签到码签到',
  3: '二维码签到',
}

// 签到记录方式：1扫码 2人工补签 3无条件 4签到码
const CHECKIN_TYPE = {
  1: '扫码签到',
  2: '人工补签',
  3: '无条件签到',
  4: '签到码签到',
}

/**
 * 签到按钮文案：按负责人发起的签到方式分流
 */
function checkinButtonText(mode) {
  if (mode === 2) return '输入签到码'
  if (mode === 3) return '扫码签到'
  if (mode === 1) return '立即签到'
  return '去签到'
}

function checkinModeText(v) {
  return CHECKIN_MODE_TEXT[v] || '未发起签到'
}

function checkinTypeText(v) {
  return CHECKIN_TYPE[v] || '扫码签到'
}

function activityStatusText(v) {
  return ACTIVITY_STATUS[v] || '未知'
}

function activityStatusColor(v) {
  return ACTIVITY_STATUS_COLOR[v] || '#909399'
}

function signupStatusText(v) {
  return SIGNUP_STATUS[v] || '未知'
}

function signupStatusColor(v) {
  return SIGNUP_STATUS_COLOR[v] || '#909399'
}

/**
 * 日期格式化：'2026-11-20 18:30:00' -> '11-20 18:30'
 */
function formatDate(str, withYear = false) {
  if (!str) return ''
  const s = String(str).replace('T', ' ')
  if (withYear) return s.slice(0, 16)
  return s.slice(5, 16)
}

function formatDateOnly(str) {
  if (!str) return ''
  return String(str).replace('T', ' ').slice(0, 10)
}

/**
 * 计算剩余时间描述
 */
function countdown(target) {
  if (!target) return ''
  const ms = new Date(String(target).replace(/-/g, '/')).getTime() - Date.now()
  if (ms <= 0) return '已开始'
  const d = Math.floor(ms / 86400000)
  const h = Math.floor((ms % 86400000) / 3600000)
  const m = Math.floor((ms % 3600000) / 60000)
  if (d > 0) return `${d}天${h}小时后开始`
  if (h > 0) return `${h}小时${m}分钟后开始`
  return `${m}分钟后开始`
}

/**
 * 富文本转纯文本
 */
function stripHtml(html) {
  if (!html) return ''
  return String(html)
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .trim()
}

/**
 * 剩余名额
 */
function remainCount(activity) {
  if (!activity) return 0
  const cap = Number(activity.capacity || 0)
  const enrolled = Number(activity.enrolledCount || 0)
  return Math.max(0, cap - enrolled)
}

/**
 * 是否在报名时间窗内
 */
function inSignupWindow(activity) {
  if (!activity) return false
  const now = Date.now()
  const start = activity.signupStartTime ? new Date(String(activity.signupStartTime).replace(/-/g, '/')).getTime() : 0
  const end = activity.signupEndTime ? new Date(String(activity.signupEndTime).replace(/-/g, '/')).getTime() : 0
  return (!start || now >= start) && (!end || now <= end)
}

/**
 * 活动是否可报名
 */
function canSignup(activity) {
  if (!activity) return false
  return activity.status === 3 && inSignupWindow(activity) && remainCount(activity) > 0
}

module.exports = {
  ACTIVITY_STATUS,
  SIGNUP_STATUS,
  CHECKIN_MODE_TEXT,
  CHECKIN_TYPE,
  activityStatusText,
  activityStatusColor,
  signupStatusText,
  signupStatusColor,
  checkinButtonText,
  checkinModeText,
  checkinTypeText,
  formatDate,
  formatDateOnly,
  countdown,
  stripHtml,
  remainCount,
  inSignupWindow,
  canSignup,
}

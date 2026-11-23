/**
 * 通用工具方法
 */

/** 秒数 → mm:ss */
export function formatCountdown(seconds) {
  const s = Math.max(0, Math.floor(seconds))
  const m = Math.floor(s / 60)
  const sec = s % 60
  return `${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`
}

/** 文件大小可读化 */
export function formatFileSize(bytes) {
  if (!bytes || bytes < 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0
  let v = bytes
  while (v >= 1024 && i < units.length - 1) {
    v /= 1024
    i++
  }
  return `${v.toFixed(i === 0 ? 0 : 1)} ${units[i]}`
}

/** 截断文本 */
export function truncate(text, len = 30) {
  if (!text) return ''
  return text.length > len ? `${text.slice(0, len)}...` : text
}

/** 去除 HTML 标签，用于列表摘要 */
export function stripHtml(html) {
  if (!html) return ''
  return String(html)
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/g, ' ')
    .trim()
}

/** 相对时间描述 */
export function fromNow(dateStr) {
  if (!dateStr) return ''
  const target = new Date(String(dateStr).replace(/-/g, '/')).getTime()
  if (Number.isNaN(target)) return dateStr
  const diff = Date.now() - target
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return `${Math.floor(diff / 60000)} 分钟前`
  if (diff < 86400000) return `${Math.floor(diff / 3600000)} 小时前`
  if (diff < 2592000000) return `${Math.floor(diff / 86400000)} 天前`
  return dateStr.slice(0, 10)
}

/** 活动距开始 / 距报名截止的剩余毫秒 */
export function remainMs(targetStr) {
  if (!targetStr) return 0
  const t = new Date(String(targetStr).replace(/-/g, '/')).getTime()
  if (Number.isNaN(t)) return 0
  return t - Date.now()
}

/** 判断活动报名是否在时间窗内 */
export function inSignupWindow(activity) {
  if (!activity) return false
  const now = Date.now()
  const start = new Date(String(activity.signupStartTime || '').replace(/-/g, '/')).getTime()
  const end = new Date(String(activity.signupEndTime || '').replace(/-/g, '/')).getTime()
  if (Number.isNaN(start) || Number.isNaN(end)) return false
  return now >= start && now <= end
}

/** 下载 blob */
export function downloadBlob(blob, filename) {
  const url = window.URL.createObjectURL(new Blob([blob]))
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  window.URL.revokeObjectURL(url)
}

/** 从 Content-Disposition 解析文件名 */
export function parseFilename(headers, fallback = 'download.xlsx') {
  const cd = headers?.['content-disposition'] || headers?.['Content-Disposition'] || ''
  const m = /filename\*=UTF-8''([^;]+)/i.exec(cd) || /filename="?([^";]+)"?/i.exec(cd)
  if (!m) return fallback
  try {
    return decodeURIComponent(m[1])
  } catch {
    return fallback
  }
}

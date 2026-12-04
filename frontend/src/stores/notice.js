import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getUnreadCount, readNotification, readAllNotifications } from '@/api/notification'
import { useUserStore } from '@/stores/user'

// 未读数默认结构（与后端 UnreadCountVO 保持一致）
const emptyUnread = () => ({ total: 0, school: 0, club: 0, activity: 0, manage: 0 })

// 轮询定时器句柄（模块级，避免重复注册）
let pollTimer = null

export const useNoticeStore = defineStore('notice', () => {
  const unread = ref(emptyUnread())
  const loading = ref(false)

  // 拉取未读数：未登录或接口异常时静默归零，不打扰用户
  async function refresh() {
    const userStore = useUserStore()
    if (!userStore.isLogin) {
      unread.value = emptyUnread()
      return unread.value
    }
    loading.value = true
    try {
      const res = await getUnreadCount()
      const d = res.data || {}
      unread.value = {
        total: d.total || 0,
        school: d.school || 0,
        club: d.club || 0,
        activity: d.activity || 0,
        manage: d.manage || 0,
      }
    } catch {
      // 新接口未生效 / 网络异常时不阻塞页面
      unread.value = emptyUnread()
    } finally {
      loading.value = false
    }
    return unread.value
  }

  // 开始轮询（60 秒一次），重复调用不会叠加定时器
  function poll() {
    refresh()
    if (pollTimer) return
    pollTimer = setInterval(() => {
      refresh()
    }, 60000)
  }

  // 停止轮询（退出登录时调用）
  function stopPoll() {
    if (pollTimer) {
      clearInterval(pollTimer)
      pollTimer = null
    }
  }

  // 标记单条已读，本地未读数先行递减，再静默刷新
  async function markRead(id, category) {
    try {
      await readNotification(id)
    } catch {
      return false
    }
    const key = categoryKey(category)
    if (unread.value.total > 0) unread.value.total -= 1
    if (key && unread.value[key] > 0) unread.value[key] -= 1
    refresh()
    return true
  }

  // 全部已读（可指定分类）
  async function markAllRead(category) {
    const res = await readAllNotifications(category)
    await refresh()
    return res.data || 0
  }

  // 分类 code → unread 字段名
  function categoryKey(code) {
    if (code === 1 || code === '1') return 'school'
    if (code === 2 || code === '2') return 'club'
    if (code === 3 || code === '3') return 'activity'
    if (code === 4 || code === '4') return 'manage'
    return ''
  }

  // 清空本地状态
  function reset() {
    stopPoll()
    unread.value = emptyUnread()
  }

  return {
    unread,
    loading,
    refresh,
    poll,
    stopPoll,
    markRead,
    markAllRead,
    reset,
  }
})

import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as loginApi, getMe, logout as logoutApi } from '@/api/auth'

const TOKEN_KEY = 'club_token'
const USER_KEY = 'club_user'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const userInfo = ref(JSON.parse(localStorage.getItem(USER_KEY) || 'null'))

  const roles = computed(() => userInfo.value?.roles || [])
  const isLogin = computed(() => !!token.value)
  const isAdmin = computed(() => roles.value.includes('ADMIN'))
  const isLeader = computed(() => roles.value.includes('LEADER'))
  const isStudent = computed(() => roles.value.includes('STUDENT'))
  const displayName = computed(
    () => userInfo.value?.realName || userInfo.value?.nickname || userInfo.value?.username || '',
  )

  function setToken(t) {
    token.value = t || ''
    if (t) localStorage.setItem(TOKEN_KEY, t)
    else localStorage.removeItem(TOKEN_KEY)
  }

  function setUser(info) {
    userInfo.value = info || null
    if (info) localStorage.setItem(USER_KEY, JSON.stringify(info))
    else localStorage.removeItem(USER_KEY)
  }

  async function login(form) {
    const res = await loginApi(form)
    setToken(res.data.token)
    setUser({
      userId: res.data.userId,
      username: res.data.username,
      realName: res.data.realName,
      avatar: res.data.avatar,
      roles: res.data.roles,
      permissions: res.data.permissions,
    })
    return res.data
  }

  async function loadMe() {
    const res = await getMe()
    setUser({ ...userInfo.value, ...res.data })
    return res.data
  }

  async function logout() {
    try {
      await logoutApi()
    } catch {
      // 忽略登出接口异常，本地状态照常清理
    }
    clear()
  }

  function clear() {
    setToken('')
    setUser(null)
  }

  function hasRole(...rs) {
    return rs.some((r) => roles.value.includes(r))
  }

  return {
    token,
    userInfo,
    roles,
    isLogin,
    isAdmin,
    isLeader,
    isStudent,
    displayName,
    setToken,
    setUser,
    login,
    loadMe,
    logout,
    clear,
    hasRole,
  }
})

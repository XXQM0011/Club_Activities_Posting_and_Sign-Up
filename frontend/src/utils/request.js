import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

const service = axios.create({
  baseURL: '/api',
  timeout: 20000,
})

// 请求拦截器：自动携带 token
service.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers.Authorization = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => Promise.reject(error),
)

let redirecting = false

// 响应拦截器：统一处理 code / 401 / 错误提示
service.interceptors.response.use(
  (response) => {
    // 文件下载等二进制响应直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code === 200) {
      return res
    }

    if (res.code === 401 || res.code === 1003) {
      handleUnauthorized()
      return Promise.reject(new Error(res.message || '登录已失效'))
    }

    ElMessage.error(res.message || '请求失败')
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    if (status === 401 || body?.code === 401) {
      handleUnauthorized()
      return Promise.reject(error)
    }
    const msg = body?.message || error.message || '网络异常，请稍后重试'
    ElMessage.error(msg)
    return Promise.reject(error)
  },
)

function handleUnauthorized() {
  if (redirecting) return
  redirecting = true
  const userStore = useUserStore()
  userStore.clear()
  ElMessageBox.alert('登录状态已失效，请重新登录', '提示', {
    confirmButtonText: '重新登录',
    type: 'warning',
    callback: () => {
      redirecting = false
      router.replace({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
    },
  }).catch(() => {
    redirecting = false
  })
}

export default service

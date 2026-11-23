import request from '@/utils/request'

// ==================== 报名 ====================
export const signup = (activityId) => request.post(`/signup/${activityId}`)
export const cancelSignup = (signupId) => request.post(`/signup/${signupId}/cancel`)
export const mySignups = (params) => request.get('/signup/my', { params })
export const mySignupOf = (activityId) => request.get(`/signup/my/${activityId}`)
export const activitySignups = (activityId, params) =>
  request.get(`/signup/activity/${activityId}`, { params })
export const auditSignup = (signupId, data) => request.post(`/signup/${signupId}/audit`, data)
export const removeSignup = (signupId) => request.delete(`/signup/${signupId}`)

// 导出报名名单（blob）
export const exportSignups = (activityId) =>
  request.get(`/signup/activity/${activityId}/export`, { responseType: 'blob' })

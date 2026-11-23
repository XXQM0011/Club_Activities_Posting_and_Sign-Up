import request from '@/utils/request'

// ==================== 统计分析 ====================
export const statOverview = () => request.get('/stat/overview')
export const statActivityTrend = (days = 7) => request.get('/stat/activity-trend', { params: { days } })
export const statSignupTrend = (days = 7) => request.get('/stat/signup-trend', { params: { days } })
export const statCategory = () => request.get('/stat/category')
export const statClubRanking = (limit = 10) => request.get('/stat/club-ranking', { params: { limit } })
export const statHotActivities = (limit = 10) => request.get('/stat/hot', { params: { limit } })
export const statStatus = () => request.get('/stat/status')
export const statCheckinRate = (limit = 10) => request.get('/stat/checkin-rate', { params: { limit } })
export const statDashboard = () => request.get('/stat/dashboard')

// ==================== 操作日志 ====================
export const pageLogs = (params) => request.get('/log/page', { params })
export const cleanLogs = (days = 30) => request.delete('/log/clean', { params: { days } })

// ==================== 文件上传 ====================
export const uploadFile = (file, bizType = 'common') => {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('bizType', bizType)
  return request.post('/file/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
export const deleteFile = (id) => request.delete(`/file/${id}`)

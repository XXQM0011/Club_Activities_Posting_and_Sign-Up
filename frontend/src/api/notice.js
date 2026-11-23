import request from '@/utils/request'

// ==================== 公告 ====================
export const pageNotices = (params) => request.get('/notice/page', { params })
export const latestNotices = (limit = 5) => request.get('/notice/latest', { params: { limit } })
export const getNotice = (id) => request.get(`/notice/${id}`)
export const saveNotice = (data) => request.post('/notice', data)
export const deleteNotice = (id) => request.delete(`/notice/${id}`)

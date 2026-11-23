import request from '@/utils/request'

// ==================== 活动分类 ====================
export const listActivityCategories = () => request.get('/activity/category/list')
export const saveActivityCategory = (data) => request.post('/activity/category', data)
export const deleteActivityCategory = (id) => request.delete(`/activity/category/${id}`)

// ==================== 活动 ====================
export const pageActivities = (params) => request.get('/activity/page', { params })
export const myActivities = (params) => request.get('/activity/mine', { params })
export const getActivity = (id) => request.get(`/activity/${id}`)
export const createActivity = (data) => request.post('/activity', data)
export const updateActivity = (data) => request.put('/activity', data)
export const submitActivity = (id) => request.post(`/activity/${id}/submit`)
export const auditActivity = (id, data) => request.post(`/activity/${id}/audit`, data)
export const deleteActivity = (id) => request.delete(`/activity/${id}`)
// 批量删除：DELETE 带 body，axios 需显式放进 config.data
export const batchDeleteActivities = (ids) => request.delete('/activity/batch', { data: { ids } })
export const cancelActivity = (id) => request.post(`/activity/${id}/cancel`)
export const pendingCount = () => request.get('/activity/pending-count')
export const isLeader = () => request.get('/activity/is-leader')

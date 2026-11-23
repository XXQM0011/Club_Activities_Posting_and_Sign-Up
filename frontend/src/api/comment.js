import request from '@/utils/request'

// ==================== 评价 ====================
export const saveComment = (activityId, data) => request.post(`/comment/${activityId}`, data)
export const replyComment = (commentId, data) => request.post(`/comment/${commentId}/reply`, data)
export const deleteComment = (commentId) => request.delete(`/comment/${commentId}`)
export const pageComments = (activityId, params) =>
  request.get(`/comment/activity/${activityId}`, { params })
export const myComments = (params) => request.get('/comment/my', { params })
export const pageAllComments = (params) => request.get('/comment/page', { params })

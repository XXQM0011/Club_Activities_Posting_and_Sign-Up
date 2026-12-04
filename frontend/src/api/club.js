import request from '@/utils/request'

// ==================== 社团分类 ====================
export const listClubCategories = () => request.get('/club/category/list')
export const saveClubCategory = (data) => request.post('/club/category', data)
export const deleteClubCategory = (id) => request.delete(`/club/category/${id}`)

// ==================== 社团 ====================
export const pageClubs = (params) => request.get('/club/page', { params })
export const listClubs = () => request.get('/club/list')
export const getClub = (id) => request.get(`/club/${id}`)
export const createClub = (data) => request.post('/club', data)
export const updateClub = (data) => request.put('/club', data)
export const deleteClub = (id) => request.delete(`/club/${id}`)
export const myClubs = () => request.get('/club/mine')
export const joinedClubs = (params) => request.get('/club/joined', { params })
export const joinedClubCount = () => request.get('/club/joined/count')
export const listClubMembers = (id, params) => request.get(`/club/${id}/members`, { params })
// 提交入社申请（data 可带 applyRemark 申请理由，非必填）
export const joinClub = (id, data) => request.post(`/club/${id}/join`, data || {})
export const quitClub = (id) => request.post(`/club/${id}/quit`)
export const removeClubMember = (id, userId) => request.delete(`/club/${id}/members/${userId}`)

// ==================== 入社申请审核 ====================
// 申请分页：clubId / status(0待审核 1已通过 2已拒绝) / current / size
export const applyPage = (params) => request.get('/club/apply/page', { params })
// 审核申请：{ result: 1通过 2拒绝, remark }
export const auditApply = (applyId, data) => request.post(`/club/apply/${applyId}/audit`, data)
// 某社团某状态的申请数
export const clubApplyCount = (clubId, status = 0) =>
  request.get(`/club/${clubId}/apply/count`, { params: { status } })
// 当前用户对某社团的最近一条申请（无则 data 为 null）
export const myClubApply = (clubId) => request.get(`/club/${clubId}/apply/my`)

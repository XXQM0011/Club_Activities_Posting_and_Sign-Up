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
export const joinClub = (id) => request.post(`/club/${id}/join`)
export const quitClub = (id) => request.post(`/club/${id}/quit`)
export const removeClubMember = (id, userId) => request.delete(`/club/${id}/members/${userId}`)

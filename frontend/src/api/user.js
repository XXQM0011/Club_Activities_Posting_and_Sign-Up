import request from '@/utils/request'

// ==================== 用户管理 ====================
export const pageUsers = (params) => request.get('/user/page', { params })
export const getUser = (id) => request.get(`/user/${id}`)
export const saveUser = (data) => request.post('/user', data)
export const deleteUser = (id) => request.delete(`/user/${id}`)
export const updateUserStatus = (id, status) =>
  request.put(`/user/${id}/status`, null, { params: { status } })
export const resetUserPassword = (id) => request.put(`/user/${id}/reset-password`)
export const bindUserRoles = (id, data) => request.put(`/user/${id}/roles`, data)
export const listRoles = () => request.get('/user/roles')
export const listPermissions = () => request.get('/user/permissions')
export const updateRolePermissions = (roleId, data) =>
  request.put(`/user/roles/${roleId}/permissions`, data)

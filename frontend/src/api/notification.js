import request from '@/utils/request'

// ==================== 站内通知 ====================
// 分页查询通知：category 1校级 2社团 3活动 4管理；isRead 0未读 1已读
export const pageNotifications = (params) => request.get('/notification/page', { params })
// 未读数统计：{ total, school, club, activity, manage }
export const getUnreadCount = () => request.get('/notification/unread-count')
// 最近未读通知（首页弹窗用）
export const latestUnread = (limit = 5) =>
  request.get('/notification/latest-unread', { params: { limit } })
// 标记单条已读
export const readNotification = (id) => request.post(`/notification/${id}/read`)
// 全部已读（category 可选，不传表示全部）
export const readAllNotifications = (category) =>
  request.post('/notification/read-all', null, {
    params: category === null || category === undefined || category === '' ? {} : { category },
  })
// 通知分类（含可见角色）
export const listNoticeCategories = () => request.get('/notification/categories')

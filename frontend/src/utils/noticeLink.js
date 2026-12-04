// ==================== 通知跳转映射 ====================
// 严格按接口契约 2.3 节 linkType → 前端路由映射表实现。
// 返回值：路由 path 字符串；返回 '' 表示不跳转（只标已读）。

/**
 * 根据通知的 linkType / linkId 计算目标路由
 * @param {string} linkType 跳转类型
 * @param {number|string} linkId 跳转业务 ID
 * @param {{ isAdmin?: boolean, isLeader?: boolean }} role 当前用户角色
 * @returns {string} 目标路由（含 query），无跳转时返回空串
 */
export function resolveNoticeLink(linkType, linkId, role = {}) {
  const { isAdmin = false, isLeader = false } = role
  const id = linkId === null || linkId === undefined ? '' : linkId
  if (!linkType || id === '') return ''

  switch (linkType) {
    // 负责人收到学生入社申请 → 打开该社团抽屉的「入社申请」tab
    case 'club_apply_audit':
      return `/leader/clubs?applyClubId=${id}`
    // 学生收到入社审核结果 → 我的社团
    case 'club_apply_result':
      return '/my/clubs'
    // 活动审核：管理员去审核页，负责人回我的活动
    case 'activity_audit':
      return isAdmin ? '/admin/audit' : '/leader/activities'
    // 负责人收到报名申请
    case 'signup_audit':
      return `/leader/signups/${id}`
    // 学生收到报名审核结果
    case 'signup_result':
      return '/my/signups'
    // 学生收到发起签到通知 → 活动详情
    case 'checkin_start':
      return `/activities/${id}`
    // 系统公告
    case 'notice':
      return `/notices/${id}`
    // 社团
    case 'club':
      return `/clubs/${id}`
    // 活动
    case 'activity':
      return `/activities/${id}`
    default:
      return ''
  }
}

// 分类配色与图标（列表左侧色点/图标用）
export const CATEGORY_STYLE = {
  1: { color: '#409eff', bg: '#ecf5ff', icon: 'Bell', text: '校级通知' },
  2: { color: '#67c23a', bg: '#f0f9eb', icon: 'OfficeBuilding', text: '社团通知' },
  3: { color: '#e6a23c', bg: '#fdf6ec', icon: 'Calendar', text: '活动通知' },
  4: { color: '#f56c6c', bg: '#fef0f0', icon: 'Stamp', text: '管理通知' },
}

/**
 * 获取分类的样式配置（未知分类回退为灰色）
 */
export function categoryStyle(code) {
  return CATEGORY_STYLE[code] || { color: '#909399', bg: '#f4f4f5', icon: 'ChatDotRound', text: '通知' }
}

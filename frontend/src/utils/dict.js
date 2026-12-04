// 活动状态：0草稿 1待审核 2已驳回 3报名中 4进行中 5已结束 6已取消 7审核不通过
// 2 已驳回：负责人可修改后重新提交；7 审核不通过：终态，不可修改、不可重新提交
export const ACTIVITY_STATUS = {
  0: { text: '草稿', type: 'info' },
  1: { text: '待审核', type: 'warning' },
  2: { text: '已驳回', type: 'warning' },
  3: { text: '报名中', type: 'success' },
  4: { text: '进行中', type: 'primary' },
  5: { text: '已结束', type: 'info' },
  6: { text: '已取消', type: 'danger' },
  7: { text: '审核不通过', type: 'danger' },
}

// 报名状态：0待审核 1已通过 2已取消 3候补中 4已拒绝
export const SIGNUP_STATUS = {
  0: { text: '待审核', type: 'warning' },
  1: { text: '已通过', type: 'success' },
  2: { text: '已取消', type: 'info' },
  3: { text: '候补中', type: 'primary' },
  4: { text: '已拒绝', type: 'danger' },
}

// 签到状态：0未签到 1已签到 2异常补签
export const CHECKIN_STATUS = {
  0: { text: '未签到', type: 'info' },
  1: { text: '已签到', type: 'success' },
  2: { text: '补签', type: 'warning' },
}

// 签到记录类型：1二维码签到 2人工补签 3无条件签到 4签到码签到
export const CHECKIN_TYPE = {
  1: '扫码签到',
  2: '人工补签',
  3: '无条件签到',
  4: '签到码签到',
}

// 签到方式：1无条件签到 2签到码签到 3二维码签到
export const CHECKIN_MODE = {
  1: { text: '无条件签到', type: 'success', desc: '学生点击签到按钮即可完成，无需凭证' },
  2: { text: '签到码签到', type: 'primary', desc: '学生需输入负责人设置的签到码才能完成' },
  3: { text: '二维码签到', type: 'warning', desc: '学生需扫描负责人展示的二维码才能完成' },
}

// 公告类型：1系统公告 2社团通知
export const NOTICE_TYPE = {
  1: '系统公告',
  2: '社团通知',
}

// 公告状态：0草稿 1已发布 2已下线
export const NOTICE_STATUS = {
  0: { text: '草稿', type: 'info' },
  1: { text: '已发布', type: 'success' },
  2: { text: '已下线', type: 'info' },
}

// 用户状态：1正常 0禁用
export const USER_STATUS = {
  1: { text: '正常', type: 'success' },
  0: { text: '禁用', type: 'danger' },
}

// 角色中文名
export const ROLE_TEXT = {
  ADMIN: '管理员',
  LEADER: '社团负责人',
  STUDENT: '学生',
}

export function statusText(map, value, defaultText = '未知') {
  const item = map[value]
  if (!item) return defaultText
  return typeof item === 'string' ? item : item.text
}

export function statusType(map, value) {
  const item = map[value]
  if (!item || typeof item === 'string') return 'info'
  return item.type || 'info'
}

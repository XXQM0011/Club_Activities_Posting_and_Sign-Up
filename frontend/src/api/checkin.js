import request from '@/utils/request'

/** 负责人查看签到会话（含二维码/签到码/统计） */
export function getCheckinCode(activityId) {
  return request.get(`/checkin/code/${activityId}`)
}

/** 发起签到（自选方式 + 持续时长） */
export function startCheckin(activityId, data) {
  return request.post(`/checkin/start/${activityId}`, data)
}

/** 结束签到 */
export function stopCheckin(activityId) {
  return request.post(`/checkin/stop/${activityId}`)
}

/** 当前登录用户在某活动的签到状态（学生端） */
export function getCheckinSession(activityId) {
  return request.get(`/checkin/session/${activityId}`)
}

/** 学生签到：无条件签到只传 activityId；签到码/二维码签到带 code */
export function doCheckin(data) {
  return request.post('/checkin', data)
}

/** 上传签到二维码图片，由后端识别出活动ID与签到码 */
export function decodeCheckinQr(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/checkin/decode-qr', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** 负责人人工补签 */
export function manualCheckin(signupId, remark) {
  return request.post(`/checkin/manual/${signupId}`, null, { params: { remark } })
}

/** 我的签到记录 */
export function myCheckins(params) {
  return request.get('/checkin/my', { params })
}

/** 某活动签到记录 */
export function activityCheckins(activityId, params) {
  return request.get(`/checkin/activity/${activityId}`, { params })
}

/** 某活动未签到名单 */
export function uncheckedList(activityId) {
  return request.get(`/checkin/activity/${activityId}/unchecked`)
}

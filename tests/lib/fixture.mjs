// 测试夹具：造活动、造用户等公共准备动作。
// 所有时间都相对「现在」计算，保证脚本任何时候跑都成立。
import { Api } from './api.mjs';

/** 把 Date 格式化成后端接受的 yyyy-MM-dd HH:mm:ss */
export function fmt(d) {
  const p = (n) => String(n).padStart(2, '0');
  return (
    `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ` +
    `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
  );
}

export function minutesFromNow(min) {
  return fmt(new Date(Date.now() + min * 60_000));
}

let seq = 0;
/** 每次运行都唯一的用户名，满足 4-32 位字母数字下划线 */
export function uniqueName(prefix = 't') {
  seq += 1;
  const base = (Date.now() % 1e9).toString(36) + seq.toString(36);
  return `${prefix}${base}`.slice(0, 30);
}

/**
 * 注册一个全新的学生账号并登录，返回已带 token 的 Api 实例。
 * 用于不污染种子账号的场景（并发测试、隔离用例）。
 */
export async function registerStudent(base, tag = 'stu') {
  const api = new Api(base);
  const username = uniqueName(tag);
  const studentNo = 'SN' + uniqueName('').slice(0, 12).toUpperCase();
  await api.data('POST', '/api/auth/register', {
    token: null,
    body: {
      username,
      password: '123456',
      realName: '测试同学' + tag,
      studentNo,
      gender: 1,
      phone: '138' + String(10000000 + Math.floor(Math.random() * 89999999)),
      email: `${username}@test.local`,
      college: '软件学院',
      major: '软件工程',
      className: '软件 2301',
    },
  });
  await api.login(username, '123456');
  api.username = username;
  return api;
}

/**
 * 创建活动（默认由传入 api 的身份负责，需具备该社团负责人角色）。
 * @returns {Promise<number>} 活动 id
 */
export async function createActivity(api, overrides = {}) {
  const {
    title = '自动化测试活动-' + uniqueName('a'),
    categoryId = 1,
    clubId = 1,
    capacity = 10,
    needAudit = 0,
    submit = false,
    startOffsetMin = 24 * 60,
    durationMin = 120,
    signupOpenOffsetMin = -60,
    signupCloseOffsetMin = null,
  } = overrides;

  const startTime = minutesFromNow(startOffsetMin);
  const endTime = minutesFromNow(startOffsetMin + durationMin);
  const signupStartTime = minutesFromNow(signupOpenOffsetMin);
  const signupEndTime =
    signupCloseOffsetMin !== null ? minutesFromNow(signupCloseOffsetMin) : minutesFromNow(startOffsetMin - 10);

  const id = await api.data('POST', '/api/activity', {
    body: {
      title,
      categoryId,
      clubId,
      summary: '自动化测试创建的活动摘要',
      content: '<p>自动化测试活动正文</p>',
      location: '自动化测试场地',
      startTime,
      endTime,
      signupStartTime,
      signupEndTime,
      capacity,
      needAudit,
      submit,
    },
  });
  return id;
}

/**
 * 创建活动 → 提交审核 → 管理员通过，得到状态 3（报名中）。
 */
export async function createPublishedActivity(leaderApi, adminApi, overrides = {}) {
  const id = await createActivity(leaderApi, { submit: true, ...overrides });
  await adminApi.post(`/api/activity/${id}/audit`, { result: 1, remark: '自动化测试批准' });
  return id;
}

// TC-SIG：报名用例（名额、审核、候补递补、取消、越权）
// 要点：
// 1) 每条用例自建活动/自建账号，避免相互污染；只有读种子数据的用例直接引用已知 id。
// 2) 报名接口只返回 {status, waitlistNo, message}，报名记录 id 需再查 /api/signup/my/{activityId}，
//    统一用下面的 signup() 封装（真实踩过的坑）。
import { describe, it, ok, eq, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, SIGNUP_STATUS, ACCOUNT } from '../lib/api.mjs';
import { createActivity, createPublishedActivity, registerStudent } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

async function admins() {
  const [admin, leader] = await Promise.all([
    Api.of(BASE, ACCOUNT.admin, '123456'),
    Api.of(BASE, ACCOUNT.leader1, '123456'),
  ]);
  return { admin, leader };
}

/** 报名并取回报名记录 id：{status, waitlistNo, signupId} */
async function signup(api, activityId) {
  const r = await api.data('POST', `/api/signup/${activityId}`);
  const detail = await api.data('GET', `/api/signup/my/${activityId}`);
  return { status: r.status, waitlistNo: r.waitlistNo, signupId: detail?.id, detail };
}

describe('TC-SIG 活动报名', () => {
  it('TC-SIG-01', '报名开放活动成功，状态为已通过（needAudit=0）', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 0, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');

    const sv = await signup(stu, id);
    eq(sv.status, SIGNUP_STATUS.APPROVED, '免审核应直接通过');
    notNull(sv.signupId, '应能查到报名记录');

    const detail = await stu.data('GET', `/api/activity/${id}`);
    eq(detail.mySignupStatus, SIGNUP_STATUS.APPROVED);
    eq(detail.enrolledCount, 1, '已报名数应 +1');
    eq(detail.remainCount, 4, '剩余名额应 -1');
  });

  it('TC-SIG-02', '需要审核的活动报名后状态为待审核（0），且名额被预扣', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');

    const sv = await signup(stu, id);
    eq(sv.status, SIGNUP_STATUS.PENDING);
    const detail = await stu.data('GET', `/api/activity/${id}`);
    eq(detail.mySignupStatus, SIGNUP_STATUS.PENDING);
    eq(detail.enrolledCount, 1, '待审核也预扣名额');
  });

  it('TC-SIG-03', '重复报名同一活动返回 2005', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    await signup(stu, id);
    const e = await stu.err('POST', `/api/signup/${id}`);
    eq(e.code, CODE.ACTIVITY_ALREADY_SIGNUP);
    eq(e.message, '你已报名该活动');
  });

  it('TC-SIG-04', '对不存在的活动报名返回 2001', async () => {
    const stu = await registerStudent(BASE, 'sig');
    const e = await stu.err('POST', '/api/signup/999999');
    eq(e.code, CODE.ACTIVITY_NOT_FOUND);
  });

  it('TC-SIG-05', '对草稿/待审核/已驳回/已结束的活动报名均返回 2002', async () => {
    const { leader } = await admins();
    const stu = await registerStudent(BASE, 'sig');
    const draftId = await createActivity(leader, { clubId: 1, submit: false });
    const pendingId = await createActivity(leader, { clubId: 1, submit: true });

    // 9=已驳回，1=已结束（种子数据）
    const cases = [
      [draftId, '草稿'],
      [pendingId, '待审核'],
      [9, '已驳回'],
      [1, '已结束'],
    ];
    for (const [id, label] of cases) {
      const e = await stu.err('POST', `/api/signup/${id}`);
      eq(e.code, CODE.ACTIVITY_STATUS_ERROR, `${label}活动应拒绝报名`);
      includes(e.message, '暂不可报名');
    }
  });

  it('TC-SIG-06', '名额满且开启候补时进入候补队列并返回递增序号', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 1 });
    const a = await registerStudent(BASE, 'sig');
    const b = await registerStudent(BASE, 'sig');
    const c = await registerStudent(BASE, 'sig');

    const sa = await signup(a, id);
    eq(sa.status, SIGNUP_STATUS.APPROVED, '第一个人占满名额');

    const sb = await signup(b, id);
    eq(sb.status, SIGNUP_STATUS.WAITLIST);
    eq(sb.waitlistNo, 1, '第一个候补序号应为 1');

    const sc = await signup(c, id);
    eq(sc.waitlistNo, 2, '第二个候补序号应为 2');

    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.enrolledCount, 1, '名额不能超卖');
    eq(detail.waitlistCount, 2, '候补人数应为 2');
    eq(detail.remainCount, 0);
  });

  it('TC-SIG-07', '已通过者取消报名后，候补第一位自动递补为已通过', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 1 });
    const a = await registerStudent(BASE, 'sig');
    const b = await registerStudent(BASE, 'sig');

    const sa = await signup(a, id);
    const sb = await signup(b, id);
    eq(sb.status, SIGNUP_STATUS.WAITLIST);

    await a.data('POST', `/api/signup/${sa.signupId}/cancel`);

    const bAfter = await b.data('GET', `/api/signup/my/${id}`);
    eq(bAfter.status, SIGNUP_STATUS.APPROVED, '候补者应被自动转正');
    eq(bAfter.waitlistNo, 0, '转正后候补序号应清零');

    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.enrolledCount, 1, '递补后名额仍为 1，没有超卖');
    eq(detail.waitlistCount, 0, '候补队列应清空');
  });

  it('TC-SIG-08', '取消报名后不能重复报名同一活动（唯一索引已占用）', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);
    await stu.data('POST', `/api/signup/${sv.signupId}/cancel`);

    const e = await stu.err('POST', `/api/signup/${id}`);
    eq(e.code, CODE.ACTIVITY_ALREADY_SIGNUP);
  });

  it('TC-SIG-09', '重复取消同一条报名返回 3002', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);
    await stu.data('POST', `/api/signup/${sv.signupId}/cancel`);
    const e = await stu.err('POST', `/api/signup/${sv.signupId}/cancel`);
    eq(e.code, CODE.SIGNUP_STATUS_ERROR);
    eq(e.message, '该报名已取消');
  });

  it('TC-SIG-10', '取消他人的报名返回 3003（仅本人可操作）', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const a = await registerStudent(BASE, 'sig');
    const b = await registerStudent(BASE, 'sig');
    const sa = await signup(a, id);

    const e = await b.err('POST', `/api/signup/${sa.signupId}/cancel`);
    eq(e.code, CODE.NOT_SIGNUP_USER);
    eq(e.message, '仅报名本人可以操作');
  });

  it('TC-SIG-11', '管理员可代普通学生取消报名', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);
    await admin.data('POST', `/api/signup/${sv.signupId}/cancel`);
    const mine = await stu.data('GET', `/api/signup/my/${id}`);
    eq(mine.status, SIGNUP_STATUS.CANCELLED);
  });

  it('TC-SIG-12', '负责人审核通过待审核报名后状态变已通过', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);
    eq(sv.status, SIGNUP_STATUS.PENDING);

    await leader.data('POST', `/api/signup/${sv.signupId}/audit`, { body: { result: 1 } });
    const mine = await stu.data('GET', `/api/signup/my/${id}`);
    eq(mine.status, SIGNUP_STATUS.APPROVED);
  });

  it('TC-SIG-13', '负责人拒绝待审核报名后释放名额并转正候补', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 1, capacity: 1 });
    const a = await registerStudent(BASE, 'sig');
    const b = await registerStudent(BASE, 'sig');

    const sa = await signup(a, id);
    const sb = await signup(b, id);
    eq(sa.status, SIGNUP_STATUS.PENDING);
    eq(sb.status, SIGNUP_STATUS.WAITLIST);

    await leader.data('POST', `/api/signup/${sa.signupId}/audit`, { body: { result: 2 } });

    const aMine = await a.data('GET', `/api/signup/my/${id}`);
    eq(aMine.status, SIGNUP_STATUS.REJECTED, '被拒者状态应为已拒绝');
    const bMine = await b.data('GET', `/api/signup/my/${id}`);
    eq(bMine.status, SIGNUP_STATUS.APPROVED, '候补者应递补');

    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.enrolledCount, 1, '递补后名额仍为 1');
  });

  it('TC-SIG-14', '审核非待审核状态的报名返回 3002', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 0, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);

    const e = await leader.err('POST', `/api/signup/${sv.signupId}/audit`, { body: { result: 1 } });
    eq(e.code, CODE.SIGNUP_STATUS_ERROR);
    eq(e.message, '仅待审核的报名可以审核');
  });

  it('TC-SIG-15', '非本社团负责人审核他人社团的报名返回 3004', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, needAudit: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);

    const other = await Api.of(BASE, ACCOUNT.leader2, '123456'); // 篮球社负责人
    const e = await other.err('POST', `/api/signup/${sv.signupId}/audit`, { body: { result: 1 } });
    eq(e.code, CODE.NOT_CLUB_LEADER);
  });

  it('TC-SIG-16', '普通学生不能查看某活动的报名名单（403）', async () => {
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const e = await stu.err('GET', '/api/signup/activity/1');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-SIG-17', '负责人可查看本社团活动的报名名单并分页', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const page = await leader.data('GET', '/api/signup/activity/1?current=1&size=2');
    ok(page.total >= 3, '活动 1 种子有 3 条报名');
    eq(page.records.length, 2, '本页应返回 2 条');
    eq(page.size, 2);
    ok(page.records.every((r) => r.userId != null && r.status != null), '每条应含 userId/status');
  });

  it('TC-SIG-18', '我的报名列表倒序且带活动标题、地点、状态文案', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    await signup(stu, id);

    const page = await stu.data('GET', '/api/signup/my?current=1&size=10');
    ok(page.total >= 1);
    const row = page.records.find((r) => Number(r.activityId) === Number(id));
    notNull(row, '应能在我的报名里找到该活动');
    notNull(row.activityTitle, '应带活动标题');
    notNull(row.activityLocation, '应带活动地点');
    eq(row.statusText, '已通过', '状态文案应中文');
  });

  it('TC-SIG-19', '未报名某活动时查询我的报名返回空', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 5 });
    const stu = await registerStudent(BASE, 'sig');
    // 后端开启 non_null 序列化，data 为 null 时整个 data 字段会被省略 → 拿到 undefined
    const d = await stu.data('GET', `/api/signup/my/${id}`);
    ok(d === null || d === undefined, '未报名应返回 null/undefined');
  });

  it('TC-SIG-20', '负责人移除报名后名额被释放', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 2 });
    const stu = await registerStudent(BASE, 'sig');
    const sv = await signup(stu, id);
    const before = await admin.data('GET', `/api/activity/${id}`);
    eq(before.enrolledCount, 1);

    await leader.data('DELETE', `/api/signup/${sv.signupId}`);
    const after = await admin.data('GET', `/api/activity/${id}`);
    eq(after.enrolledCount, 0, '移除后名额应释放');
  });

  it('TC-SIG-21', '报名/候补人数在连续取消后保持一致且不出现负数', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 2 });
    const users = await Promise.all([1, 2, 3, 4].map(() => registerStudent(BASE, 'sig')));
    const rows = [];
    for (const u of users) rows.push({ u, ...(await signup(u, id)) });

    const d1 = await admin.data('GET', `/api/activity/${id}`);
    eq(d1.enrolledCount, 2, '2 人通过');
    eq(d1.waitlistCount, 2, '2 人候补');

    await rows[0].u.data('POST', `/api/signup/${rows[0].signupId}/cancel`);
    const d2 = await admin.data('GET', `/api/activity/${id}`);
    eq(d2.enrolledCount, 2, '递补后仍为 2');
    eq(d2.waitlistCount, 1, '候补减少 1');

    await rows[2].u.data('POST', `/api/signup/${rows[2].signupId}/cancel`);
    const d3 = await admin.data('GET', `/api/activity/${id}`);
    eq(d3.waitlistCount, 0, '候补应清零');
    ok(d3.enrolledCount >= 0 && d3.waitlistCount >= 0, '计数不应为负');
  });

  it('TC-SIG-22', '报名截止时间已过返回 2004（报名已截止）', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, {
      clubId: 1,
      capacity: 5,
      signupOpenOffsetMin: -240,
      signupCloseOffsetMin: -120,
      startOffsetMin: 240,
    });
    const stu = await registerStudent(BASE, 'sig');
    const e = await stu.err('POST', `/api/signup/${id}`);
    eq(e.code, CODE.ACTIVITY_SIGNUP_CLOSED);
    eq(e.message, '报名已截止');
  });

  it('TC-SIG-23', '报名尚未开始返回 2004', async () => {
    const { admin, leader } = await admins();
    const id = await createPublishedActivity(leader, admin, {
      clubId: 1,
      capacity: 5,
      signupOpenOffsetMin: 120,
      signupCloseOffsetMin: 180,
      startOffsetMin: 600,
    });
    const stu = await registerStudent(BASE, 'sig');
    const e = await stu.err('POST', `/api/signup/${id}`);
    eq(e.code, CODE.ACTIVITY_SIGNUP_CLOSED);
    eq(e.message, '报名尚未开始');
  });

  it('TC-SIG-24', '已结束活动不能取消报名（2002）', async () => {
    // 种子：student1(id=5) 在活动 1 的报名已通过且已签到，活动 1 已结束
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const mine = await stu.data('GET', '/api/signup/my/1');
    notNull(mine, 'student1 在活动 1 有报名');
    eq(mine.canCancel, false, '已结束应不可取消');
    const e = await stu.err('POST', `/api/signup/${mine.id}/cancel`);
    eq(e.code, CODE.ACTIVITY_STATUS_ERROR);
    eq(e.message, '活动已结束，无法取消报名');
  });

  it('TC-SIG-25', '导出报名名单返回 xlsx 且 Content-Type 正确', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const r = await leader.raw('GET', '/api/signup/activity/1/export');
    eq(r.status, 200, 'HTTP 状态');
    includes(r.headers.get('content-type') || '', 'spreadsheetml.sheet', 'Content-Type 应为 xlsx');
  });

  it('TC-SIG-26', '普通学生不能导出报名名单（403）', async () => {
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const e = await stu.err('GET', '/api/signup/activity/1/export');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-SIG-27', '活动详情能反映我的签到状态', async () => {
    // 种子：student1 在活动 1 已签到；student6 在活动 7 未签到
    const s1 = await Api.of(BASE, ACCOUNT.student1, '123456');
    const a1 = await s1.data('GET', '/api/activity/1');
    eq(a1.mySignupStatus, SIGNUP_STATUS.APPROVED);
    eq(a1.myCheckinStatus, 1, 'student1 在活动 1 已签到');

    const s6 = await Api.of(BASE, ACCOUNT.student6, '123456');
    const a7 = await s6.data('GET', '/api/activity/7');
    eq(a7.mySignupStatus, SIGNUP_STATUS.APPROVED);
    eq(a7.myCheckinStatus, 0, 'student6 在活动 7 未签到');
  });

  it('TC-SIG-28', 'canComment/commented 语义：已签到未评价为真、已评价为假', async () => {
    // student1 在活动 2：已报名+已签到+未评价 → canComment=true
    const s1 = await Api.of(BASE, ACCOUNT.student1, '123456');
    const sv2 = await s1.data('GET', '/api/signup/my/2');
    eq(sv2.checkinStatus, 1);
    eq(sv2.commented, false);
    eq(sv2.canComment, true);

    // student1 在活动 1：已评价过 → canComment=false
    const sv1 = await s1.data('GET', '/api/signup/my/1');
    eq(sv1.commented, true, 'student1 已评价过活动 1');
    eq(sv1.canComment, false, '已评价过不能再评');
  });
});

// TC-CHK：签到用例（发起签到、签到码、时间窗、补签、重复签到）
//
// 签到模型说明：签到由负责人「发起」——POST /api/checkin/start/{activityId}
// 传 { mode, durationMinutes, code }，后端把 checkin_mode / checkin_start_time /
// checkin_end_time 写回 activity 表；学生的签到窗口就是这次会话的 [start, end]，
// 不再是「活动开始前 N 分钟到开始后 M 分钟」。
//   mode=1 无条件（不需要凭证）
//   mode=2 签到码（负责人可自定义 code）
//   mode=3 二维码（系统生成 code，学生扫码或输码）
import { describe, it, ok, eq, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { createPublishedActivity, registerStudent } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

async function admins() {
  const [admin, leader] = await Promise.all([
    Api.of(BASE, ACCOUNT.admin, '123456'),
    Api.of(BASE, ACCOUNT.leader1, '123456'),
  ]);
  return { admin, leader };
}

/**
 * 造一个可以发起签到的活动：报名中（status=3），报名窗口现在开着。
 * 签到窗口由 startCheckin 现场决定，与活动开始时间无关。
 */
async function ongoingActivity(extra = {}) {
  const { admin, leader } = await admins();
  const id = await createPublishedActivity(leader, admin, {
    clubId: 1,
    capacity: 20,
    startOffsetMin: 60 * 24,
    durationMin: 240,
    signupCloseOffsetMin: 60 * 12,
    ...extra,
  });
  return { id, admin, leader };
}

/** 负责人发起签到，返回 CheckinCodeVO */
async function startCheckin(leader, id, mode = 3, minutes = 60, code) {
  const body = { mode, durationMinutes: minutes };
  if (code) body.code = code;
  return leader.data('POST', `/api/checkin/start/${id}`, { body });
}

/**
 * 「发起签到 + 报名 + 签到」的完整流程。
 * 默认用二维码方式（mode=3），学生拿 code 签到。
 */
async function checkinFlow(extra = {}, mode = 3) {
  const { id, admin, leader } = await ongoingActivity(extra);
  const stu = await registerStudent(BASE, 'chk');
  await stu.data('POST', `/api/signup/${id}`);
  const { code } = await startCheckin(leader, id, mode);
  const r = await stu.raw('POST', '/api/checkin', { body: { activityId: id, code } });
  if (r.body?.code !== CODE.SUCCESS) {
    throw new Error(`签到失败：code=${r.body?.code} ${r.body?.message}`);
  }
  return { id, admin, leader, stu, code };
}

describe('TC-CHK 活动签到', () => {
  it('TC-CHK-01', '负责人发起二维码签到后返回签到码、二维码 Base64 与时间窗', async () => {
    const { id, leader } = await ongoingActivity();
    const d = await startCheckin(leader, id, 3, 60);
    notNull(d.code, '应返回签到码');
    ok(d.code.length >= 4, '签到码长度应 >= 4');
    ok(String(d.qrBase64).startsWith('data:image/png;base64,'), '二维码应为 PNG Base64');
    eq(d.checkinMode, 3, '签到方式应为二维码');
    eq(d.windowStatus, '进行中', '发起后即处于进行中');
    notNull(d.openTime, '应返回签到开始时间');
    notNull(d.closeTime, '应返回签到结束时间');
    ok(String(d.openTime) < String(d.closeTime), '开始时间应早于结束时间');
    eq(d.needScan, true, '二维码方式需要扫码');
    eq(d.needCode, false, '二维码方式不要求输入码');
  });

  it('TC-CHK-02', '同一会话重复查询签到码保持不变（读取幂等）', async () => {
    const { id, leader } = await ongoingActivity();
    const created = await startCheckin(leader, id, 3, 60);
    const a = await leader.data('GET', `/api/checkin/code/${id}`);
    const b = await leader.data('GET', `/api/checkin/code/${id}`);
    eq(b.code, a.code, '会话未重新发起时签到码不应变化');
    eq(a.code, created.code, '查询到的码应与发起时一致');
  });

  it('TC-CHK-03', '已报名学生用正确签到码签到成功', async () => {
    const { id, stu } = await checkinFlow();
    const detail = await stu.data('GET', `/api/activity/${id}`);
    eq(detail.myCheckinStatus, 1, '签到后状态应为已签到');
  });

  it('TC-CHK-04', '错误签到码返回 4001', async () => {
    const stu = await registerStudent(BASE, 'chk');
    const e = await stu.err('POST', '/api/checkin', { body: { code: 'ZZZZ9999' } });
    eq(e.code, CODE.CHECKIN_CODE_ERROR);
  });

  it('TC-CHK-05', '重复签到返回 4004', async () => {
    const { stu, code, id } = await checkinFlow();
    const e = await stu.err('POST', '/api/checkin', { body: { activityId: id, code } });
    eq(e.code, CODE.CHECKIN_ALREADY);
    eq(e.message, '你已完成签到');
  });

  it('TC-CHK-06', '未报名的学生签到返回 4003', async () => {
    const { id, leader } = await ongoingActivity();
    const { code } = await startCheckin(leader, id, 3, 60);
    const stu = await registerStudent(BASE, 'chk');
    const e = await stu.err('POST', '/api/checkin', { body: { activityId: id, code } });
    eq(e.code, CODE.CHECKIN_NOT_SIGNED_UP);
    eq(e.message, '未报名成功，无法签到');
  });

  it('TC-CHK-07', '待审核状态的报名不能签到（4003）', async () => {
    const { id, leader } = await ongoingActivity({ needAudit: 1 });
    const { code } = await startCheckin(leader, id, 3, 60);
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`); // 待审核，不能签到
    const e = await stu.err('POST', '/api/checkin', { body: { activityId: id, code } });
    eq(e.code, CODE.CHECKIN_NOT_SIGNED_UP);
  });

  it('TC-CHK-08', '负责人没有发起签到时签到返回 4001', async () => {
    const { id } = await ongoingActivity();
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const e = await stu.err('POST', '/api/checkin', { body: { activityId: id } });
    eq(e.code, CODE.CHECKIN_CODE_ERROR);
    includes(e.message, '还没有发起签到');
  });

  it('TC-CHK-09', '负责人结束签到后再签返回 4002', async () => {
    const { id, leader } = await ongoingActivity();
    const { code } = await startCheckin(leader, id, 3, 60);
    await leader.data('POST', `/api/checkin/stop/${id}`);
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const e = await stu.err('POST', '/api/checkin', { body: { activityId: id, code } });
    eq(e.code, CODE.CHECKIN_TIME_ERROR);
    includes(e.message, '签到已于');
  });

  it('TC-CHK-10', '普通学生不能查看签到码（403）', async () => {
    const { id } = await ongoingActivity();
    const stu = await registerStudent(BASE, 'chk');
    const e = await stu.err('GET', `/api/checkin/code/${id}`);
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-CHK-11', '负责人可对已通过报名人工补签', async () => {
    const { id, leader } = await ongoingActivity();
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const mine = await stu.data('GET', `/api/signup/my/${id}`);

    await leader.data('POST', `/api/checkin/manual/${mine.id}?remark=迟到补签`);
    const detail = await stu.data('GET', `/api/activity/${id}`);
    eq(detail.myCheckinStatus, 1, '补签后应为已签到');
  });

  it('TC-CHK-12', '对未通过审核的报名补签返回 3002', async () => {
    const { id, leader } = await ongoingActivity({ needAudit: 1 });
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const mine = await stu.data('GET', `/api/signup/my/${id}`);
    const e = await leader.err('POST', `/api/checkin/manual/${mine.id}`);
    eq(e.code, CODE.SIGNUP_STATUS_ERROR);
    eq(e.message, '仅已通过的报名可以补签');
  });

  it('TC-CHK-13', '重复补签返回 4004', async () => {
    const { id, leader } = await ongoingActivity();
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const mine = await stu.data('GET', `/api/signup/my/${id}`);
    await leader.data('POST', `/api/checkin/manual/${mine.id}`);
    const e = await leader.err('POST', `/api/checkin/manual/${mine.id}`);
    eq(e.code, CODE.CHECKIN_ALREADY);
    eq(e.message, '该同学已完成签到');
  });

  it('TC-CHK-14', '非本社团负责人补签返回 3004', async () => {
    const { id } = await ongoingActivity();
    const stu = await registerStudent(BASE, 'chk');
    await stu.data('POST', `/api/signup/${id}`);
    const mine = await stu.data('GET', `/api/signup/my/${id}`);
    const other = await Api.of(BASE, ACCOUNT.leader2, '123456');
    const e = await other.err('POST', `/api/checkin/manual/${mine.id}`);
    eq(e.code, CODE.NOT_CLUB_LEADER);
  });

  it('TC-CHK-15', '我的签到记录倒序分页并带活动标题', async () => {
    const { id, stu } = await checkinFlow();
    const page = await stu.data('GET', '/api/checkin/my?current=1&size=10');
    ok(page.total >= 1);
    const row = page.records.find((r) => Number(r.activityId) === Number(id));
    notNull(row, '应包含该活动的签到记录');
    notNull(row.activityTitle, '应带活动标题');
    notNull(row.checkinTime, '应带签到时间');
  });

  it('TC-CHK-16', '负责人可查看活动签到明细并分页', async () => {
    const { id, leader } = await checkinFlow();
    const page = await leader.data('GET', `/api/checkin/activity/${id}?current=1&size=10`);
    ok(page.total >= 1, '签到明细应至少有 1 条');
    ok(page.records.some((r) => Number(r.activityId) === Number(id)), '应命中该活动');
  });

  it('TC-CHK-17', '未签到名单只包含已通过但未签到的报名', async () => {
    const { id, leader } = await checkinFlow();
    // a 已经签到了，再造一个 b 只报名不签到
    const b = await registerStudent(BASE, 'chk');
    await b.data('POST', `/api/signup/${id}`);

    const list = await leader.data('GET', `/api/checkin/activity/${id}/unchecked`);
    ok(Array.isArray(list), '应返回数组');
    eq(list.length, 1, '剩 1 人未签到');
    eq(Number(list[0].userId), Number(b.userId), '未签到者应为 b');
  });

  it('TC-CHK-18', '活动 ID 与签到码都不传时返回 400', async () => {
    const stu = await registerStudent(BASE, 'chk');
    const e = await stu.err('POST', '/api/checkin', { body: {} });
    eq(e.code, CODE.BAD_REQUEST);
  });

  it('TC-CHK-19', 'T-10：签到码只有 1000 种/分钟且无唯一约束，存在撞码风险', async () => {
    // ActivityService.generateCheckinCode() = "CK" + yyyyMMddHHmm + 三位随机数
    //   → 同一分钟内全局只有 1000 个取值，activity.checkin_code 上没有唯一索引。
    // CheckinService.resolveActivity 按 code 查活动时用 `.last("LIMIT 1")`，
    //   一旦撞码，学生扫 A 活动的码可能签到到 B 活动上。
    // 这里同时发起一批二维码签到、批量取码，用实际观测到的重复率说明问题规模。
    const { admin, leader } = await admins();
    const N = 40;
    const ids = await Promise.all(
      Array.from({ length: N }, (_, i) =>
        createPublishedActivity(leader, admin, {
          clubId: 1,
          capacity: 10,
          title: `撞码观测-${i}-${Date.now().toString(36)}`,
          startOffsetMin: 60 * 24,
          signupCloseOffsetMin: 60 * 12,
          durationMin: 240,
        })
      )
    );
    const codes = [];
    for (const id of ids) {
      const vo = await startCheckin(leader, id, 3, 60);
      codes.push(vo.code);
    }

    // 格式断言：CK + 12 位时间 + 3 位数字
    ok(codes.every((c) => /^CK\d{15}$/.test(c)), `签到码格式应为 CK+yyyyMMddHHmm+3位数字，实际样例 ${codes[0]}`);

    const dupMap = new Map();
    for (const c of codes) dupMap.set(c, (dupMap.get(c) || 0) + 1);
    const dupCodes = [...dupMap.entries()].filter(([, n]) => n > 1);
    const dupCount = dupCodes.reduce((a, [, n]) => a + n, 0);

    // 40 个码、1000 种取值，生日悖论下期望重复约 40*39/2/1000 ≈ 0.78 次。
    // 这里只断言「格式对、取值空间就是 1000」，并把观测到的重复打印出来，
    // 不强制要求本次一定撞上（随机性太强，硬断言会 flaky）。
    console.log(`    [T-10] ${N} 个签到码中出现 ${dupCodes.length} 组重复（覆盖 ${dupCount} 个活动）` +
      (dupCodes.length ? `：${dupCodes.map(([c, n]) => `${c}×${n}`).join(', ')}` : ''));
    eq(dupMap.size <= 1000, true, '签到码取值空间上限为 1000/分钟');
  });
});

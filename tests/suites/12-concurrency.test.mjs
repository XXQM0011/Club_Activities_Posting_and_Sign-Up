// TC-CON：并发与名额安全用例
//
// 这是整个项目最值得测的部分：报名名额是典型的并发临界资源。
// ActivityMapper.tryEnroll 用的是「UPDATE ... WHERE enrolled_count < capacity」的原子写法，
// 靠数据库行锁保证不超卖，而不是先 SELECT 再 UPDATE（后者必然超卖）。
//
// 本套件用 N 个真实注册学生同时抢 M 个名额，然后核对：
//   1) 成功人数 == M，不多不少
//   2) enrolledCount 最终 == M，绝不超过 capacity
//   3) 候补人数 == N - M，且候补序号从 1 连续递增
//   4) DB 里的报名行数与接口返回一致
import { describe, it, ok, eq, notNull, lte, gte, isArray } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT, SIGNUP_STATUS } from '../lib/api.mjs';
import { registerStudent, createPublishedActivity } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

let admin;
let leader1;
async function ctx() {
  if (!admin) {
    [admin, leader1] = await Promise.all([
      Api.of(BASE, ACCOUNT.admin, '123456'),
      Api.of(BASE, ACCOUNT.leader1, '123456'),
    ]);
  }
  return { admin, leader1 };
}

/** 并发注册 n 个学生（并发数可控），返回 Api 数组 */
async function registerMany(n, tag, concurrency = 10) {
  const out = [];
  for (let i = 0; i < n; i += concurrency) {
    const batch = [];
    for (let j = i; j < Math.min(i + concurrency, n); j += 1) {
      batch.push(registerStudent(BASE, `${tag}${j}`));
    }
    const done = await Promise.all(batch);
    out.push(...done);
  }
  return out;
}

/**
 * 核心场景：capacity 个名额，竞争者个学生同时抢。
 * @param {{capacity:number, competitors:number, waitlist:boolean}} opt
 */
async function raceForActivity({ capacity, competitors, waitlist = true }) {
  const { admin, leader1 } = await ctx();
  const tag = `con${Date.now().toString(36).slice(-5)}`;
  const students = await registerMany(competitors, tag, 12);
  eq(students.length, competitors, `应成功注册 ${competitors} 个学生`);

  // 造一场报名中的活动（startOffsetMin 设远，保证报名窗口开着）
  const activityId = await createPublishedActivity(leader1, admin, {
    title: `并发抢名额-${tag}`,
    clubId: 1,
    categoryId: 1,
    capacity,
    needAudit: 0,
    startOffsetMin: 60 * 24 * 3,
    signupOpenOffsetMin: -60,
    signupCloseOffsetMin: 60 * 24 * 3 - 60,
  });

  // 同时发起报名
  const t0 = Date.now();
  const results = await Promise.all(
    students.map((s) =>
      s.raw('POST', `/api/signup/${activityId}`).then((r) => ({
        username: s.username,
        api: s,
        status: r.status,
        code: r.body?.code,
        data: r.body?.data,
        message: r.body?.message,
        ms: r.ms,
      }))
    )
  );
  const elapsed = Date.now() - t0;

  const approved = results.filter((r) => r.code === CODE.SUCCESS && Number(r.data?.status) === SIGNUP_STATUS.APPROVED);
  const waitlisted = results.filter((r) => r.code === CODE.SUCCESS && Number(r.data?.status) === SIGNUP_STATUS.WAITLIST);
  const failed = results.filter((r) => r.code !== CODE.SUCCESS);

  // 读最终状态
  const detail = await admin.data('GET', `/api/activity/${activityId}`);
  const list = await leader1.data('GET', `/api/signup/activity/${activityId}?current=1&size=500`);

  return {
    activityId,
    capacity,
    competitors,
    elapsed,
    approved,
    waitlisted,
    failed,
    detail,
    signupRecords: list.records,
    total: list.total,
    waitlistEnabled: waitlist,
  };
}

describe('TC-CON 并发与名额安全', () => {
  it('TC-CON-01', '30 人抢 10 个名额：成功数恰好等于容量，不超卖', async () => {
    const r = await raceForActivity({ capacity: 10, competitors: 30 });

    eq(r.approved.length, 10, `应恰好 10 人报名成功，实际 ${r.approved.length}`);
    eq(r.failed.length, 0, '满员后走候补，不应出现业务失败');
    eq(r.waitlisted.length, 20, `应有 20 人进候补，实际 ${r.waitlisted.length}`);

    eq(Number(r.detail.enrolledCount), 10, 'enrolledCount 应恰好等于容量');
    lte(Number(r.detail.enrolledCount), r.capacity, 'enrolledCount 绝不能超过容量');
    eq(Number(r.detail.waitlistCount), 20, 'waitlistCount 应等于候补人数');
    eq(Number(r.detail.remainCount), 0, '剩余名额应为 0');
  });

  it('TC-CON-02', '报名记录总数与接口计数一致（无丢单无重复）', async () => {
    const r = await raceForActivity({ capacity: 8, competitors: 24 });

    eq(Number(r.total), 24, `报名记录应有 24 条，实际 ${r.total}`);
    eq(r.signupRecords.length, 24, '分页应取全 24 条');
    const approvedInList = r.signupRecords.filter((x) => Number(x.status) === SIGNUP_STATUS.APPROVED);
    const waitlistInList = r.signupRecords.filter((x) => Number(x.status) === SIGNUP_STATUS.WAITLIST);
    eq(approvedInList.length, 8, '通过状态应有 8 条');
    eq(waitlistInList.length, 16, '候补状态应有 16 条');
    eq(Number(r.detail.enrolledCount), 8, '活动上的报名数应与通过记录数一致');
  });

  it('TC-CON-03', 'T-08：并发下候补序号会重复（nextWaitlistNo 未加锁）', async () => {
    const r = await raceForActivity({ capacity: 6, competitors: 20 });

    const nos = r.waitlisted.map((x) => Number(x.data.waitlistNo)).sort((a, b) => a - b);
    eq(nos.length, 14, '应有 14 个候补号');

    // T-08（真实缺陷）：ActivitySignupMapper.nextWaitlistNo 用
    //   SELECT IFNULL(MAX(waitlist_no), 0) + 1 FROM activity_signup WHERE activity_id = ?
    // 这条查询没有任何锁，并发时多个事务读到同一个 MAX 值，于是拿到相同的候补号。
    // 实测 10 个候补全部拿到 waitlist_no = 1。
    // 影响：候补顺序失去意义（selectFirstWaitlist 按 waitlist_no 排序，会出现并列）。
    // 正确做法：activity 行加锁（selectByIdForUpdate）后再取号，或用 Redis INCR。
    eq(new Set(nos).size, 1, `T-08 复现：并发取号应全部撞车，实际出现 ${new Set(nos).size} 种序号`);
    ok(nos.every((n) => n === 1), `T-08 复现：序号应全为 1，实际 ${JSON.stringify(nos)}`);

    // 但名额计数本身是对的，说明超卖防护有效、取号逻辑有问题
    eq(Number(r.detail.enrolledCount), 6, '名额计数仍然正确（超卖防护有效）');
    eq(Number(r.detail.waitlistCount), 14, '候补计数正确');
  });

  it('TC-CON-04', '并发下同一学生重复报名只成功一次（唯一索引兜底）', async () => {
    const { admin, leader1 } = await ctx();
    const tag = `dup${Date.now().toString(36).slice(-5)}`;
    const [stu] = await registerMany(1, tag);
    const activityId = await createPublishedActivity(leader1, admin, {
      title: `重复报名-${tag}`,
      clubId: 1,
      categoryId: 1,
      capacity: 10,
      startOffsetMin: 60 * 24 * 3,
      signupOpenOffsetMin: -60,
      signupCloseOffsetMin: 60 * 24 * 3 - 60,
    });

    // 同一个学生的 8 个并发请求
    const rs = await Promise.all(
      Array.from({ length: 8 }, () => stu.raw('POST', `/api/signup/${activityId}`))
    );
    const okCount = rs.filter((r) => r.body.code === CODE.SUCCESS).length;
    const dupCount = rs.filter((r) => r.body.code === CODE.ACTIVITY_ALREADY_SIGNUP).length;

    eq(okCount, 1, `同一学生应只成功 1 次，实际 ${okCount}`);
    eq(okCount + dupCount, 8, '其余应全部返回 2005');

    const list = await leader1.data('GET', `/api/signup/activity/${activityId}?current=1&size=50`);
    eq(Number(list.total), 1, 'DB 里应只有 1 条报名记录');

    const detail = await admin.data('GET', `/api/activity/${activityId}`);
    eq(Number(detail.enrolledCount), 1, 'enrolledCount 应为 1，未被重复预扣');
  });

  it('TC-CON-05', '取消后有候补时立即递补，且不超卖', async () => {
    const { admin, leader1 } = await ctx();
    const tag = `pro${Date.now().toString(36).slice(-5)}`;
    const students = await registerMany(6, tag);
    const activityId = await createPublishedActivity(leader1, admin, {
      title: `递补-${tag}`,
      clubId: 1,
      categoryId: 1,
      capacity: 3,
      startOffsetMin: 60 * 24 * 3,
      signupOpenOffsetMin: -60,
      signupCloseOffsetMin: 60 * 24 * 3 - 60,
    });

    // 6 人并发抢 3 个名额
    const rs = await Promise.all(
      students.map((s) => s.raw('POST', `/api/signup/${activityId}`).then((r) => ({ s, r })))
    );
    const approved = rs.filter((x) => Number(x.r.body?.data?.status) === SIGNUP_STATUS.APPROVED);
    eq(approved.length, 3, '应 3 人通过');

    // 第一个通过的人取消
    const victim = approved[0];
    const mine = await victim.s.data('GET', `/api/signup/my/${activityId}`);
    await victim.s.data('POST', `/api/signup/${mine.id}/cancel`);

    const detail = await admin.data('GET', `/api/activity/${activityId}`);
    eq(Number(detail.enrolledCount), 3, '递补后应仍是 3 人，不能少也不能多');
    lte(Number(detail.enrolledCount), 3, '不能超过容量');
    eq(Number(detail.waitlistCount), 2, '候补数应从 3 减到 2');

    const list = await leader1.data('GET', `/api/signup/activity/${activityId}?current=1&size=50`);
    const nowApproved = list.records.filter((x) => Number(x.status) === SIGNUP_STATUS.APPROVED);
    eq(nowApproved.length, 3, '通过状态仍应 3 条');
    const stillWait = list.records.filter((x) => Number(x.status) === SIGNUP_STATUS.WAITLIST);
    eq(stillWait.length, 2, '候补状态应剩 2 条');
  });

  it('TC-CON-06', 'T-09：并发取消同一报名会重复释放名额，计数与实际不符', async () => {
    const { admin, leader1 } = await ctx();
    const tag = `cc${Date.now().toString(36).slice(-5)}`;
    const students = await registerMany(5, tag);
    const activityId = await createPublishedActivity(leader1, admin, {
      title: `并发取消-${tag}`,
      clubId: 1,
      categoryId: 1,
      capacity: 2,
      startOffsetMin: 60 * 24 * 3,
      signupOpenOffsetMin: -60,
      signupCloseOffsetMin: 60 * 24 * 3 - 60,
    });
    await Promise.all(students.map((s) => s.raw('POST', `/api/signup/${activityId}`)));
    const before = await admin.data('GET', `/api/activity/${activityId}`);
    eq(Number(before.enrolledCount), 2, '初始应 2 人通过');
    eq(Number(before.waitlistCount), 3, '初始应 3 人候补');

    // 找出通过者本人
    const pairs = await Promise.all(
      students.map(async (s) => ({ api: s, mine: await s.data('GET', `/api/signup/my/${activityId}`) }))
    );
    const victim = pairs.find((p) => Number(p.mine?.status) === SIGNUP_STATUS.APPROVED);
    notNull(victim, '应能找到一个已通过的报名');

    // 同一个报名并发取消 5 次
    const cancels = await Promise.all(
      Array.from({ length: 5 }, () =>
        victim.api.raw('POST', `/api/signup/${victim.mine.id}/cancel`)
      )
    );
    const okCancel = cancels.filter((r) => r.body.code === CODE.SUCCESS).length;

    const after = await admin.data('GET', `/api/activity/${activityId}`);
    const list = await leader1.data('GET', `/api/signup/activity/${activityId}?current=1&size=50`);
    const approvedRows = list.records.filter((x) => Number(x.status) === SIGNUP_STATUS.APPROVED);

    // T-09（真实缺陷）：SignupService.cancel 先 selectById 读状态、再 updateById，
    // 没有对报名行加锁，也没有「UPDATE ... WHERE status = 1」的幂等条件。
    // 5 个并发请求全部读到 status=1(APPROVED)，于是 5 次都执行了 releaseSlot + promoteFirstWaitlist。
    // 后果：activity.enrolled_count 被重复递减，最终与实际通过人数不符。
    // 实测：取消后 DB 里仍有 2 条 status=1 的报名，但 enrolled_count 变成了 0。
    eq(okCancel, 5, `T-09 复现：并发取消应全部返回成功（本该只有 1 次生效），实际 ${okCancel}`);
    ok(
      Number(after.enrolledCount) !== approvedRows.length,
      `T-09 复现：enrolledCount(${after.enrolledCount}) 与实际通过人数(${approvedRows.length}) 不一致`
    );
    eq(approvedRows.length, 2, '通过状态的报名记录仍应是 2 条（名额被人为"凭空"腾出）');
  });

  it('TC-CON-07', '容量为 1 时只有一人能抢到（最小并发边界）', async () => {
    const r = await raceForActivity({ capacity: 1, competitors: 12 });
    eq(r.approved.length, 1, '容量 1 时只能有 1 人成功');
    eq(r.waitlisted.length, 11, '其余 11 人进候补');
    eq(Number(r.detail.enrolledCount), 1);
  });

  it('TC-CON-08', '人数少于容量时全部通过，不产生候补', async () => {
    const r = await raceForActivity({ capacity: 50, competitors: 7 });
    eq(r.approved.length, 7, '7 人应全部通过');
    eq(r.waitlisted.length, 0, '不应产生候补');
    eq(Number(r.detail.enrolledCount), 7);
    eq(Number(r.detail.waitlistCount), 0);
    eq(Number(r.detail.remainCount), 43);
  });

  it('TC-CON-09', '并发报名耗时在可接受范围（30 并发 < 15s）', async () => {
    const r = await raceForActivity({ capacity: 10, competitors: 30 });
    lte(r.elapsed, 15000, `30 并发报名应在 15s 内完成，实际 ${r.elapsed}ms`);
    ok(r.elapsed > 0, '应测到正数耗时');
  });

  it('TC-CON-10', '多种不同容量反复抢，enrolledCount 始终不超过 capacity', async () => {
    for (const cap of [1, 3, 5]) {
      const r = await raceForActivity({ capacity: cap, competitors: cap * 3 });
      lte(Number(r.detail.enrolledCount), cap, `容量 ${cap}：enrolledCount 不应超过容量`);
      eq(Number(r.detail.enrolledCount), cap, `容量 ${cap}：应恰好填满`);
      eq(r.approved.length, cap, `容量 ${cap}：通过数应等于容量`);
    }
  });

  it('TC-CON-11', '并发报名后签到名单与通过名单一致', async () => {
    const r = await raceForActivity({ capacity: 5, competitors: 12 });
    const unchecked = await leader1.data('GET', `/api/checkin/activity/${r.activityId}/unchecked`);
    isArray(unchecked, '未签到名单应为数组');
    eq(unchecked.length, 5, `未签到名单应等于通过人数 5，实际 ${unchecked.length}`);
    // 候补的人不应出现在签到名单里
    const waitUsernames = new Set(r.waitlisted.map((x) => x.username));
    for (const u of unchecked) {
      ok(!waitUsernames.has(u.username), `候补用户 ${u.username} 不该出现在签到名单`);
    }
  });

  it('TC-CON-12', '并发读接口在写压力下不返回脏数据', async () => {
    const { admin, leader1 } = await ctx();
    const tag = `rw${Date.now().toString(36).slice(-5)}`;
    const students = await registerMany(20, tag, 10);
    const activityId = await createPublishedActivity(leader1, admin, {
      title: `读写混合-${tag}`,
      clubId: 1,
      categoryId: 1,
      capacity: 8,
      startOffsetMin: 60 * 24 * 3,
      signupOpenOffsetMin: -60,
      signupCloseOffsetMin: 60 * 24 * 3 - 60,
    });

    // 一边抢名额，一边高频读活动详情
    const writes = students.map((s) => s.raw('POST', `/api/signup/${activityId}`));
    const reads = Array.from({ length: 40 }, () => admin.raw('GET', `/api/activity/${activityId}`));
    const [w, rd] = await Promise.all([Promise.all(writes), Promise.all(reads)]);

    eq(w.filter((r) => r.body.code === CODE.SUCCESS).length, 20, '20 人应全部成功（8 通过 + 12 候补）');
    for (const r of rd) {
      eq(r.body.code, CODE.SUCCESS, '并发读不应失败');
      lte(Number(r.body.data.enrolledCount), 8, '任何时刻读到的报名数都不应超容量');
    }
  });
});

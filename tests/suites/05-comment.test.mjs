// TC-CMT：评价用例（前置条件、评分范围、匿名、回复、删除权限）
//
// 关于「可评价的活动」：
//   评价要求 活动已结束(status=5) + 报名已通过 + 已签到 + 未评价。
//   活动状态由 ActivityStatusTask 每 5 分钟推进，脚本里无法即时把新活动变成「已结束」；
//   而 ActivityService.validateTime 又强制 signupEnd <= startTime，
//   所以「已结束」的活动报名通道必然早已关闭，新注册的学生不可能补报名。
//
//   因此本套件依赖 tests/fixtures/01_fixture.sql 里的夹具活动 901~905：
//   已结束、6 名种子学生（user 5~10 = student1~student6）全部「已通过 + 已签到」、零评价，
//   共 6 × 5 = 30 个可评价额度。
//
// 注意：activity_comment 上有唯一索引 uk_comment_activity_user(activity_id,user_id)，
//   而删除评价是逻辑删除（deleted=1），唯一索引仍被占用 —— 所以「删掉再评一次」不可行，
//   一个额度只能用一次。下面用 takeSlot() 顺序领取额度，postComment() 撞到重复键时自动换下一个。
//   额度用完（约跑 5 轮）后重跑夹具即可：powershell -File tests/reset-fixture.ps1
import { describe, it, ok, eq, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { registerStudent } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

/** 夹具里的可评价活动（901~905 已结束 + 已签到 + 零评价） */
const FIXTURE_ACTIVITIES = [901, 902, 903, 904, 905];
const FIXTURE_STUDENTS = [
  ACCOUNT.student1,
  ACCOUNT.student2,
  ACCOUNT.student3,
  ACCOUNT.student4,
  ACCOUNT.student5,
  ACCOUNT.student6,
];

const apiCache = new Map();
async function apiOf(username) {
  if (!apiCache.has(username)) apiCache.set(username, await Api.of(BASE, username, '123456'));
  return apiCache.get(username);
}

async function admins() {
  const [admin, leader] = await Promise.all([apiOf(ACCOUNT.admin), apiOf(ACCOUNT.leader1)]);
  return { admin, leader };
}

/** 可评价额度池：(活动, 学生) 组合。首次使用时排除已被评价过的组合。 */
let poolCache = null;
async function buildPool(adminApi) {
  if (poolCache) return poolCache;
  const used = new Set();
  for (const aid of FIXTURE_ACTIVITIES) {
    const page = await adminApi.data('GET', `/api/comment/page?activityId=${aid}&current=1&size=200`);
    for (const c of page.records) used.add(`${aid}:${Number(c.userId)}`);
  }
  const pool = [];
  for (const aid of FIXTURE_ACTIVITIES) {
    for (const username of FIXTURE_STUDENTS) {
      const api = await apiOf(username);
      const key = `${aid}:${api.userId}`;
      if (!used.has(key)) pool.push({ activityId: aid, username, userId: api.userId, api });
    }
  }
  poolCache = { pool, cursor: 0 };
  return poolCache;
}

/** 领取一个可评价额度 */
async function takeSlot(adminApi) {
  const state = await buildPool(adminApi);
  if (state.cursor >= state.pool.length) {
    throw new Error(
      '可评价额度已用完（activity_comment 的唯一索引占位，逻辑删除不释放）。请先执行：powershell -NoProfile -File tests/reset-fixture.ps1'
    );
  }
  return state.pool[state.cursor++];
}

/**
 * 用下一个可用额度提交一条评价。
 * deleted 的评价仍占用唯一索引，所以撞到 500 时自动换下一个额度重试。
 * @returns {Promise<{activityId:number, id:number, api:Api}>}
 */
async function postComment(adminApi, body) {
  let lastErr = null;
  for (let i = 0; i < 8; i += 1) {
    const slot = await takeSlot(adminApi);
    const r = await slot.api.raw('POST', `/api/comment/${slot.activityId}`, { body });
    if (r.body && r.body.code === CODE.SUCCESS) {
      return { activityId: slot.activityId, id: r.body.data, api: slot.api };
    }
    if (r.body && r.body.code === CODE.ERROR) {
      lastErr = r.body; // 重复键 = 该额度已被逻辑删除的旧评价占用，换下一个
      continue;
    }
    throw new Error(`提交评价失败：${JSON.stringify(r.body)}`);
  }
  throw new Error(`连续 8 个额度都无法提交评价，最后一次：${JSON.stringify(lastErr)}`);
}

describe('TC-CMT 活动评价', () => {
  it('TC-CMT-01', '已签到且未评价的学生可提交评价，并出现在活动评价列表', async () => {
    const { admin } = await admins();
    const posted = await postComment(admin, {
      score: 5,
      content: '活动组织得非常好，收获很大！',
      anonymous: 0,
    });
    notNull(posted.id, '应返回评价 id');

    const list = await posted.api.data(
      'GET',
      `/api/comment/activity/${posted.activityId}?current=1&size=50`
    );
    ok(
      list.records.some((c) => Number(c.id) === Number(posted.id)),
      '刚提交的评价应出现在列表里'
    );
  });

  it('TC-CMT-02', '未结束的活动不能评价（5001）', async () => {
    // 夹具 907：status=4 进行中，6 名学生均已通过报名且已签到
    const stu = await apiOf(ACCOUNT.student1);
    const e = await stu.err('POST', '/api/comment/907', {
      body: { score: 5, content: '还没结束就来评价测试', anonymous: 0 },
    });
    eq(e.code, CODE.COMMENT_NOT_ALLOWED);
    eq(e.message, '活动尚未结束，结束后才能评价');
  });

  it('TC-CMT-03', '未报名已结束活动的人不能评价（5001）', async () => {
    // 全新注册的学生，对夹具活动 901 没有任何报名记录
    const stu = await registerStudent(BASE, 'cmt');
    const e = await stu.err('POST', '/api/comment/901', {
      body: { score: 5, content: '我没报名但想评价看看', anonymous: 0 },
    });
    eq(e.code, CODE.COMMENT_NOT_ALLOWED);
    eq(e.message, '仅报名成功的同学可以评价');
  });

  it('TC-CMT-04', '已报名但未签到的学生不能评价（5001）', async () => {
    // 夹具 906：已结束但 6 名学生都没签到
    const stu = await apiOf(ACCOUNT.student6);
    const e = await stu.err('POST', '/api/comment/906', {
      body: { score: 4, content: '没签到所以不允许评价', anonymous: 0 },
    });
    eq(e.code, CODE.COMMENT_NOT_ALLOWED);
    eq(e.message, '完成签到后才能评价');
  });

  it('TC-CMT-05', '重复评价同一活动返回 5002', async () => {
    const { admin } = await admins();
    const posted = await postComment(admin, {
      score: 4,
      content: '第一次评价，用来占位测试',
      anonymous: 0,
    });
    const e = await posted.api.err('POST', `/api/comment/${posted.activityId}`, {
      body: { score: 3, content: '再评一次应该被拦下来', anonymous: 0 },
    });
    eq(e.code, CODE.COMMENT_ALREADY);
    eq(e.message, '你已评价过该活动');
  });

  it('TC-CMT-06', '评分超出 1-5 被参数校验拦截', async () => {
    const stu = await apiOf(ACCOUNT.student2);
    for (const score of [0, 6, -1]) {
      const e = await stu.err('POST', '/api/comment/901', {
        body: { score, content: '评分越界测试内容', anonymous: 0 },
      });
      eq(e.code, CODE.BAD_REQUEST, `score=${score} 应被拦截`);
      includes(e.message, '评分');
    }
  });

  it('TC-CMT-07', '评价内容少于 5 个字被参数校验拦截', async () => {
    const stu = await apiOf(ACCOUNT.student2);
    const e = await stu.err('POST', '/api/comment/901', {
      body: { score: 5, content: '好', anonymous: 0 },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '评价内容');
  });

  it('TC-CMT-08', '匿名评价在列表中不暴露真实姓名', async () => {
    const { admin } = await admins();
    const posted = await postComment(admin, {
      score: 4,
      content: '匿名提交的评价内容测试',
      anonymous: 1,
    });
    const list = await posted.api.data(
      'GET',
      `/api/comment/activity/${posted.activityId}?current=1&size=50`
    );
    const mine = list.records.find((c) => Number(c.id) === Number(posted.id));
    notNull(mine, '应能找到刚提交的匿名评价');
    eq(mine.anonymous, 1, 'anonymous 标记应为 1');
    ok(
      !mine.realName || mine.realName === '匿名用户',
      `匿名评价不应暴露真名，实际 ${mine.realName}`
    );
  });

  it('TC-CMT-09', '活动评价列表分页且评分都在 1-5 之间', async () => {
    const stu = await apiOf(ACCOUNT.student1);
    const page = await stu.data('GET', '/api/comment/activity/1?current=1&size=2');
    ok(page.total >= 1, '活动 1 应有评价');
    eq(page.records.length, Math.min(2, page.total));
    ok(
      page.records.every((c) => c.score >= 1 && c.score <= 5),
      '评分应在 1-5'
    );
  });

  it('TC-CMT-10', '评价后活动详情的评价数与平均分被重算', async () => {
    const { admin } = await admins();
    const slot = await takeSlot(admin);
    const before = await slot.api.data('GET', `/api/activity/${slot.activityId}`);
    const beforeCount = before.commentCount ?? 0;

    await slot.api.data('POST', `/api/comment/${slot.activityId}`, {
      body: { score: 5, content: '重新计算平均分用的评价', anonymous: 0 },
    });
    const after = await slot.api.data('GET', `/api/activity/${slot.activityId}`);
    eq(after.commentCount, beforeCount + 1, '评价数应 +1');
    ok(Number(after.scoreAvg) > 0, '平均分应大于 0');
    ok(Number(after.scoreAvg) <= 5, '平均分不应超过 5');
  });

  it('TC-CMT-11', '负责人可回复本社团活动的评价', async () => {
    const leader = await apiOf(ACCOUNT.leader1); // 活动 1 属社团 1
    const list = await leader.data('GET', '/api/comment/activity/1?current=1&size=10');
    ok(list.records.length > 0, '活动 1 应有评价');
    const target = list.records[0];
    await leader.data('POST', `/api/comment/${target.id}/reply`, {
      body: { replyContent: '感谢同学们的反馈，我们会继续改进！' },
    });
    const after = await leader.data('GET', '/api/comment/activity/1?current=1&size=10');
    const replied = after.records.find((c) => Number(c.id) === Number(target.id));
    notNull(replied.replyContent, '回复内容应被保存');
    notNull(replied.replyTime, '回复时间应被记录');
  });

  it('TC-CMT-12', '非本社团负责人回复评价返回 3004', async () => {
    const other = await apiOf(ACCOUNT.leader2); // 篮球社，不是活动 1 的负责人
    const list = await other.data('GET', '/api/comment/activity/1?current=1&size=10');
    const target = list.records[0];
    const e = await other.err('POST', `/api/comment/${target.id}/reply`, {
      body: { replyContent: '不是我的社团我也来回复' },
    });
    eq(e.code, CODE.NOT_CLUB_LEADER);
  });

  it('TC-CMT-13', '普通学生不能回复评价（403）', async () => {
    const stu = await apiOf(ACCOUNT.student1);
    const list = await stu.data('GET', '/api/comment/activity/1?current=1&size=10');
    const e = await stu.err('POST', `/api/comment/${list.records[0].id}/reply`, {
      body: { replyContent: '学生身份回复评价' },
    });
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-CMT-14', '不能删除他人的评价（403）', async () => {
    const stu = await apiOf(ACCOUNT.student3);
    const list = await stu.data('GET', '/api/comment/activity/1?current=1&size=10');
    const others = list.records.find((c) => Number(c.userId) !== Number(stu.userId));
    notNull(others, '需要一条他人评价');
    const e = await stu.err('DELETE', `/api/comment/${others.id}`);
    eq(e.code, CODE.FORBIDDEN);
    eq(e.message, '只能删除自己的评价');
  });

  it('TC-CMT-15', '本人可删除自己的评价，管理员可删除任意评价', async () => {
    const { admin } = await admins();

    // 本人删除
    const a = await postComment(admin, {
      score: 3,
      content: '这条评价一会儿我自己删掉',
      anonymous: 0,
    });
    await a.api.data('DELETE', `/api/comment/${a.id}`);
    const listA = await a.api.data(
      'GET',
      `/api/comment/activity/${a.activityId}?current=1&size=50`
    );
    eq(listA.records.some((c) => Number(c.id) === Number(a.id)), false, '本人删除后应消失');

    // 管理员删除
    const b = await postComment(admin, {
      score: 3,
      content: '这条评价由管理员删除',
      anonymous: 0,
    });
    await admin.data('DELETE', `/api/comment/${b.id}`);
    const listB = await b.api.data(
      'GET',
      `/api/comment/activity/${b.activityId}?current=1&size=50`
    );
    eq(listB.records.some((c) => Number(c.id) === Number(b.id)), false, '管理员删除后应消失');
  });

  it('TC-CMT-16', '不存在的评价回复返回 404', async () => {
    const leader = await apiOf(ACCOUNT.leader1);
    const e = await leader.err('POST', '/api/comment/999999/reply', {
      body: { replyContent: '回复一条不存在的评价' },
    });
    eq(e.code, CODE.NOT_FOUND);
  });

  it('TC-CMT-17', '我的评价列表只包含自己的评价', async () => {
    const stu = await apiOf(ACCOUNT.student1);
    const page = await stu.data('GET', '/api/comment/my?current=1&size=50');
    ok(
      page.records.every((c) => Number(c.userId) === Number(stu.userId)),
      '不应出现他人的评价'
    );
  });

  it('TC-CMT-18', '管理员评价管理页可按评分与关键词过滤', async () => {
    const admin = await apiOf(ACCOUNT.admin);
    const byScore = await admin.data('GET', '/api/comment/page?score=5&current=1&size=50');
    ok(
      byScore.records.every((c) => c.score === 5),
      '按 score=5 过滤应只返回 5 分'
    );

    const byKw = await admin.data('GET', '/api/comment/page?keyword=活动&current=1&size=10');
    ok(byKw.total >= 0, '关键词查询应正常返回');
  });

  it('TC-CMT-19', '普通学生访问评价管理页返回 403', async () => {
    const stu = await apiOf(ACCOUNT.student1);
    const e = await stu.err('GET', '/api/comment/page');
    eq(e.code, CODE.FORBIDDEN);
  });
});

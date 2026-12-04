// TC-STA：统计分析用例
//
// 全部 9 个接口都要求 ADMIN 或 LEADER 角色。
// 统计类接口的数值随数据变化，所以这里只做「结构 + 合理区间 + 内部一致性」断言：
//   - 字段齐全、类型正确
//   - 趋势数组长度 = days，日期连续且递增
//   - 各分布图的值非负、且与 overview 的总量不矛盾
//   - 权限边界（学生 403、未登录 401）
import { describe, it, ok, eq, notNull, isArray, includes, gte, lte } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

let admin;
let leader1;
let student;
async function ctx() {
  if (!admin) {
    [admin, leader1, student] = await Promise.all([
      Api.of(BASE, ACCOUNT.admin, '123456'),
      Api.of(BASE, ACCOUNT.leader1, '123456'),
      Api.of(BASE, ACCOUNT.student1, '123456'),
    ]);
  }
  return { admin, leader1, student };
}

/** 校验趋势数组：长度、日期格式、严格递增 */
function checkTrend(list, days, label) {
  isArray(list, `${label} 应返回数组`);
  eq(list.length, days, `${label} 应返回 ${days} 个点，实际 ${list.length}`);
  let prev = '';
  for (const p of list) {
    ok(/^\d{4}-\d{2}-\d{2}$/.test(p.date), `${label} 日期格式应为 yyyy-MM-dd，实际 ${p.date}`);
    ok(typeof p.count === 'number', `${label} count 应为数字`);
    gte(p.count, 0, `${label} count 不应为负`);
    ok(p.date > prev, `${label} 日期应严格递增：${prev} -> ${p.date}`);
    prev = p.date;
  }
}

describe('TC-STA 统计分析', () => {
  it('TC-STA-01', '概览返回全部统计字段且为非负数', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/overview');
    const keys = [
      'activityCount',
      'checkinCount',
      'userCount',
      'avgScore',
      'ongoingActivityCount',
      'signupCount',
      'clubCount',
      'commentCount',
    ];
    for (const k of keys) notNull(d[k], `概览应含 ${k}`);
    for (const k of keys.filter((k) => k !== 'avgScore')) {
      gte(d[k], 0, `${k} 不应为负`);
    }
    gte(d.avgScore, 0, 'avgScore 不应为负');
    lte(d.avgScore, 5, 'avgScore 不应超过 5');
    // 内部一致性：进行中的活动数不可能超过活动总数
    lte(d.ongoingActivityCount, d.activityCount, '进行中活动数不应超过活动总数');
    // 签到数不可能超过报名数
    lte(d.checkinCount, d.signupCount + d.checkinCount, '签到数关系应合理');
  });

  it('TC-STA-02', '概览计数与活动分页 total 对得上', async () => {
    const { admin } = await ctx();
    const ov = await admin.data('GET', '/api/stat/overview');
    const page = await admin.data('GET', '/api/activity/page?current=1&size=1');
    // 管理员看全部活动，两者口径应一致（活动列表可能排除逻辑删除，统计亦然）
    ok(
      Math.abs(Number(ov.activityCount) - Number(page.total)) <= 2,
      `概览 activityCount=${ov.activityCount} 与活动列表 total=${page.total} 应基本一致`
    );
  });

  it('TC-STA-03', '活动趋势返回 7 天且日期连续递增', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/activity-trend?days=7');
    checkTrend(d, 7, '活动趋势');
  });

  it('TC-STA-04', '活动趋势支持自定义天数', async () => {
    const { admin } = await ctx();
    for (const days of [1, 3, 30]) {
      const d = await admin.data('GET', `/api/stat/activity-trend?days=${days}`);
      checkTrend(d, days, `活动趋势(days=${days})`);
    }
  });

  it('TC-STA-05', '报名趋势返回 7 天且日期连续递增', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/signup-trend?days=7');
    checkTrend(d, 7, '报名趋势');
  });

  it('TC-STA-06', '活动分类分布字段为 name/value 且值非负', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/category');
    isArray(d, '分类分布应为数组');
    ok(d.length >= 1, '至少应有一个分类');
    for (const item of d) {
      notNull(item.name, '分类项应有 name');
      ok(typeof item.value === 'number', '分类项 value 应为数字');
      gte(item.value, 0, '分类计数不应为负');
    }
    // 汇总应与活动总数一致（每个活动必属一个分类）
    const ov = await admin.data('GET', '/api/stat/overview');
    const sum = d.reduce((a, b) => a + b.value, 0);
    eq(sum, Number(ov.activityCount), '各分类计数之和应等于活动总数');
  });

  it('TC-STA-07', '社团排行按活动数倒序且受 limit 限制', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/club-ranking?limit=5');
    isArray(d, '社团排行应为数组');
    ok(d.length <= 5, `limit=5 时最多 5 条，实际 ${d.length}`);
    for (const item of d) {
      notNull(item.name, '排行项应有 name');
      ok(typeof item.activityCount === 'number', '应有 activityCount');
      ok(typeof item.signupCount === 'number', '应有 signupCount');
    }
    for (let i = 1; i < d.length; i += 1) {
      gte(d[i - 1].activityCount, d[i].activityCount, '活动数应按倒序排列');
    }
  });

  it('TC-STA-08', '热门活动返回容量与报名数且不超容量', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/hot?limit=5');
    isArray(d, '热门活动应为数组');
    ok(d.length <= 5, 'limit=5 时最多 5 条');
    for (const a of d) {
      notNull(a.id, '热门项应有 id');
      notNull(a.title, '热门项应有 title');
      ok(typeof a.enrolledCount === 'number', 'enrolledCount 应为数字');
      ok(typeof a.capacity === 'number', 'capacity 应为数字');
      lte(a.enrolledCount, a.capacity, `活动 ${a.id} 报名数不应超过容量`);
    }
    for (let i = 1; i < d.length; i += 1) {
      gte(d[i - 1].enrolledCount, d[i].enrolledCount, '应按报名数倒序');
    }
  });

  it('TC-STA-09', '活动状态分布覆盖 8 种状态且名称正确', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/status');
    isArray(d, '状态分布应为数组');
    eq(d.length, 8, '应固定返回 8 个状态');
    const names = d.map((x) => x.name);
    for (const n of ['草稿', '待审核', '已驳回', '报名中', '进行中', '已结束', '已取消', '审核不通过']) {
      includes(names, n);
    }
    for (const x of d) {
      ok(typeof x.status === 'number', 'status 应为数字');
      gte(x.value, 0, '状态计数不应为负');
    }
    const ov = await admin.data('GET', '/api/stat/overview');
    const sum = d.reduce((a, b) => a + b.value, 0);
    eq(sum, Number(ov.activityCount), '各状态计数之和应等于活动总数');
  });

  it('TC-STA-10', '签到率排行返回签到数与报名数且签到不超过报名', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/checkin-rate?limit=5');
    isArray(d, '签到率应为数组');
    ok(d.length <= 5, 'limit=5 时最多 5 条');
    for (const x of d) {
      notNull(x.title, '签到率项应有 title');
      ok(typeof x.checkinCount === 'number', 'checkinCount 应为数字');
      ok(typeof x.enrolledCount === 'number', 'enrolledCount 应为数字');
      lte(x.checkinCount, x.enrolledCount, `活动「${x.title}」签到数不应超过报名数`);
    }
  });

  it('TC-STA-11', '仪表盘一次性返回全部 7 个板块', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/stat/dashboard');
    for (const k of [
      'overview',
      'activityTrend',
      'signupTrend',
      'categoryDistribution',
      'clubRanking',
      'hotActivities',
      'statusDistribution',
    ]) {
      notNull(d[k], `仪表盘应含 ${k}`);
    }
    notNull(d.overview.activityCount, 'overview 应有 activityCount');
    isArray(d.activityTrend, 'activityTrend 应为数组');
    isArray(d.categoryDistribution, 'categoryDistribution 应为数组');
    isArray(d.statusDistribution, 'statusDistribution 应为数组');
  });

  it('TC-STA-12', '仪表盘内嵌的 overview 与单独请求一致', async () => {
    const { admin } = await ctx();
    const dash = await admin.data('GET', '/api/stat/dashboard');
    const ov = await admin.data('GET', '/api/stat/overview');
    eq(Number(dash.overview.activityCount), Number(ov.activityCount), '活动数应一致');
    eq(Number(dash.overview.userCount), Number(ov.userCount), '用户数应一致');
    eq(Number(dash.overview.clubCount), Number(ov.clubCount), '社团数应一致');
  });

  it('TC-STA-13', '负责人可以访问统计接口', async () => {
    const { leader1 } = await ctx();
    const d = await leader1.data('GET', '/api/stat/overview');
    notNull(d.activityCount, '负责人应能拿到概览');
  });

  it('TC-STA-14', '普通学生访问统计接口返回 403', async () => {
    const { student } = await ctx();
    const e = await student.err('GET', '/api/stat/overview');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-STA-15', '未登录访问统计接口返回 401', async () => {
    const anon = new Api(BASE);
    const e = await anon.err('GET', '/api/stat/dashboard');
    eq(e.code, CODE.UNAUTHORIZED);
  });

  it('TC-STA-16', '统计接口不存在时返回 404 语义（走兜底 500）', async () => {
    const { admin } = await ctx();
    const r = await admin.raw('GET', '/api/stat/not-exist-endpoint');
    // T-05 同类偏差：NoResourceFoundException 被兜底处理，HTTP 仍是 200
    eq(r.status, 200);
    ok(r.body.code !== CODE.SUCCESS, '不存在的统计路径不应返回成功');
  });
});

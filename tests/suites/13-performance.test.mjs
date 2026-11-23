// TC-PERF：响应时间与吞吐量
//
// 目的：给每个核心接口跑 N 次，统计 min / avg / p95 / max，并断言 p95 在阈值内。
// 这是「性能测试」里最容易做、也最能说明问题的一层：不测吞吐上限，只测
// 「常规接口在正常数据量下会不会慢到影响体验」。
//
// 注意事项：
//   1) 测试机是普通开发机（同机跑 MySQL + JVM + Node），绝对值只代表本机快慢，
//      所以阈值定得比较宽松（多数接口 p95 < 300ms），目的是发现「慢一个数量级」
//      的退化，而不是精确标定性能。
//   2) 为了排除「第一次请求要建连接/预热 JIT」的干扰，每个接口先热身 3 次再统计。
//   3) 读接口用固定种子数据，写接口用一次性资源，避免互相影响。
import { describe, it, ok, eq, lte, gte, isArray } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { registerStudent, createPublishedActivity, uniqueName } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

/** 每个接口采样的次数 */
const SAMPLES = Number(process.env.PERF_SAMPLES || 30);
/** 热身次数（不进统计） */
const WARMUP = 3;

let admin;
let student;
let leader1;
async function ctx() {
  if (!admin) {
    [admin, student, leader1] = await Promise.all([
      Api.of(BASE, ACCOUNT.admin, '123456'),
      Api.of(BASE, ACCOUNT.student1, '123456'),
      Api.of(BASE, ACCOUNT.leader1, '123456'),
    ]);
  }
  return { admin, student, leader1 };
}

/** 计算分位数（p 取 0~1） */
function percentile(sorted, p) {
  if (sorted.length === 0) return 0;
  const idx = Math.min(sorted.length - 1, Math.max(0, Math.ceil(p * sorted.length) - 1));
  return sorted[idx];
}

/**
 * 对某个请求做采样，返回统计结果。
 * @param {Api} api
 * @param {string} method
 * @param {string} path
 * @param {{body?:any}} [opts]
 */
async function measure(api, method, path, opts = {}) {
  for (let i = 0; i < WARMUP; i += 1) {
    await api.raw(method, path, opts);
  }
  const times = [];
  let lastStatus = null;
  for (let i = 0; i < SAMPLES; i += 1) {
    const r = await api.raw(method, path, opts);
    lastStatus = r;
    times.push(r.ms);
  }
  const sorted = [...times].sort((a, b) => a - b);
  const sum = times.reduce((a, b) => a + b, 0);
  return {
    path,
    method,
    n: times.length,
    min: sorted[0],
    avg: Math.round((sum / times.length) * 100) / 100,
    p95: percentile(sorted, 0.95),
    max: sorted[sorted.length - 1],
    status: lastStatus?.status,
    code: lastStatus?.body?.code,
  };
}

function fmtTable(rows) {
  const header = ['接口', '次数', 'min(ms)', 'avg(ms)', 'p95(ms)', 'max(ms)'];
  const lines = rows.map((r) => [
    `${r.method} ${r.path.replace(/\?.*$/, '')}`,
    String(r.n),
    String(r.min),
    String(r.avg),
    String(r.p95),
    String(r.max),
  ]);
  const widths = header.map((h, i) => Math.max(h.length, ...lines.map((l) => l[i].length)));
  const pad = (s, w) => s + ' '.repeat(Math.max(0, w - s.length));
  const out = [];
  out.push(header.map((h, i) => pad(h, widths[i])).join('  '));
  out.push(widths.map((w) => '-'.repeat(w)).join('  '));
  for (const l of lines) out.push(l.map((c, i) => pad(c, widths[i])).join('  '));
  return out.join('\n');
}

/** 全量结果汇总，最后一个用例统一断言 */
const allRows = [];

describe('TC-PERF 响应时间与吞吐量', () => {
  it('TC-PERF-01', `登录接口 p95 < 500ms（${SAMPLES} 次采样）`, async () => {
    const api = new Api(BASE);
    const r = await measure(api, 'POST', '/api/auth/login', {
      token: null,
      body: { username: ACCOUNT.student1, password: '123456' },
    });
    ok(r.code === CODE.SUCCESS, `登录应成功，实际 code=${r.code}`);
    // 登录要算 BCrypt（故意慢），比其它接口宽松
    lte(r.p95, 500, `登录 p95 应 < 500ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-02', `当前用户信息 p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/auth/me');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `/api/auth/me p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-03', `活动列表（分页）p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/activity/page?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `活动列表 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-04', `活动详情 p95 < 300ms`, async () => {
    const { student } = await ctx();
    // 用夹具里的已结束活动 901，数据稳定且不会被并发用例删除
    const r = await measure(student, 'GET', '/api/activity/901');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `活动详情 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-05', `我的报名列表 p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/signup/my?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `我的报名 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-06', `社团列表 p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/club/list');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `社团列表 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-07', `公告列表 p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/notice/page?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `公告列表 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-08', `评价列表 p95 < 300ms`, async () => {
    const { student } = await ctx();
    const r = await measure(student, 'GET', '/api/comment/activity/901?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `评价列表 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-09', `统计概览（多表聚合）p95 < 500ms`, async () => {
    const { admin } = await ctx();
    const r = await measure(admin, 'GET', '/api/stat/overview');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    // 概览要 count 多张表，给宽一点
    lte(r.p95, 500, `统计概览 p95 应 < 500ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-10', `统计看板（7 个聚合合一次返回）p95 < 800ms`, async () => {
    const { admin } = await ctx();
    const r = await measure(admin, 'GET', '/api/stat/dashboard');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 800, `统计看板 p95 应 < 800ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-11', `用户管理列表 p95 < 300ms`, async () => {
    const { admin } = await ctx();
    const r = await measure(admin, 'GET', '/api/user/page?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 300, `用户列表 p95 应 < 300ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-12', `操作日志列表 p95 < 400ms`, async () => {
    const { admin } = await ctx();
    const r = await measure(admin, 'GET', '/api/log/page?current=1&size=10');
    ok(r.code === CODE.SUCCESS, `应成功，实际 code=${r.code}`);
    lte(r.p95, 400, `日志列表 p95 应 < 400ms，实际 ${r.p95}ms`);
    allRows.push(r);
  });

  it('TC-PERF-13', '深分页不会退化成全表扫描（第 1 页与第 5 页耗时同数量级）', async () => {
    const { admin } = await ctx();
    const p1 = await measure(admin, 'GET', '/api/user/page?current=1&size=10');
    const p5 = await measure(admin, 'GET', '/api/user/page?current=5&size=10');
    ok(p1.code === CODE.SUCCESS, '第 1 页应成功');
    ok(p5.code === CODE.SUCCESS, '第 5 页应成功');
    // 允许 3 倍抖动，但如果是全表扫描 + 内存分页，深页会明显更慢
    lte(p5.avg, Math.max(p1.avg * 3, p1.avg + 100), `第 5 页 avg(${p5.avg}ms) 不应远慢于第 1 页 avg(${p1.avg}ms)`);
  });

  it('TC-PERF-14', '并发读吞吐：20 并发 × 10 轮，错误率为 0', async () => {
    const { student } = await ctx();
    const rounds = 10;
    const width = 20;
    const started = Date.now();
    let errorCount = 0;
    for (let r = 0; r < rounds; r += 1) {
      const batch = Array.from({ length: width }, () => student.raw('GET', '/api/activity/page?current=1&size=10'));
      const res = await Promise.all(batch);
      errorCount += res.filter((x) => x.body?.code !== CODE.SUCCESS).length;
    }
    const totalMs = Date.now() - started;
    const total = rounds * width;
    const qps = Math.round((total / totalMs) * 1000);
    eq(errorCount, 0, `并发读不应报错，实际 ${errorCount} 个失败`);
    // 本机 20 并发读，QPS 低于 50 就说明有严重串行化
    gte(qps, 50, `并发读 QPS 应 >= 50，实际 ${qps}（${total} 次 / ${totalMs}ms）`);
  });

  it('TC-PERF-15', '并发报名吞吐：20 并发抢 200 个名额，全部成功且 5s 内完成', async () => {
    const { admin, leader1 } = await ctx();
    const tag = uniqueName('perf');
    const students = await Promise.all(
      Array.from({ length: 20 }, (_, i) => registerStudent(BASE, `${tag}${i}`))
    );
    const activityId = await createPublishedActivity(leader1, admin, {
      title: `性能压测-${tag}`,
      clubId: 1,
      categoryId: 1,
      capacity: 200,
      needAudit: 0,
    });
    const started = Date.now();
    const res = await Promise.all(students.map((s) => s.raw('POST', `/api/signup/${activityId}`)));
    const cost = Date.now() - started;
    const okCount = res.filter((x) => x.body?.code === CODE.SUCCESS).length;
    eq(okCount, 20, `20 个学生应全部报名成功，实际 ${okCount}`);
    lte(cost, 5000, `20 并发报名应 5s 内完成，实际 ${cost}ms`);
    const detail = await admin.data('GET', `/api/activity/${activityId}`);
    eq(Number(detail.enrolledCount), 20, '计数应与成功人数一致');
  });

  it('TC-PERF-16', `汇总：所有采样接口 p95 均未超各自阈值`, async () => {
    ok(allRows.length >= 12, `应至少采集 12 个接口，实际 ${allRows.length}`);
    // 打印明细表，方便贴进报告
    const table = fmtTable(allRows);
    console.log('\n' + table + '\n');
    const worst = allRows.reduce((a, b) => (b.p95 > a.p95 ? b : a), allRows[0]);
    isArray(allRows);
    // 最终兜底：任何一个接口 p95 超过 2s 都算失败
    lte(worst.p95, 2000, `最慢接口 ${worst.method} ${worst.path} p95=${worst.p95}ms 应 < 2000ms`);
  });
});

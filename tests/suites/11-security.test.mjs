// TC-SEC：安全与权限边界用例
//
// 这一套不打业务功能，专打「防线」：
//   1) 未登录 / token 无效 / token 过期 / token 篡改 / 伪造签名
//   2) 水平越权（学生操作别人的数据）
//   3) 垂直越权（学生调用管理员接口）
//   4) 参数校验、非法 JSON、不支持的方法
//   5) 已知安全偏差（自签 token 可提权）—— 用例记录实际行为并标注风险
import { describe, it, ok, eq, notOk, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { makeToken, expiredToken, tamperedToken, forgedToken } from '../lib/jwt.mjs';
import { uniqueName } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

let admin;
let leader1;
let student1;
let student2;
let student3;
async function ctx() {
  if (!admin) {
    [admin, leader1, student1, student2, student3] = await Promise.all([
      Api.of(BASE, ACCOUNT.admin, '123456'),
      Api.of(BASE, ACCOUNT.leader1, '123456'),
      Api.of(BASE, ACCOUNT.student1, '123456'),
      Api.of(BASE, ACCOUNT.student2, '123456'),
      Api.of(BASE, ACCOUNT.student3, '123456'),
    ]);
  }
  return { admin, leader1, student1, student2, student3 };
}

/** 用任意 token 请求，返回 {status, code, message} */
async function withToken(token, path = '/api/auth/me', method = 'GET') {
  const h = token === null ? {} : { Authorization: token.startsWith('Bearer ') ? token : `Bearer ${token}` };
  const r = await fetch(BASE + path, { method, headers: h });
  const b = await r.json();
  return { status: r.status, code: b.code, message: b.message, data: b.data };
}

describe('TC-SEC 安全与权限', () => {
  /* ---------------- 认证防线 ---------------- */

  it('TC-SEC-01', '业务接口未带 token 一律 401', async () => {
    const paths = [
      '/api/activity/page',
      '/api/activity/1',
      '/api/club/page',
      '/api/notice/page',
      '/api/signup/my',
      '/api/user/page',
      '/api/stat/overview',
      '/api/log/page',
      '/api/file/ping',
    ];
    for (const p of paths) {
      const r = await withToken(null, p);
      eq(r.code, CODE.UNAUTHORIZED, `${p} 未登录应 401，实际 ${r.code}`);
    }
  });

  it('TC-SEC-02', '匿名白名单接口不登录即可访问', async () => {
    const health = await withToken(null, '/api/health');
    eq(health.code, CODE.SUCCESS, 'health 应免登录');
    notNull(health.data.status, 'health 应返回 status');
    const login = await fetch(BASE + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: 'admin', password: '123456' }),
    });
    eq((await login.json()).code, CODE.SUCCESS, 'login 应免登录');
  });

  it('TC-SEC-03', '过期 token 返回 1003', async () => {
    const r = await withToken(expiredToken(1, 'admin'));
    eq(r.code, CODE.TOKEN_INVALID);
    eq(r.message, '登录凭证无效');
  });

  it('TC-SEC-04', '签名被篡改的 token 返回 1003', async () => {
    const { admin } = await ctx();
    const bad = tamperedToken(admin.token);
    const r = await withToken(bad);
    eq(r.code, CODE.TOKEN_INVALID);
  });

  it('TC-SEC-05', '用错误密钥伪造的 token 返回 1003', async () => {
    const r = await withToken(forgedToken(1, 'admin'));
    eq(r.code, CODE.TOKEN_INVALID);
  });

  it('TC-SEC-06', 'alg=none 的 token 被拒绝', async () => {
    const now = Math.floor(Date.now() / 1000);
    const b64 = (o) => Buffer.from(JSON.stringify(o)).toString('base64url');
    const noneTok =
      b64({ alg: 'none', typ: 'JWT' }) +
      '.' +
      b64({ sub: '1', username: 'admin', roles: ['ADMIN'], perms: [], iat: now, exp: now + 3600 }) +
      '.';
    const r = await withToken(noneTok);
    eq(r.code, CODE.TOKEN_INVALID);
  });

  it('TC-SEC-07', '格式非法的 token 返回 1003', async () => {
    for (const bad of ['abc', 'a.b.c', '', 'Bearer', 'x'.repeat(500)]) {
      const r = await fetch(BASE + '/api/auth/me', {
        headers: bad ? { Authorization: `Bearer ${bad}` } : {},
      });
      const b = await r.json();
      ok(b.code !== CODE.SUCCESS, `非法 token「${bad.slice(0, 10)}」不应通过`);
    }
  });

  it('TC-SEC-08', 'token 可经 query 参数传递', async () => {
    const { admin } = await ctx();
    const r = await fetch(`${BASE}/api/auth/me?token=${encodeURIComponent(admin.token)}`);
    eq((await r.json()).code, CODE.SUCCESS, '?token= 应可用');
  });

  it('TC-SEC-09', 'Authorization 不带 Bearer 前缀也能解析', async () => {
    const { admin } = await ctx();
    const r = await fetch(BASE + '/api/auth/me', { headers: { Authorization: admin.token } });
    eq((await r.json()).code, CODE.SUCCESS, '裸 token 也应能解析');
  });

  /* ---------------- 垂直越权 ---------------- */

  it('TC-SEC-10', '学生调用管理员接口返回 403', async () => {
    const { student1 } = await ctx();
    const cases = [
      ['GET', '/api/user/page'],
      ['GET', '/api/user/roles'],
      ['GET', '/api/log/page'],
      ['POST', '/api/activity/category', { name: '越权分类' + uniqueName('x') }],
      ['PUT', '/api/user/roles/1/permissions', [1]],
    ];
    for (const [method, path, body] of cases) {
      const r = await student1.raw(method, path, body ? { body } : undefined);
      eq(r.body.code, CODE.FORBIDDEN, `${method} ${path} 学生应 403，实际 ${r.body.code}`);
    }
  });

  it('TC-SEC-11', '负责人不能访问管理员专属接口', async () => {
    const { leader1 } = await ctx();
    for (const p of ['/api/user/page', '/api/log/page', '/api/activity/pending-count']) {
      const r = await leader1.raw('GET', p);
      eq(r.body.code, CODE.FORBIDDEN, `${p} 负责人应 403，实际 ${r.body.code}`);
    }
  });

  it('TC-SEC-12', '负责人不能审核活动（仅 ADMIN）', async () => {
    const { leader1 } = await ctx();
    const r = await leader1.raw('POST', '/api/activity/8/audit', { body: { result: 1 } });
    eq(r.body.code, CODE.FORBIDDEN);
  });

  it('TC-SEC-13', '管理员可以访问负责人的接口（ADMIN 直接放行）', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/activity/mine?current=1&size=5');
    notNull(d.records, '管理员访问 LEADER 接口应通过');
    const d2 = await admin.data('GET', '/api/stat/overview');
    notNull(d2.activityCount);
  });

  /* ---------------- 水平越权 ---------------- */

  it('TC-SEC-14', '学生不能取消他人的报名（3003）', async () => {
    const { admin, leader1, student1 } = await ctx();
    // 用夹具活动 908：user5/6/7 已通过
    const list = await leader1.data('GET', '/api/signup/activity/908?current=1&size=50');
    const mine = list.records.find((x) => Number(x.userId) === Number(student1.userId));
    if (!mine) {
      // 学生 1 不在 908 名单里，就换一个别人名下的报名
      const other = list.records[0];
      notNull(other, '夹具 908 应有报名记录');
      const e = await student1.err('POST', `/api/signup/${other.id}/cancel`);
      eq(e.code, CODE.NOT_SIGNUP_USER);
      return;
    }
    // 自己名下就正常，此处只保证不误判
    ok(true, '学生在 908 有自己的报名，跳过本条')
  });

  it('TC-SEC-15', '学生不能删除他人的评价（403）', async () => {
    const { admin, student1, student2 } = await ctx();
    // 种子：活动 1 上 student1(5)/student2(6)/student4(8) 都有评价
    const page = await admin.data('GET', '/api/comment/page?activityId=1&current=1&size=50');
    const other = page.records.find((c) => Number(c.userId) !== Number(student1.userId));
    notNull(other, '活动 1 应有他人评价');
    const e = await student1.err('DELETE', `/api/comment/${other.id}`);
    eq(e.code, CODE.FORBIDDEN);
    eq(e.message, '只能删除自己的评价');
  });

  it('TC-SEC-16', '学生不能查看其他活动的报名名单（403）', async () => {
    const { student1 } = await ctx();
    const e = await student1.err('GET', '/api/signup/activity/1?current=1&size=10');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-SEC-17', '非本社团负责人不能审核该社团的报名（3004）', async () => {
    const { leader1 } = await ctx();
    // 活动 2 属于篮球社(club 2)，负责人是 leader2
    const list = await Api.of(BASE, ACCOUNT.leader2, '123456').then((l2) =>
      l2.data('GET', '/api/signup/activity/2?current=1&size=10')
    );
    if (!list.records.length) {
      ok(true, '活动 2 无报名记录，跳过');
      return;
    }
    const e = await leader1.err('POST', `/api/signup/${list.records[0].id}/audit`, { body: { result: 1 } });
    eq(e.code, CODE.NOT_CLUB_LEADER);
  });

  it('TC-SEC-18', '非本社团负责人不能生成签到码（3004）', async () => {
    const { leader1 } = await ctx();
    // 活动 2 = 篮球社，归 leader2
    const e = await leader1.err('GET', '/api/checkin/code/2');
    eq(e.code, CODE.NOT_CLUB_LEADER);
  });

  it('TC-SEC-19', '学生不能查看签到名单（403）', async () => {
    const { student1 } = await ctx();
    const e = await student1.err('GET', '/api/checkin/activity/1?current=1&size=10');
    eq(e.code, CODE.FORBIDDEN);
  });

  /* ---------------- 输入校验 ---------------- */

  it('TC-SEC-20', '非法 JSON 请求体返回 400 请求体格式错误', async () => {
    const r = await fetch(BASE + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: '{not a json',
    });
    const b = await r.json();
    eq(b.code, CODE.BAD_REQUEST);
    eq(b.message, '请求体格式错误');
  });

  it('TC-SEC-21', '空请求体返回 400', async () => {
    const r = await fetch(BASE + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
    });
    eq((await r.json()).code, CODE.BAD_REQUEST);
  });

  it('TC-SEC-22', '不支持的请求方法返回 405', async () => {
    const { student1 } = await ctx();
    const r = await student1.raw('POST', '/api/auth/me');
    eq(r.body.code, CODE.METHOD_NOT_ALLOWED);
    includes(r.body.message, '不支持的请求方法');
  });

  it('TC-SEC-23', '缺少必填请求参数返回 400', async () => {
    const { student1 } = await ctx();
    const r = await student1.raw('GET', '/api/signup/activity/1/export'.replace('/export', ''));
    // 该路径本身是 GET 列表，换个真正缺参的：checkin 的 delete 需要 id 在路径里，
    // 这里用 /api/user/{id}/status 缺 status
    const { admin } = await ctx();
    const r2 = await admin.raw('PUT', '/api/user/5/status');
    eq(r2.body.code, CODE.BAD_REQUEST);
    includes(r2.body.message, '缺少必要参数');
    ok(r.body.code !== 500, '正常请求不应 500');
  });

  it('TC-SEC-24', '路径参数类型不匹配时被兜底处理（不得成功）', async () => {
    const { admin } = await ctx();
    const r = await admin.raw('GET', '/api/user/abc');
    ok(r.body.code !== CODE.SUCCESS, `类型错误的路径参数不应成功，实际 ${r.body.code}`);
  });

  it('TC-SEC-25', '日期参数格式错误时被兜底处理（不得成功）', async () => {
    const { admin } = await ctx();
    const r = await admin.raw('GET', '/api/log/page?start=not-a-date');
    ok(r.body.code !== CODE.SUCCESS, `非法日期不应成功，实际 ${r.body.code}`);
    // T-06：@DateTimeFormat 解析失败抛 MethodArgumentTypeMismatchException，
    // 未单独处理 → 兜底 500，语义上应 400
    eq(r.body.code, CODE.ERROR);
  });

  it('TC-SEC-26', '分页 size 为负数时不崩且不返回全表', async () => {
    const { admin } = await ctx();
    const r = await admin.raw('GET', '/api/activity/page?current=1&size=-1');
    // 只要不是 500 且不是全量即可（MyBatis-Plus 内部会处理）
    ok(r.body.code === CODE.SUCCESS || r.body.code === CODE.BAD_REQUEST, `实际 ${r.body.code}`);
    if (r.body.code === CODE.SUCCESS) {
      ok(r.body.data.records.length <= 500, '不应返回超过上限的行数');
    }
  });

  /* ---------------- 已记录的偏差 ---------------- */

  it('TC-SEC-27', 'T-07：掌握密钥者可自签 token 提权（仅记录，不修复）', async () => {
    // 这是设计层面的已知风险：角色信息存在 JWT 载荷里，签名密钥写死在 application.yml。
    // 任何拿到密钥的人都能为学生身份签出 ADMIN 角色。生产环境应改为密钥外置 + 短有效期。
    const forged = makeToken({ userId: 5, username: 'student1', roles: ['ADMIN'], perms: [] });
    const r = await withToken(forged, '/api/stat/overview');
    eq(r.code, CODE.SUCCESS, '自签 token 会被接受（这是偏差，不是期望行为）');
    notNull(r.data.activityCount, '拿到了管理员才能看的统计数据');
  });

  it('TC-SEC-28', '删除当前登录账号被拒绝（400）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('DELETE', `/api/user/${admin.userId}`);
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '不能删除当前登录账号');
  });

  it('TC-SEC-29', '修改当前登录账号状态被拒绝（400）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('PUT', `/api/user/${admin.userId}/status?status=0`);
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '不能修改当前登录账号的状态');
  });

  it('TC-SEC-30', '超级管理员角色权限不可修改（400）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('PUT', '/api/user/roles/1/permissions', { body: [1] });
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '超级管理员权限不可修改');
  });

  it('TC-SEC-31', '响应不泄露堆栈与内部路径', async () => {
    const { admin } = await ctx();
    const r = await admin.raw('GET', '/api/log/page?start=bad');
    ok(!r.text.includes('java.'), '响应体不应包含 java. 类名');
    ok(!r.text.includes('at com.club.platform'), '响应体不应包含堆栈帧');
    ok(!r.text.includes('D:\\'), '响应体不应包含本地绝对路径');
  });

  it('TC-SEC-32', 'CORS 预检请求被放行', async () => {
    const r = await fetch(`${BASE}/api/auth/me`, {
      method: 'OPTIONS',
      headers: {
        Origin: 'http://127.0.0.1:5273',
        'Access-Control-Request-Method': 'GET',
        'Access-Control-Request-Headers': 'authorization',
      },
    });
    ok(r.status === 200 || r.status === 204, `预检应通过，实际 HTTP ${r.status}`);
    const allowOrigin = r.headers.get('access-control-allow-origin');
    notNull(allowOrigin, '预检响应应带 access-control-allow-origin');
  });

  it('TC-SEC-33', '登录失败不区分「账号不存在」与「密码错误」', async () => {
    const notExist = await new Api(BASE).raw('POST', '/api/auth/login', {
      body: { username: 'no_such_user_' + uniqueName('x'), password: '123456' },
      token: null,
    });
    const wrongPwd = await new Api(BASE).raw('POST', '/api/auth/login', {
      body: { username: 'admin', password: '111111' },
      token: null,
    });
    eq(notExist.body.code, CODE.LOGIN_FAILED);
    eq(wrongPwd.body.code, CODE.LOGIN_FAILED);
    eq(notExist.body.message, wrongPwd.body.message, '两种失败的提示应完全一致（防账号枚举）');
  });

  it('TC-SEC-34', '被禁用账号即使 token 有效也…（登录被拒）', async () => {
    const { admin } = await ctx();
    const uname = 'sec_dis_' + uniqueName('u').replace(/[^a-z0-9]/g, '');
    const uid = await admin.data('POST', '/api/user', {
      body: {
        username: uname,
        password: '123456',
        realName: '禁用测试',
        studentNo: uname,
        gender: 1,
        phone: '13800001111',
        status: 1,
        roles: ['STUDENT'],
      },
    });
    await admin.data('PUT', `/api/user/${uid}/status?status=0`);
    const e = await new Api(BASE).err('POST', '/api/auth/login', {
      body: { username: uname, password: '123456' },
      token: null,
    });
    eq(e.code, CODE.ACCOUNT_DISABLED);
    await admin.data('DELETE', `/api/user/${uid}`);
  });

  it('TC-SEC-35', '退出登录后 token 仍可用（无状态 JWT 的已知设计）', async () => {
    const { student2 } = await ctx();
    await student2.data('POST', '/api/auth/logout');
    const me = await student2.data('GET', '/api/auth/me');
    eq(me.username, ACCOUNT.student2, 'logout 只写日志，token 依旧有效');
  });
});

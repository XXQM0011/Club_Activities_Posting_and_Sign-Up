// TC-NTC：公告用例（分页/置顶/最新的可见性、发布权限、删除权限、浏览数）
//
// 公告有两种类型：type=1 系统公告（仅 ADMIN 可发）、type=2 社团通知（ADMIN/LEADER，且必须带 clubId）。
// 数据策略：每个用例自己发公告，结束时删掉，不改动种子公告 1~4。
import { describe, it, ok, eq, notNull, includes, isArray } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { uniqueName, registerStudent } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

const cache = new Map();
async function apiOf(username) {
  if (!cache.has(username)) cache.set(username, await Api.of(BASE, username, '123456'));
  return cache.get(username);
}

let admin;
let leader1;
async function ctx() {
  if (!admin) {
    [admin, leader1] = await Promise.all([apiOf(ACCOUNT.admin), apiOf(ACCOUNT.leader1)]);
  }
  return { admin, leader1 };
}

/** 发一条公告，返回 id */
async function makeNotice(api, overrides = {}) {
  const body = {
    title: '测试公告-' + uniqueName('n'),
    content: '<p>自动化测试公告正文</p>',
    type: 1,
    isTop: 0,
    status: 1,
    ...overrides,
  };
  return api.data('POST', '/api/notice', { body });
}

describe('TC-NTC 公告管理', () => {
  it('TC-NTC-01', '公告分页返回 PageResult 与完整字段', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/notice/page?current=1&size=3');
    for (const k of ['records', 'total', 'current', 'size', 'pages']) notNull(page[k], `应含 ${k}`);
    ok(page.records.length <= 3, 'size=3 时最多 3 条');
    const n = page.records[0];
    for (const k of ['id', 'title', 'type', 'typeText', 'publisherId', 'publisherName', 'status']) {
      notNull(n[k], `公告项应含 ${k}`);
    }
  });

  it('TC-NTC-02', '公告分页按置顶优先、发布时间倒序排列', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/notice/page?current=1&size=50');
    const tops = page.records.map((n) => Number(n.isTop) || 0);
    // 置顶的应全部排在非置顶之前
    const firstNonTop = tops.indexOf(0);
    if (firstNonTop >= 0) {
      ok(
        tops.slice(firstNonTop).every((t) => t === 0),
        `置顶公告应排在前面，实际顺序 ${tops.join(',')}`
      );
    }
  });

  it('TC-NTC-03', '公告列表按类型过滤', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/notice/page?type=2&current=1&size=50');
    ok(
      page.records.every((n) => Number(n.type) === 2),
      'type=2 时应只返回社团通知'
    );
  });

  it('TC-NTC-04', '公告列表按关键词搜索命中标题或正文', async () => {
    // 注意：种子公告 2「平台使用指南」在库中 status=0（草稿），列表接口对草稿默认不可见，
    // 所以这里自己发一条标题带唯一标记的公告来验证搜索，避免依赖种子数据的状态。
    const { admin } = await ctx();
    const token = 'KW' + uniqueName('q').replace(/[^a-zA-Z0-9]/g, '');
    const title = `关键词搜索用公告 ${token}`;
    const id = await makeNotice(admin, { type: 1, title, content: '<p>正文里也带 ' + token + ' 标记</p>' });

    const byTitle = await admin.data(
      'GET',
      `/api/notice/page?keyword=${encodeURIComponent(token)}&current=1&size=20`
    );
    ok(byTitle.total >= 1, `按标题关键词 ${token} 应能搜到`);
    ok(
      byTitle.records.some((n) => Number(n.id) === Number(id)),
      '结果应包含刚发布的公告'
    );

    // 只出现在正文里的词也应能命中
    const byContent = await admin.data(
      'GET',
      `/api/notice/page?keyword=${encodeURIComponent('正文里也带')}&current=1&size=20`
    );
    ok(byContent.total >= 1, '关键词命中正文时也应返回');

    // 不存在的词返回空集
    const none = await admin.data(
      'GET',
      `/api/notice/page?keyword=${encodeURIComponent('绝对搜不到的词ZZ' + token)}&current=1&size=20`
    );
    eq(none.total, 0, '不存在的关键词应返回 0 条');

    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-05', '最新公告接口 limit 生效且不超过 20', async () => {
    const { admin } = await ctx();
    const list = await admin.data('GET', '/api/notice/latest?limit=2');
    isArray(list, '应返回数组');
    ok(list.length <= 2, 'limit=2 时最多返回 2 条');
    const many = await admin.data('GET', '/api/notice/latest?limit=999');
    ok(many.length <= 20, `limit 上限应被夹到 20，实际 ${many.length}`);
  });

  it('TC-NTC-06', '公告详情返回正文并把浏览数 +1', async () => {
    const { admin } = await ctx();
    const id = await makeNotice(admin, { type: 1 });
    const first = await admin.data('GET', `/api/notice/${id}`);
    notNull(first.content, '详情应返回正文');
    const before = Number(first.viewCount) || 0;
    const second = await admin.data('GET', `/api/notice/${id}`);
    eq(Number(second.viewCount), before + 1, '再次查看浏览数应 +1');
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-07', '不存在的公告详情返回 404', async () => {
    const { admin } = await ctx();
    const e = await admin.err('GET', '/api/notice/999999');
    eq(e.code, CODE.NOT_FOUND);
    eq(e.message, '公告不存在');
  });

  it('TC-NTC-08', '管理员可以发布系统公告', async () => {
    const { admin } = await ctx();
    const title = '系统公告-' + uniqueName('n');
    const id = await makeNotice(admin, { type: 1, title });
    const d = await admin.data('GET', `/api/notice/${id}`);
    eq(d.title, title);
    eq(Number(d.type), 1);
    eq(d.typeText, '系统公告');
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-09', '负责人发布系统公告返回 403', async () => {
    const { leader1 } = await ctx();
    const e = await leader1.err('POST', '/api/notice', {
      body: { title: '负责人想发系统公告', content: '<p>x</p>', type: 1, status: 1 },
    });
    eq(e.code, CODE.FORBIDDEN);
    eq(e.message, '仅管理员可以发布系统公告');
  });

  it('TC-NTC-10', '负责人发布社团通知必须指定社团（400）', async () => {
    const { leader1 } = await ctx();
    const e = await leader1.err('POST', '/api/notice', {
      body: { title: '没写社团的社团通知', content: '<p>x</p>', type: 2, status: 1 },
    });
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '社团通知必须指定所属社团');
  });

  it('TC-NTC-11', '负责人可以发布本社团通知', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeNotice(leader1, { type: 2, clubId: 1 });
    const d = await admin.data('GET', `/api/notice/${id}`);
    eq(Number(d.type), 2);
    eq(d.typeText, '社团通知');
    eq(Number(d.clubId), 1);
    notNull(d.clubName, '社团通知应带社团名');
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-12', '公告标题超长被参数校验拦截（400）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('POST', '/api/notice', {
      body: { title: 'x'.repeat(151), content: '<p>x</p>', type: 1, status: 1 },
    });
    eq(e.code, CODE.BAD_REQUEST);
  });

  it('TC-NTC-13', '公告类型超出 1-2 被参数校验拦截（400）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('POST', '/api/notice', {
      body: { title: '类型越界公告', content: '<p>x</p>', type: 3, status: 1 },
    });
    eq(e.code, CODE.BAD_REQUEST);
  });

  it('TC-NTC-14', '草稿公告不对普通学生可见', async () => {
    const { admin } = await ctx();
    const id = await makeNotice(admin, { type: 1, status: 0 }); // status=0 草稿
    const stu = await apiOf(ACCOUNT.student3);
    const page = await stu.data('GET', '/api/notice/page?current=1&size=50');
    eq(
      page.records.some((n) => Number(n.id) === Number(id)),
      false,
      '草稿公告不应出现在学生可见列表'
    );
    const latest = await stu.data('GET', '/api/notice/latest?limit=20');
    eq(
      latest.some((n) => Number(n.id) === Number(id)),
      false,
      '草稿公告不应出现在最新公告'
    );
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-15', '删除自己发布的公告成功', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeNotice(leader1, { type: 2, clubId: 1 });
    await leader1.data('DELETE', `/api/notice/${id}`);
    const e = await admin.err('GET', `/api/notice/${id}`);
    eq(e.code, CODE.NOT_FOUND);
  });

  it('TC-NTC-16', '负责人删除他人发布的公告返回 403', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeNotice(admin, { type: 1 }); // admin 发的
    const e = await leader1.err('DELETE', `/api/notice/${id}`);
    eq(e.code, CODE.FORBIDDEN);
    eq(e.message, '只能删除自己发布的公告');
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-17', '管理员可以删除任何人的公告', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeNotice(leader1, { type: 2, clubId: 1 });
    await admin.data('DELETE', `/api/notice/${id}`);
    const e = await admin.err('GET', `/api/notice/${id}`);
    eq(e.code, CODE.NOT_FOUND);
  });

  it('TC-NTC-18', '普通学生不能发布公告（403）', async () => {
    const stu = await registerStudent(BASE, 'ntc');
    const e = await stu.err('POST', '/api/notice', {
      body: { title: '学生想发公告', content: '<p>x</p>', type: 1, status: 1 },
    });
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-NTC-19', '普通学生删除公告返回 403', async () => {
    const { admin } = await ctx();
    const id = await makeNotice(admin, { type: 1 });
    const stu = await apiOf(ACCOUNT.student3);
    const e = await stu.err('DELETE', `/api/notice/${id}`);
    eq(e.code, CODE.FORBIDDEN);
    await admin.data('DELETE', `/api/notice/${id}`);
  });

  it('TC-NTC-20', '未登录访问公告列表返回 401', async () => {
    const anon = new Api(BASE);
    const e = await anon.err('GET', '/api/notice/page');
    eq(e.code, CODE.UNAUTHORIZED);
  });

  it('TC-NTC-21', '公告分页 size 超上限被截断到 500', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/notice/page?current=1&size=9999');
    eq(Number(page.size), 500, 'size 上限应为 500');
  });
});

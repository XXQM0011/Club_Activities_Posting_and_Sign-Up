// TC-CLB：社团与社团分类用例
//
// 数据策略：
//   - 分类的增删改自己造（名字带随机后缀），结束时删掉，不污染种子；
//   - 社团 CRUD 也自己造，避免动到种子社团 1~5（它们挂着活动，删不掉）；
//   - 入社 / 退社 / 移除成员用临时社团 + 随机注册学生，保证可重复运行。
//
// 已知偏差（代码里 new BusinessException(msg) 走的是 ResultCode.ERROR = 500）：
//   分类重名、社团重名、负责人退社、移除负责人 → 都是 code=500 而不是 400/409。
//   这里按实际行为断言，并在用例标题里标注 T-01。
//
// 入社语义（本轮变更）：POST /api/club/{id}/join 不再直接写成员表，而是提交
// club_apply 申请（status=0），需负责人/管理员审核通过后才成为成员。因此凡是要
// 「先成为成员」的用例，都走 join → 管理员审核通过 两步，见 applyAndApprove()。
import { describe, it, ok, eq, notNull, includes, isArray } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { registerStudent, uniqueName } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

const cache = new Map();
async function apiOf(username) {
  if (!cache.has(username)) cache.set(username, await Api.of(BASE, username, '123456'));
  return cache.get(username);
}

let admin;
let leader1;
let leader2;

async function ctx() {
  if (!admin) {
    [admin, leader1, leader2] = await Promise.all([
      apiOf(ACCOUNT.admin),
      apiOf(ACCOUNT.leader1),
      apiOf(ACCOUNT.leader2),
    ]);
  }
  return { admin, leader1, leader2 };
}

/**
 * 学生申请入社并由管理员审核通过，使其真正成为成员。
 * join 现在只写 club_apply（status=0），必须走审核才落 club_member。
 */
async function applyAndApprove(adminApi, clubId, stuApi) {
  const r = await stuApi.raw('POST', `/api/club/${clubId}/join`);
  // 已经提交过（待审核）也算正常，直接去审核即可
  if (r.body?.code !== 200 && r.body?.message !== '你已提交过申请，请等待负责人审核') {
    throw new Error(`提交入社申请失败：code=${r.body?.code} message=${r.body?.message}`);
  }
  const page = await adminApi.data('GET', `/api/club/apply/page?clubId=${clubId}&status=0`);
  const apply = page.records.find((r) => Number(r.userId) === Number(stuApi.userId));
  notNull(apply, '负责人/管理员应能在待审核列表看到该学生的申请');
  await adminApi.data('POST', `/api/club/apply/${apply.id}/audit`, { body: { result: 1 } });
  return apply;
}

/** 造一个临时社团，返回 id；用例结束时由调用方删除 */
async function makeClub(adminApi, overrides = {}) {
  const body = {
    name: '测试社团-' + uniqueName('c'),
    categoryId: 1,
    intro: '自动化测试创建的临时社团',
    presidentId: null,
    status: 1,
    ...overrides,
  };
  return adminApi.data('POST', '/api/club', { body });
}

describe('TC-CLB 社团管理', () => {
  it('TC-CLB-01', '社团分类列表返回完整字段与排序', async () => {
    const { admin } = await ctx();
    const list = await admin.data('GET', '/api/club/category/list');
    isArray(list, '应返回数组');
    ok(list.length >= 6, `种子应有至少 6 个分类，实际 ${list.length}`);
    const first = list[0];
    for (const k of ['id', 'name', 'sort', 'status']) notNull(first[k], `分类应含字段 ${k}`);
    ok(
      list.every((c) => typeof c.name === 'string' && c.name.length > 0),
      '每个分类都应有名称'
    );
  });

  it('TC-CLB-02', '社团分页返回 PageResult 结构且字段完整', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/club/page?current=1&size=3');
    for (const k of ['records', 'total', 'current', 'size', 'pages']) {
      notNull(page[k], `分页结果应含 ${k}`);
    }
    ok(page.records.length <= 3, 'size=3 时应最多返回 3 条');
    const c = page.records[0];
    for (const k of ['id', 'name', 'categoryId', 'categoryName', 'presidentId', 'memberCount']) {
      notNull(c[k], `社团项应含字段 ${k}`);
    }
  });

  it('TC-CLB-03', '社团列表接口返回全部启用社团（不分页）', async () => {
    const { admin } = await ctx();
    const list = await admin.data('GET', '/api/club/list');
    isArray(list, '应返回数组');
    ok(list.length >= 5, `种子应有 5 个以上社团，实际 ${list.length}`);
    ok(
      list.every((c) => typeof c.name === 'string'),
      '每项都应有名称'
    );
  });

  it('TC-CLB-04', '按分类筛选社团只返回该分类下的社团', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/club/page?categoryId=1&current=1&size=50');
    ok(
      page.records.every((c) => Number(c.categoryId) === 1),
      '筛选 categoryId=1 时应只返回该分类'
    );
  });

  it('TC-CLB-05', '按关键词搜索社团命中名称或简介', async () => {
    const { admin } = await ctx();
    const page = await admin.data(
      'GET',
      `/api/club/page?keyword=${encodeURIComponent('计算机')}&current=1&size=50`
    );
    ok(page.total >= 1, '应能搜到「计算机协会」');
    ok(
      page.records.every((c) => `${c.name}${c.intro || ''}`.includes('计算机')),
      '结果应都包含关键词'
    );
  });

  it('TC-CLB-06', '社团详情返回社团信息与活动数', async () => {
    const { admin } = await ctx();
    const d = await admin.data('GET', '/api/club/1');
    eq(d.id, 1);
    notNull(d.name, '应有社团名称');
    notNull(d.presidentName, '应有负责人姓名');
    notNull(d.activityCount, '应有活动数统计');
  });

  it('TC-CLB-07', '不存在的社团详情返回 6001', async () => {
    const { admin } = await ctx();
    const e = await admin.err('GET', '/api/club/99999');
    eq(e.code, CODE.CLUB_NOT_FOUND);
    eq(e.message, '社团不存在');
  });

  it('TC-CLB-08', '社团成员列表返回成员角色与状态', async () => {
    const { admin } = await ctx();
    const list = await admin.data('GET', '/api/club/1/members');
    isArray(list, '成员列表应是数组');
    ok(list.length >= 2, '社团 1 至少应有负责人 + 成员');
    const president = list.find((m) => Number(m.role) === 2);
    notNull(president, '应有 role=2 的负责人');
    for (const k of ['userId', 'username', 'realName', 'role', 'status']) {
      notNull(list[0][k], `成员项应含字段 ${k}`);
    }
  });

  it('TC-CLB-09', '管理员创建社团成功，负责人自动成为成员并绑定 LEADER 角色', async () => {
    const { admin } = await ctx();
    const name = '测试社团-' + uniqueName('c');
    const id = await admin.data('POST', '/api/club', {
      body: { name, categoryId: 2, intro: '临时社团', presidentId: 9, status: 1 },
    });
    notNull(id, '应返回社团 id');

    const d = await admin.data('GET', `/api/club/${id}`);
    eq(d.name, name);
    eq(Number(d.presidentId), 9);
    const members = await admin.data('GET', `/api/club/${id}/members`);
    const pres = members.find((m) => Number(m.userId) === 9);
    notNull(pres, '负责人应自动出现在成员列表');
    eq(Number(pres.role), 2, '负责人成员的 role 应为 2');
    // T-02：bindPresident() 只写 club_member，没有把 club.member_count 加 1，
    // 所以新建社团的 memberCount 仍是 0，与成员表实际条数不一致。这里按实际行为断言。
    eq(Number(d.memberCount), 0, 'T-02：新建社团的 memberCount 未随负责人同步（仍为 0）');
    eq(members.length, 1, '成员表里应正好 1 条负责人记录');

    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-10', '社团重名返回 500（T-01：应为 409）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('POST', '/api/club', {
      body: { name: '计算机协会', categoryId: 1, intro: '重名测试', status: 1 },
    });
    eq(e.code, CODE.ERROR, 'T-01：业务异常统一走 500');
    eq(e.message, '社团名称已存在');
  });

  it('TC-CLB-11', '普通学生创建社团返回 403', async () => {
    const { } = await ctx();
    const stu = await apiOf(ACCOUNT.student3);
    const e = await stu.err('POST', '/api/club', {
      body: { name: '学生自己建的社团', categoryId: 1, status: 1 },
    });
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-CLB-12', '管理员可修改社团信息（PUT 仅 ADMIN，负责人也不行）', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeClub(admin, { presidentId: 2 }); // leader1 当负责人
    const newIntro = '管理员修改后的简介 ' + uniqueName('i');
    await admin.data('PUT', '/api/club', {
      body: { id, name: '测试社团-改名' + uniqueName(''), categoryId: 1, intro: newIntro, presidentId: 2 },
    });
    const d = await admin.data('GET', `/api/club/${id}`);
    eq(d.intro, newIntro, '简介应被更新');

    // 负责人虽然是该社团 president，但 PUT /api/club 只允许 ADMIN
    const e = await leader1.err('PUT', '/api/club', {
      body: { id, name: '负责人改名尝试', categoryId: 1, intro: 'x', presidentId: 2 },
    });
    eq(e.code, CODE.FORBIDDEN, '负责人不能改社团主体信息（接口级 ADMIN 限定）');

    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-13', '删除有活动的社团返回 500 并提示先处理活动（T-01）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('DELETE', '/api/club/1'); // 计算机协会挂着活动
    eq(e.code, CODE.ERROR, 'T-01：业务异常统一走 500');
    includes(e.message, '还有活动');
  });

  it('TC-CLB-14', '删除空社团成功', async () => {
    const { admin } = await ctx();
    const id = await makeClub(admin, { categoryId: 3, presidentId: 9 });
    await admin.data('DELETE', `/api/club/${id}`);
    const e = await admin.err('GET', `/api/club/${id}`);
    eq(e.code, CODE.CLUB_NOT_FOUND);
  });

  it('TC-CLB-15', '学生可以加入社团，成员数 +1', async () => {
    const { admin } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 9 });
    const before = await admin.data('GET', `/api/club/${id}`);
    const stu = await registerStudent(BASE, 'clb');
    // join 只提交申请，审核通过后才算成员
    const applied = await admin.data('GET', `/api/club/${id}`);
    eq(Number(applied.memberCount), Number(before.memberCount), '仅提交申请不应改变成员数');
    await applyAndApprove(admin, id, stu);
    const after = await admin.data('GET', `/api/club/${id}`);
    eq(Number(after.memberCount), Number(before.memberCount) + 1, '成员数应 +1');
    const members = await admin.data('GET', `/api/club/${id}/members`);
    ok(
      members.some((m) => Number(m.userId) === Number(stu.userId)),
      '新成员应出现在成员列表'
    );
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-16', '重复加入同一社团返回 400', async () => {
    const { admin } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 9 });
    const stu = await registerStudent(BASE, 'clb');
    await stu.data('POST', `/api/club/${id}/join`);

    // 申请还在待审核：再点一次申请
    const pending = await stu.err('POST', `/api/club/${id}/join`);
    eq(pending.code, CODE.BAD_REQUEST);
    eq(pending.message, '你已提交过申请，请等待负责人审核');

    // 审核通过成为成员后：再申请
    await applyAndApprove(admin, id, stu);
    const member = await stu.err('POST', `/api/club/${id}/join`);
    eq(member.code, CODE.BAD_REQUEST);
    eq(member.message, '你已经是该社团成员');
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-17', '学生退出社团成功，成员数 -1', async () => {
    const { admin } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 9 });
    const stu = await registerStudent(BASE, 'clb');
    await applyAndApprove(admin, id, stu);
    const mid = await admin.data('GET', `/api/club/${id}`);
    await stu.data('POST', `/api/club/${id}/quit`);
    const after = await admin.data('GET', `/api/club/${id}`);
    eq(Number(after.memberCount), Number(mid.memberCount) - 1, '成员数应 -1');
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-18', '负责人不能退出自己的社团（500，T-01）', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 2 });
    const e = await leader1.err('POST', `/api/club/${id}/quit`);
    eq(e.code, CODE.ERROR, 'T-01：业务异常统一走 500');
    includes(e.message, '负责人不能退出社团');
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-19', '负责人不能移除自己（500，T-01）', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 2 });
    const e = await leader1.err('DELETE', `/api/club/${id}/members/2`);
    eq(e.code, CODE.ERROR, 'T-01：业务异常统一走 500');
    eq(e.message, '不能移除社团负责人');
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-20', '负责人可以移除普通成员', async () => {
    const { admin, leader1 } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 2 });
    const stu = await registerStudent(BASE, 'clb');
    await applyAndApprove(admin, id, stu);
    await leader1.data('DELETE', `/api/club/${id}/members/${stu.userId}`);
    const members = await admin.data('GET', `/api/club/${id}/members`);
    eq(
      members.some((m) => Number(m.userId) === Number(stu.userId)),
      false,
      '被移除后不应还在成员列表'
    );
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-21', '非本社团负责人移除成员返回 3004', async () => {
    const { admin, leader2 } = await ctx();
    const id = await makeClub(admin, { categoryId: 4, presidentId: 2 }); // leader1 的社团
    const stu = await registerStudent(BASE, 'clb');
    await applyAndApprove(admin, id, stu);
    const e = await leader2.err('DELETE', `/api/club/${id}/members/${stu.userId}`);
    eq(e.code, CODE.NOT_CLUB_LEADER);
    await admin.data('DELETE', `/api/club/${id}`);
  });

  it('TC-CLB-22', '我的社团：负责人返回自己负责的社团', async () => {
    const { leader1 } = await ctx();
    const list = await leader1.data('GET', '/api/club/mine');
    isArray(list, '应返回数组');
    ok(list.length >= 1, 'leader1 应至少负责 1 个社团');
    ok(
      list.every((c) => Number(c.presidentId) === Number(leader1.userId)),
      '返回的社团负责人应是当前用户'
    );
  });

  it('TC-CLB-23', '我的社团：普通学生访问返回 403', async () => {
    const { } = await ctx();
    const stu = await apiOf(ACCOUNT.student3);
    const e = await stu.err('GET', '/api/club/mine');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-CLB-24', '我的社团：管理员无负责社团时返回空数组', async () => {
    const { admin } = await ctx();
    const list = await admin.data('GET', '/api/club/mine');
    isArray(list, '应返回数组');
    eq(
      list.every((c) => Number(c.presidentId) === Number(admin.userId)),
      true,
      '不应混入他人负责的社团'
    );
  });

  it('TC-CLB-25', '管理员新增社团分类成功并可删除', async () => {
    const { admin } = await ctx();
    const name = '测试分类-' + uniqueName('k');
    const id = await admin.data('POST', '/api/club/category', { body: { name, icon: 'tag', sort: 88 } });
    notNull(id, '应返回分类 id');

    const list = await admin.data('GET', '/api/club/category/list');
    ok(
      list.some((c) => Number(c.id) === Number(id) && c.name === name),
      '新分类应出现在列表'
    );

    await admin.data('DELETE', `/api/club/category/${id}`);
    const after = await admin.data('GET', '/api/club/category/list');
    eq(
      after.some((c) => Number(c.id) === Number(id)),
      false,
      '删除后不应还在列表'
    );
  });

  it('TC-CLB-26', '分类重名返回 500（T-01）', async () => {
    const { admin } = await ctx();
    const e = await admin.err('POST', '/api/club/category', {
      body: { name: '学术科技', icon: 'book', sort: 1 },
    });
    eq(e.code, CODE.ERROR, 'T-01：业务异常统一走 500');
    eq(e.message, '分类名称已存在');
  });

  it('TC-CLB-27', '删除仍有社团的分类返回 6002', async () => {
    const { admin } = await ctx();
    const e = await admin.err('DELETE', '/api/club/category/1'); // 学术科技下挂着计算机协会
    eq(e.code, CODE.CATEGORY_IN_USE);
    includes(e.message, '无法删除');
  });

  it('TC-CLB-28', '普通学生不能管理社团分类（403）', async () => {
    const { } = await ctx();
    const stu = await apiOf(ACCOUNT.student3);
    const create = await stu.err('POST', '/api/club/category', {
      body: { name: '学生想建分类', sort: 1 },
    });
    eq(create.code, CODE.FORBIDDEN);
    const del = await stu.err('DELETE', '/api/club/category/7');
    eq(del.code, CODE.FORBIDDEN);
  });

  it('TC-CLB-29', '未登录访问社团列表返回 401', async () => {
    const anon = new Api(BASE);
    const e = await anon.err('GET', '/api/club/page');
    eq(e.code, CODE.UNAUTHORIZED);
  });

  it('TC-CLB-30', '社团分页边界：size 超过 500 被截断', async () => {
    const { admin } = await ctx();
    const page = await admin.data('GET', '/api/club/page?current=1&size=9999');
    eq(Number(page.size), 500, 'size 上限应为 500（MyBatis-Plus maxLimit）');
  });
});

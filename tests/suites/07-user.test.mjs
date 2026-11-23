// TC-USR：用户管理与角色权限用例（全部接口仅 ADMIN 可访问）
//
// 数据策略：每个用例自己造用户（用户名带随机后缀），用完即删，不动种子 10 个账号。
// 注意 UserSaveDTO 的 roles 是角色码字符串数组（如 ['STUDENT']），不是角色 id。
import { describe, it, ok, eq, notNull, includes, isArray } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { uniqueName, registerStudent } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

let admin;
async function adminApi() {
  if (!admin) admin = await Api.of(BASE, ACCOUNT.admin, '123456');
  return admin;
}

let seq = 0;
/** 造一个用户，返回 { id, username } */
async function makeUser(api, overrides = {}) {
  seq += 1;
  const username = uniqueName('u');
  const body = {
    username,
    password: '123456',
    realName: '测试用户' + seq,
    studentNo: 'U' + Date.now().toString().slice(-8) + String(seq).padStart(2, '0'),
    gender: 1,
    phone: '138' + String(10000000 + Math.floor(Math.random() * 89999999)),
    email: `${username}@test.local`,
    college: '测试学院',
    major: '测试专业',
    className: '测试 2301',
    status: 1,
    roles: ['STUDENT'],
    ...overrides,
  };
  const id = await api.data('POST', '/api/user', { body });
  return { id, username };
}

describe('TC-USR 用户与角色权限管理', () => {
  it('TC-USR-01', '管理员分页查询用户返回 PageResult 且字段完整', async () => {
    const api = await adminApi();
    const page = await api.data('GET', '/api/user/page?current=1&size=5');
    for (const k of ['records', 'total', 'current', 'size', 'pages']) notNull(page[k], `应含 ${k}`);
    ok(page.records.length <= 5, 'size=5 时应最多 5 条');
    const u = page.records[0];
    for (const k of ['id', 'username', 'realName', 'studentNo', 'status']) notNull(u[k], `应含 ${k}`);
    isArray(u.roles, 'roles 应是数组');
  });

  it('TC-USR-02', '用户列表按 keyword 过滤命中账号或姓名', async () => {
    const api = await adminApi();
    const page = await api.data(
      'GET',
      `/api/user/page?keyword=${encodeURIComponent('student1')}&current=1&size=20`
    );
    ok(page.total >= 1, '应能搜到 student1');
    ok(
      page.records.every((u) =>
        `${u.username}${u.realName}${u.studentNo || ''}`.includes('student1')
      ),
      '结果都应与关键词相关'
    );
  });

  it('TC-USR-03', '用户列表按状态过滤只返回该状态', async () => {
    const api = await adminApi();
    const page = await api.data('GET', '/api/user/page?status=1&current=1&size=20');
    ok(
      page.records.every((u) => Number(u.status) === 1),
      'status=1 时应只返回启用用户'
    );
  });

  it('TC-USR-04', '用户列表按角色过滤只返回该角色', async () => {
    const api = await adminApi();
    const page = await api.data('GET', '/api/user/page?roleCode=ADMIN&current=1&size=50');
    ok(page.total >= 1, '应至少有一个管理员');
    ok(
      page.records.every((u) => (u.roles || []).includes('ADMIN')),
      'roleCode=ADMIN 时结果都应含 ADMIN 角色'
    );
  });

  it('TC-USR-05', '用户详情返回角色码与角色名', async () => {
    const api = await adminApi();
    const u = await api.data('GET', '/api/user/1');
    eq(u.username, 'admin');
    isArray(u.roles, 'roles 应是数组');
    isArray(u.roleNames, 'roleNames 应是数组');
    ok(u.roles.includes('ADMIN'), 'admin 应含 ADMIN 角色');
  });

  it('TC-USR-06', '不存在的用户详情返回 404', async () => {
    const api = await adminApi();
    const e = await api.err('GET', '/api/user/999999');
    eq(e.code, CODE.NOT_FOUND);
    eq(e.message, '用户不存在');
  });

  it('TC-USR-07', '新增用户成功并按传入角色码绑定角色', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api, { roles: ['STUDENT', 'LEADER'] });
    const u = await api.data('GET', `/api/user/${id}`);
    eq(u.username, username);
    ok(u.roles.includes('STUDENT'), '应有 STUDENT 角色');
    ok(u.roles.includes('LEADER'), '应有 LEADER 角色');
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-08', '新增用户账号重复返回 1004', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api);
    const e = await api.err('POST', '/api/user', {
      body: {
        username,
        password: '123456',
        realName: '重名用户',
        studentNo: 'DUP' + Date.now().toString().slice(-8),
        gender: 1,
        phone: '13800001234',
        status: 1,
        roles: ['STUDENT'],
      },
    });
    eq(e.code, CODE.USERNAME_EXISTS);
    eq(e.message, '账号已存在');
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-09', '新增用户学号重复返回 1005', async () => {
    const api = await adminApi();
    const { id } = await makeUser(api);
    const u = await api.data('GET', `/api/user/${id}`);
    const e = await api.err('POST', '/api/user', {
      body: {
        username: uniqueName('u'),
        password: '123456',
        realName: '学号冲突',
        studentNo: u.studentNo,
        gender: 1,
        phone: '13800001235',
        status: 1,
        roles: ['STUDENT'],
      },
    });
    eq(e.code, CODE.STUDENT_NO_EXISTS);
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-10', '新增用户缺少必填字段被参数校验拦截（400）', async () => {
    const api = await adminApi();
    const e = await api.err('POST', '/api/user', {
      body: { username: '', realName: '', status: null },
    });
    eq(e.code, CODE.BAD_REQUEST);
  });

  it('TC-USR-11', '禁用用户后该账号无法登录（1002）', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api);
    await api.data('PUT', `/api/user/${id}/status?status=0`);
    const anon = new Api(BASE);
    const e = await anon.err('POST', '/api/auth/login', { body: { username, password: '123456' } });
    eq(e.code, CODE.ACCOUNT_DISABLED);
    // 复原并删除
    await api.data('PUT', `/api/user/${id}/status?status=1`);
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-12', '启用用户后该账号可以登录', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api);
    await api.data('PUT', `/api/user/${id}/status?status=0`);
    await api.data('PUT', `/api/user/${id}/status?status=1`);
    const u = await Api.of(BASE, username, '123456');
    notNull(u.token, '启用后应能登录拿到 token');
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-13', '管理员不能删除当前登录账号（400）', async () => {
    const api = await adminApi();
    const e = await api.err('DELETE', '/api/user/1');
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '不能删除当前登录账号');
  });

  it('TC-USR-14', '管理员不能修改当前登录账号的状态（400）', async () => {
    const api = await adminApi();
    const e = await api.err('PUT', '/api/user/1/status?status=0');
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '不能修改当前登录账号的状态');
  });

  it('TC-USR-15', '重置密码返回新密码且新密码可登录', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api);
    const newPwd = await api.data('PUT', `/api/user/${id}/reset-password`);
    notNull(newPwd, '应返回新密码');
    ok(typeof newPwd === 'string' && newPwd.length >= 6, `新密码应至少 6 位，实际 ${newPwd}`);
    const u = await Api.of(BASE, username, newPwd);
    notNull(u.token, '用新密码应能登录');
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-16', '更新用户角色后详情与登录态角色同步', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api, { roles: ['STUDENT'] });
    await api.data('PUT', `/api/user/${id}/roles`, { body: ['LEADER'] });
    const u = await api.data('GET', `/api/user/${id}`);
    eq(u.roles.includes('STUDENT'), false, '原 STUDENT 角色应被替换掉');
    eq(u.roles.includes('LEADER'), true, '应绑定 LEADER 角色');

    const login = await Api.of(BASE, username, '123456');
    ok(login.roles.includes('LEADER'), '重新登录后 JWT 里应带 LEADER');
    await api.data('DELETE', `/api/user/${id}`);
  });

  it('TC-USR-17', '删除用户后该用户查不到（404）且不能登录', async () => {
    const api = await adminApi();
    const { id, username } = await makeUser(api);
    await api.data('DELETE', `/api/user/${id}`);
    const e = await api.err('GET', `/api/user/${id}`);
    eq(e.code, CODE.NOT_FOUND);

    const anon = new Api(BASE);
    const le = await anon.err('POST', '/api/auth/login', { body: { username, password: '123456' } });
    eq(le.code, CODE.LOGIN_FAILED);
  });

  it('TC-USR-18', '角色列表返回 3 个角色及其权限 id', async () => {
    const api = await adminApi();
    const roles = await api.data('GET', '/api/user/roles');
    isArray(roles, '应返回数组');
    eq(roles.length, 3, '应有 ADMIN / LEADER / STUDENT 三个角色');
    const codes = roles.map((r) => r.roleCode);
    ok(codes.includes('ADMIN') && codes.includes('LEADER') && codes.includes('STUDENT'), '角色码应齐全');
    ok(roles.every((r) => Array.isArray(r.permissionIds)), '每个角色都应带 permissionIds');
  });

  it('TC-USR-19', '权限列表返回带 routePath 的完整权限项', async () => {
    const api = await adminApi();
    const perms = await api.data('GET', '/api/user/permissions');
    isArray(perms, '应返回数组');
    ok(perms.length >= 13, `种子应有 13 个权限，实际 ${perms.length}`);
    const p = perms[0];
    for (const k of ['id', 'permCode', 'permName', 'permType']) notNull(p[k], `应含 ${k}`);
    ok(
      perms.every((x) => typeof x.permCode === 'string'),
      '每个权限都应有 permCode'
    );
  });

  it('TC-USR-20', '修改角色权限成功并反映到角色列表', async () => {
    const api = await adminApi();
    const roles = await api.data('GET', '/api/user/roles');
    const student = roles.find((r) => r.roleCode === 'STUDENT');
    notNull(student, '需要 STUDENT 角色');
    const original = [...student.permissionIds].sort((a, b) => a - b);

    const next = [11, 12]; // 取消 activity:comment(13)
    await api.data('PUT', `/api/user/roles/${student.id}/permissions`, { body: next });
    const after = await api.data('GET', '/api/user/roles');
    const updated = after.find((r) => r.roleCode === 'STUDENT');
    eq(
      JSON.stringify([...updated.permissionIds].sort((a, b) => a - b)),
      JSON.stringify(next),
      '权限应被替换为传入的集合'
    );

    // 复原
    await api.data('PUT', `/api/user/roles/${student.id}/permissions`, { body: original });
  });

  it('TC-USR-21', '修改不存在的角色权限返回 404', async () => {
    const api = await adminApi();
    const e = await api.err('PUT', '/api/user/roles/999999/permissions', { body: [1] });
    eq(e.code, CODE.NOT_FOUND);
    eq(e.message, '角色不存在');
  });

  it('TC-USR-22', 'ADMIN 角色的权限不可修改（400）', async () => {
    const api = await adminApi();
    const e = await api.err('PUT', '/api/user/roles/1/permissions', { body: [1] });
    eq(e.code, CODE.BAD_REQUEST);
    eq(e.message, '超级管理员权限不可修改');
  });

  it('TC-USR-23', '普通学生访问用户管理接口全部返回 403', async () => {
    const stu = await registerStudent(BASE, 'usr');
    const paths = [
      ['GET', '/api/user/page'],
      ['GET', '/api/user/1'],
      ['GET', '/api/user/roles'],
      ['GET', '/api/user/permissions'],
    ];
    for (const [method, path] of paths) {
      const e = await stu.err(method, path);
      eq(e.code, CODE.FORBIDDEN, `${method} ${path} 应返回 403`);
    }
  });

  it('TC-USR-24', '负责人访问用户管理接口返回 403', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('GET', '/api/user/page');
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-USR-25', '未登录访问用户管理接口返回 401', async () => {
    const anon = new Api(BASE);
    const e = await anon.err('GET', '/api/user/page');
    eq(e.code, CODE.UNAUTHORIZED);
  });

  it('TC-USR-26', '用户分页 size 超上限被截断到 500', async () => {
    const api = await adminApi();
    const page = await api.data('GET', '/api/user/page?current=1&size=99999');
    eq(Number(page.size), 500, 'size 上限应为 500');
  });

  it('TC-USR-27', '分页页码超出总页数时返回空列表', async () => {
    const api = await adminApi();
    const page = await api.data('GET', '/api/user/page?current=9999&size=10');
    eq(page.records.length, 0, '超出页码应返回空记录');
    ok(page.total >= 10, 'total 仍应是全量总数');
  });
});

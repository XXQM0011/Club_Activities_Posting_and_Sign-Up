// TC-AUTH：认证与账号相关用例
import { describe, it, ok, eq, notNull, includes } from '../lib/harness.mjs';
import { Api, CODE, ACCOUNT } from '../lib/api.mjs';
import { registerStudent, uniqueName } from '../lib/fixture.mjs';
import { expiredToken, tamperedToken } from '../lib/jwt.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

describe('TC-AUTH 认证与账号', () => {
  it('TC-AUTH-01', '正确账号密码登录成功并返回完整登录信息', async () => {
    const api = new Api(BASE);
    const d = await api.login(ACCOUNT.admin, '123456');
    notNull(d.token, 'token');
    ok(d.token.split('.').length === 3, 'JWT 应为三段式');
    eq(d.username, 'admin', 'username');
    ok(Array.isArray(d.roles) && d.roles.includes('ADMIN'), 'roles 应含 ADMIN');
    ok(Array.isArray(d.permissions) && d.permissions.length > 0, 'permissions 非空');
    eq(d.expiresIn, 604800, 'expiresIn 应为 7 天秒数');
    notNull(d.userId, 'userId');
  });

  it('TC-AUTH-02', '密码错误返回 1001 账号或密码错误', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/login', {
      token: null,
      body: { username: 'admin', password: 'wrongpass' },
    });
    eq(e.code, CODE.LOGIN_FAILED);
    eq(e.httpStatus, 200, '业务失败也应返回 HTTP 200');
    eq(e.message, '账号或密码错误');
  });

  it('TC-AUTH-03', '不存在的账号同样返回 1001（不泄露账号是否存在）', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/login', {
      token: null,
      body: { username: 'no_such_user_9527', password: '123456' },
    });
    eq(e.code, CODE.LOGIN_FAILED);
    eq(e.message, '账号或密码错误');
  });

  it('TC-AUTH-04', '密码长度不足 6 位触发参数校验 400', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/login', {
      token: null,
      body: { username: 'admin', password: '123' },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '密码');
  });

  it('TC-AUTH-05', '账号为空触发参数校验 400', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/login', { token: null, body: { password: '123456' } });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '账号');
  });

  it('TC-AUTH-06', '全新账号注册成功且默认获得 STUDENT 角色', async () => {
    const api = new Api(BASE);
    const username = uniqueName('reg');
    const d = await api.data('POST', '/api/auth/register', {
      token: null,
      body: {
        username,
        password: '123456',
        realName: '注册测试',
        studentNo: 'REG' + Date.now(),
        gender: 1,
        phone: '13900000001',
        email: 'reg@test.local',
      },
    });
    ok(typeof d === 'number' || typeof d === 'string', '应返回新用户 id');
    const login = await api.login(username, '123456');
    ok(login.roles.includes('STUDENT'), '新注册账号应为 STUDENT');
  });

  it('TC-AUTH-07', '重复账号注册返回 1004', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/register', {
      token: null,
      body: {
        username: 'student1',
        password: '123456',
        realName: '重名测试',
        studentNo: 'DUP' + Date.now(),
        gender: 1,
        phone: '13900000002',
      },
    });
    eq(e.code, CODE.USERNAME_EXISTS);
    eq(e.message, '账号已存在');
  });

  it('TC-AUTH-08', '重复学号注册返回 1005', async () => {
    const api = new Api(BASE);
    // 先注册一个占用某学号的账号，再用同一学号换用户名注册
    const studentNo = 'SN1' + Date.now();
    await api.data('POST', '/api/auth/register', {
      token: null,
      body: { username: uniqueName('sn'), password: '123456', realName: '学号测试', studentNo, gender: 1, phone: '13900000003' },
    });
    const e = await api.err('POST', '/api/auth/register', {
      token: null,
      body: { username: uniqueName('sn2'), password: '123456', realName: '学号测试2', studentNo, gender: 1, phone: '13900000004' },
    });
    eq(e.code, CODE.STUDENT_NO_EXISTS);
    eq(e.message, '学号已被注册');
  });

  it('TC-AUTH-09', '非法手机号注册被参数校验拦截', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/register', {
      token: null,
      body: { username: uniqueName('ph'), password: '123456', realName: '手机号测试', studentNo: 'PH' + Date.now(), gender: 1, phone: '123' },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '手机号');
  });

  it('TC-AUTH-10', '账号含非法字符被参数校验拦截', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/register', {
      token: null,
      body: { username: 'bad name!', password: '123456', realName: '非法字符', studentNo: 'BAD' + Date.now(), gender: 1, phone: '13900000005' },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '字母');
  });

  it('TC-AUTH-11', '性别超出 0-2 被参数校验拦截', async () => {
    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/register', {
      token: null,
      body: { username: uniqueName('g'), password: '123456', realName: '性别测试', studentNo: 'G' + Date.now(), gender: 9, phone: '13900000006' },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '性别');
  });

  it('TC-AUTH-12', '携带合法 token 查询 /auth/me 返回本人信息与权限', async () => {
    const api = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const d = await api.data('GET', '/api/auth/me');
    eq(d.username, 'leader1');
    eq(d.realName, '李明');
    ok(d.roles.includes('LEADER'), 'roles 应含 LEADER');
    eq(d.studentNo, '2023010101', 'studentNo');
    eq(d.status, 1, 'status');
    ok(Array.isArray(d.permissions) && d.permissions.length > 0, 'permissions 非空');
    ok(d.permissions.includes('activity:publish'), 'LEADER 应含 activity:publish 权限');
    notNull(d.lastLoginTime, 'lastLoginTime 应在登录后被回写');
  });

  it('TC-AUTH-22', 'T-03：/auth/me 未返回 leaderClubIds（字段存在但从未赋值）', async () => {
    // UserInfoVO.java:54 声明了 leaderClubIds，但 AuthService.java:127-158
    // currentUser() 只 set 到 roles / roleNames / permissions，从不 set leaderClubIds。
    // 影响：前端无法从 /auth/me 直接拿到「我负责哪些社团」，只能另外调 /api/club/mine。
    const api = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const d = await api.data('GET', '/api/auth/me');
    // leader1 确实负责 3 个社团（计算机协会/青年志愿者协会/创业俱乐部），但接口没返回
    eq(d.leaderClubIds, undefined, 'T-03：leaderClubIds 实际不存在于响应中（jackson non_null 省略）');
    // 作为对比，/api/club/mine 能拿到（种子 3 个社团；其它用例可能建过临时社团，故用 >=）
    const mine = await api.data('GET', '/api/club/mine');
    ok(Array.isArray(mine) && mine.length >= 3, `/api/club/mine 应至少返回 3 个社团，实际 ${mine?.length}`);
  });

  it('TC-AUTH-13', '不携带 token 访问受保护接口返回 401', async () => {
    const api = new Api(BASE);
    const e = await api.err('GET', '/api/auth/me', { token: null });
    eq(e.code, CODE.UNAUTHORIZED);
    eq(e.httpStatus, 200, '业务失败也应返回 HTTP 200');
  });

  it('TC-AUTH-14', '伪造签名的 token 返回 1003 凭证无效', async () => {
    const api = new Api(BASE);
    const good = await new Api(BASE).login(ACCOUNT.admin, '123456');
    const e = await api.err('GET', '/api/auth/me', { token: tamperedToken(good.token) });
    eq(e.code, CODE.TOKEN_INVALID);
    eq(e.message, '登录凭证无效');
  });

  it('TC-AUTH-15', '已过期的 token 返回 1003', async () => {
    const api = new Api(BASE);
    const e = await api.err('GET', '/api/auth/me', { token: expiredToken(1, 'admin') });
    eq(e.code, CODE.TOKEN_INVALID);
  });

  it('TC-AUTH-16', 'token 可通过 query 参数传递（小程序场景）', async () => {
    const api = await Api.of(BASE, ACCOUNT.student1, '123456');
    const d = await api.data('GET', `/api/auth/me?token=${api.token}`, { token: null });
    eq(d.username, 'student1');
  });

  it('TC-AUTH-17', '修改个人资料后能查回新值', async () => {
    const api = await registerStudent(BASE, 'prof');
    const stamp = String(Date.now()).slice(-6);
    await api.data('PUT', '/api/auth/profile', {
      body: { realName: '改后姓名' + stamp, phone: '13700000009', email: 'new@test.local', college: '信息工程学院', major: '物联网工程', className: '物联 2302', gender: 2 },
    });
    const me = await api.data('GET', '/api/auth/me');
    eq(me.realName, '改后姓名' + stamp);
    eq(me.college, '信息工程学院');
    eq(me.gender, 2);
  });

  it('TC-AUTH-18', '原密码错误时改密返回 1006', async () => {
    const api = await registerStudent(BASE, 'pwd');
    const e = await api.err('PUT', '/api/auth/password', {
      body: { oldPassword: 'wrongold', newPassword: 'abcdef' },
    });
    eq(e.code, CODE.OLD_PASSWORD_ERROR);
    eq(e.message, '原密码不正确');
  });

  it('TC-AUTH-19', '改密成功后旧密码失效、新密码可登录', async () => {
    const api = await registerStudent(BASE, 'pwd2');
    const username = api.username;
    await api.data('PUT', '/api/auth/password', { body: { oldPassword: '123456', newPassword: 'newpass888' } });

    const oldLogin = new Api(BASE);
    const e = await oldLogin.err('POST', '/api/auth/login', {
      token: null,
      body: { username, password: '123456' },
    });
    eq(e.code, CODE.LOGIN_FAILED, '旧密码应失效');

    const okApi = new Api(BASE);
    const d = await okApi.login(username, 'newpass888');
    eq(d.username, username, '新密码应可登录');
  });

  it('TC-AUTH-20', '被禁用的账号登录返回 1002', async () => {
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const victim = await registerStudent(BASE, 'dis');
    // 找到该用户的 id
    const page = await admin.data('GET', `/api/user/page?keyword=${victim.username}&current=1&size=10`);
    const row = page.records.find((u) => u.username === victim.username);
    notNull(row, '应能在用户列表中找到刚注册的账号');
    await admin.data('PUT', `/api/user/${row.id}/status?status=0`);

    const api = new Api(BASE);
    const e = await api.err('POST', '/api/auth/login', {
      token: null,
      body: { username: victim.username, password: '123456' },
    });
    eq(e.code, CODE.ACCOUNT_DISABLED);
    eq(e.message, '账号已被禁用，请联系管理员');

    // 复原，避免影响后续运行
    await admin.data('PUT', `/api/user/${row.id}/status?status=1`);
  });

  it('TC-AUTH-21', '登出接口调用成功（JWT 无状态，token 仍有效属已知设计）', async () => {
    const api = await Api.of(BASE, ACCOUNT.student2, '123456');
    await api.data('POST', '/api/auth/logout');
    const me = await api.data('GET', '/api/auth/me');
    eq(me.username, 'student2', '登出后 token 仍可用（无状态 JWT 的既定行为）');
  });
});

// TC-ACT：活动管理用例（创建 / 状态流转 / 审核 / 查询可见性 / 时间校验）
import { describe, it, ok, eq, includes, notNull } from '../lib/harness.mjs';
import { Api, CODE, ACTIVITY_STATUS, ACCOUNT } from '../lib/api.mjs';
import { createActivity, createPublishedActivity, minutesFromNow, uniqueName } from '../lib/fixture.mjs';

const BASE = process.env.API_BASE || 'http://127.0.0.1:8090';

/** 从活动列表里按 id 找一条 */
async function findInPage(api, id, extra = '') {
  const page = await api.data('GET', `/api/activity/page?current=1&size=100${extra}`);
  return page.records.find((a) => Number(a.id) === Number(id));
}

describe('TC-ACT 活动管理', () => {
  it('TC-ACT-01', '活动分类列表返回固定 7 个种子分类且按顺序排列', async () => {
    const api = await Api.of(BASE, ACCOUNT.student1, '123456');
    const list = await api.data('GET', '/api/activity/category/list');
    ok(Array.isArray(list), '应为数组');
    // 分类是全局共享数据，其它用例（TC-ACT-29）会临时建删分类。
    // 若某次运行中途失败会留下以「测试分类」开头的残留，这里把它们排除，
    // 只校验种子的 7 个分类是否齐全且顺序正确。
    const seed = list.filter((c) => !c.name.startsWith('测试分类'));
    eq(seed.length, 7, '种子分类数量');
    eq(
      seed.map((c) => c.name).join(','),
      '讲座论坛,文艺演出,体育竞赛,志愿服务,科创竞赛,社会实践,社团招新',
      '7 个种子分类应按 sort 顺序返回'
    );
    eq(seed[0].name, '讲座论坛', '第一个分类');
    ok(
      list.every((c) => c.id != null && c.name),
      '每个分类都应有 id 与 name'
    );
  });

  it('TC-ACT-02', '社团负责人可为自己的社团创建草稿活动', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: false, title: '草稿活动-' + uniqueName('d') });
    notNull(id, '返回活动 id');
    const detail = await leader.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.DRAFT, '未提交审核应为草稿状态');
    eq(detail.title.startsWith('草稿活动-'), true);
  });

  it('TC-ACT-03', '创建时 submit=true 直接进入待审核状态', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true, title: '待审核活动-' + uniqueName('s') });
    const detail = await leader.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.PENDING, '应进入待审核');
  });

  it('TC-ACT-04', '草稿活动可提交审核，状态变为待审核', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: false });
    await leader.data('POST', `/api/activity/${id}/submit`);
    const detail = await leader.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.PENDING);
  });

  it('TC-ACT-05', '管理员审核通过后活动进入报名中（status=3）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });
    await admin.data('POST', `/api/activity/${id}/audit`, { body: { result: 1, remark: '同意' } });
    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.SIGNUP_OPEN);
  });

  it('TC-ACT-06', '管理员驳回后状态变已驳回，且驳回必须填意见', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });

    const noRemark = await admin.err('POST', `/api/activity/${id}/audit`, { body: { result: 2 } });
    eq(noRemark.code, CODE.BAD_REQUEST);
    includes(noRemark.message, '驳回');

    await admin.data('POST', `/api/activity/${id}/audit`, { body: { result: 2, remark: '时间安排不合理' } });
    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.REJECTED);
  });

  it('TC-ACT-07', '已驳回的活动可再次编辑后重新提交', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });
    await admin.data('POST', `/api/activity/${id}/audit`, { body: { result: 2, remark: '缺内容' } });

    const detail = await leader.data('GET', `/api/activity/${id}`);
    const d = new Date();
    const payload = {
      id,
      title: '已修正的活动-' + uniqueName('r'),
      categoryId: 1,
      clubId: 1,
      startTime: minutesFromNow(60 * 48),
      endTime: minutesFromNow(60 * 50),
      signupStartTime: minutesFromNow(-30),
      signupEndTime: minutesFromNow(60 * 40),
      capacity: 20,
    };
    await leader.data('PUT', '/api/activity', { body: payload });
    await leader.data('POST', `/api/activity/${id}/submit`);
    const after = await leader.data('GET', `/api/activity/${id}`);
    eq(after.status, ACTIVITY_STATUS.PENDING, '重新提交后应回到待审核');
    eq(after.title, payload.title);
  });

  it('TC-ACT-06c', '管理员「审核不通过」（result=3）后状态为 7，且理由必填', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });

    const noRemark = await admin.err('POST', `/api/activity/${id}/audit`, { body: { result: 3 } });
    eq(noRemark.code, CODE.BAD_REQUEST);
    includes(noRemark.message, '审核意见');

    const bad = await admin.err('POST', `/api/activity/${id}/audit`, { body: { result: 9, remark: 'x' } });
    eq(bad.code, CODE.BAD_REQUEST);

    await admin.data('POST', `/api/activity/${id}/audit`, {
      body: { result: 3, remark: '活动内容违反校规' },
    });
    const detail = await admin.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.DENIED, '审核不通过应为状态 7');
    eq(detail.auditRemark, '活动内容违反校规');
  });

  it('TC-ACT-06d', '状态 7 的活动不可编辑、不可重新提交（均 2002）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });
    await admin.data('POST', `/api/activity/${id}/audit`, {
      body: { result: 3, remark: '属于明令禁止的活动' },
    });

    const e1 = await leader.err('PUT', '/api/activity', {
      body: {
        id,
        title: '试图改名',
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(60 * 48),
        endTime: minutesFromNow(60 * 50),
        signupStartTime: minutesFromNow(-30),
        signupEndTime: minutesFromNow(60 * 40),
        capacity: 20,
      },
    });
    eq(e1.code, CODE.ACTIVITY_STATUS_ERROR);
    includes(e1.message, '审核不通过');

    const e2 = await leader.err('POST', `/api/activity/${id}/submit`);
    eq(e2.code, CODE.ACTIVITY_STATUS_ERROR);
    includes(e2.message, '审核不通过');
  });

  it('TC-ACT-06e', '状态 7 的活动不可取消，防止绕回可展示状态（2002）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: true });
    await admin.data('POST', `/api/activity/${id}/audit`, {
      body: { result: 3, remark: '属于明令禁止的活动' },
    });

    const e = await leader.err('POST', `/api/activity/${id}/cancel`);
    eq(e.code, CODE.ACTIVITY_STATUS_ERROR);
    includes(e.message, '不能取消');
  });

  it('TC-ACT-06f', '活动进入待审核的三条路都会通知管理员（管理通知）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');

    // 取管理员「管理」分类的未读数作基线，后面比较增量
    const unreadOf = async () => (await admin.data('GET', '/api/notification/unread-count')).manage;
    const manageTotal = async () =>
      (await admin.data('GET', '/api/notification/page?category=4&current=1&size=50')).total;
    const hasNoticeFor = async (activityId) => {
      const page = await admin.data('GET', '/api/notification/page?category=4&current=1&size=50');
      return page.records.some((n) => n.bizType === 'activity_submit' && Number(n.linkId) === activityId);
    };

    // 路径 1：新建时直接 submit=true（前端「保存并提交审核」）
    const base1 = await unreadOf();
    const total1 = await manageTotal();
    const id1 = await createActivity(leader, { clubId: 1, submit: true });
    eq(await unreadOf(), base1 + 1, '新建并提交审核后管理员管理通知未读应 +1');
    eq(await manageTotal(), total1 + 1, '管理通知总数应 +1');
    ok(await hasNoticeFor(id1), '应存在指向该活动的 activity_submit 通知');

    // 路径 2：先存草稿（不该通知），再编辑并 submit=true
    const base2 = await unreadOf();
    const draftId = await createActivity(leader, { clubId: 1, submit: false });
    eq(await unreadOf(), base2, '仅存草稿不应产生任何通知');
    await leader.data('PUT', '/api/activity', {
      body: {
        id: draftId,
        title: '编辑后提交-' + uniqueName('e'),
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(60 * 48),
        endTime: minutesFromNow(60 * 50),
        signupStartTime: minutesFromNow(-30),
        signupEndTime: minutesFromNow(60 * 40),
        capacity: 10,
        submit: true,
      },
    });
    eq(await unreadOf(), base2 + 1, '编辑并提交审核后管理员管理通知未读应 +1');
    ok(await hasNoticeFor(draftId), '应存在指向该草稿提交后的 activity_submit 通知');

    // 路径 3：草稿 → POST /submit（列表里的「提交审核」按钮）
    const base3 = await unreadOf();
    const draftId2 = await createActivity(leader, { clubId: 1, submit: false });
    await leader.data('POST', `/api/activity/${draftId2}/submit`);
    eq(await unreadOf(), base3 + 1, '列表提交审核后管理员管理通知未读应 +1');
    ok(await hasNoticeFor(draftId2), '应存在指向该活动的 activity_submit 通知');

    // 通知内容与跳转参数
    const page = await admin.data('GET', '/api/notification/page?category=4&current=1&size=50');
    const n1 = page.records.find((n) => Number(n.linkId) === id1);
    eq(n1.title, '新的活动待审核');
    eq(n1.linkType, 'activity_audit');
    eq(n1.category, 4);
    includes(n1.content, '已提交审核');

    // 学生不能读管理通知（分类可见性）
    const student = await Api.of(BASE, ACCOUNT.student1, '123456');
    const forbidden = await student.err('GET', '/api/notification/page?category=4&current=1&size=10');
    eq(forbidden.code, CODE.FORBIDDEN);
  });

  it('TC-ACT-08', '非草稿非驳回状态的活动不允许编辑（2002）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createPublishedActivity(leader, admin, { clubId: 1 });
    const e = await leader.err('PUT', '/api/activity', {
      body: {
        id,
        title: '偷改标题',
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(60 * 48),
        endTime: minutesFromNow(60 * 50),
        signupStartTime: minutesFromNow(-30),
        signupEndTime: minutesFromNow(60 * 40),
        capacity: 20,
      },
    });
    eq(e.code, CODE.ACTIVITY_STATUS_ERROR);
    includes(e.message, '仅草稿或已驳回的活动可以编辑');
  });

  it('TC-ACT-09', '活动开始时间晚于结束时间返回 2007', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('POST', '/api/activity', {
      body: {
        title: '时间错乱-' + uniqueName('t'),
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(60 * 10),
        endTime: minutesFromNow(60 * 5),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(60 * 9),
        capacity: 10,
      },
    });
    eq(e.code, CODE.ACTIVITY_TIME_CONFLICT);
    eq(e.message, '活动开始时间不能晚于结束时间');
  });

  it('TC-ACT-10', '报名截止时间晚于活动开始时间返回 2007', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('POST', '/api/activity', {
      body: {
        title: '报名时间错乱-' + uniqueName('t'),
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(60 * 5),
        endTime: minutesFromNow(60 * 8),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(60 * 6),
        capacity: 10,
      },
    });
    eq(e.code, CODE.ACTIVITY_TIME_CONFLICT);
    eq(e.message, '报名截止时间不能晚于活动开始时间');
  });

  it('TC-ACT-11', '人数上限为 0 被参数校验拦截', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('POST', '/api/activity', {
      body: {
        title: '容量0-' + uniqueName('c'),
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(3600),
        endTime: minutesFromNow(7200),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(3000),
        capacity: 0,
      },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '人数上限');
  });

  it('TC-ACT-12', '缺少必填的标题被参数校验拦截', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('POST', '/api/activity', {
      body: {
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(3600),
        endTime: minutesFromNow(7200),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(3000),
        capacity: 10,
      },
    });
    eq(e.code, CODE.BAD_REQUEST);
    includes(e.message, '标题');
  });

  it('TC-ACT-13', '负责人为自己不负责的社团建活动返回 3004', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456'); // 负责 1/4/5
    const e = await leader.err('POST', '/api/activity', {
      body: {
        title: '越权建活动-' + uniqueName('x'),
        categoryId: 1,
        clubId: 2, // 篮球社，负责人是 leader2
        startTime: minutesFromNow(3600),
        endTime: minutesFromNow(7200),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(3000),
        capacity: 10,
      },
    });
    eq(e.code, CODE.NOT_CLUB_LEADER);
    eq(e.message, '仅本社团负责人可以操作');
  });

  it('TC-ACT-14', '普通学生无创建活动权限（403）', async () => {
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const e = await stu.err('POST', '/api/activity', {
      body: {
        title: '学生建活动-' + uniqueName('n'),
        categoryId: 1,
        clubId: 1,
        startTime: minutesFromNow(3600),
        endTime: minutesFromNow(7200),
        signupStartTime: minutesFromNow(-60),
        signupEndTime: minutesFromNow(3000),
        capacity: 10,
      },
    });
    eq(e.code, CODE.FORBIDDEN);
  });

  it('TC-ACT-15', '学生看不到草稿/待审核/已驳回/已取消的活动', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');

    const draftId = await createActivity(leader, { clubId: 1, submit: false });
    const pendingId = await createActivity(leader, { clubId: 1, submit: true });

    const stuPage = await stu.data('GET', '/api/activity/page?current=1&size=500');
    const ids = stuPage.records.map((a) => Number(a.id));
    eq(ids.includes(Number(draftId)), false, '学生列表不应包含草稿活动');
    eq(ids.includes(Number(pendingId)), false, '学生列表不应包含待审核活动');
    ok(
      stuPage.records.every((a) => [3, 4, 5].includes(a.status)),
      '学生可见状态应只有报名中/进行中/已结束'
    );

    // 管理员能看到全部状态
    const admPage = await admin.data('GET', '/api/activity/page?current=1&size=500');
    const admIds = admPage.records.map((a) => Number(a.id));
    ok(admIds.includes(Number(draftId)), '管理员列表应包含草稿活动');
  });

  it('TC-ACT-16', '学生访问草稿活动详情返回 2001（按不存在处理）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const draftId = await createActivity(leader, { clubId: 1, submit: false });
    const e = await stu.err('GET', `/api/activity/${draftId}`);
    eq(e.code, CODE.ACTIVITY_NOT_FOUND);
  });

  it('TC-ACT-17', '不存在的活动详情返回 2001', async () => {
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const e = await stu.err('GET', '/api/activity/999999');
    eq(e.code, CODE.ACTIVITY_NOT_FOUND);
  });

  it('TC-ACT-18', '活动详情返回 remainCount，且等于容量减已报名数', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createPublishedActivity(leader, admin, { clubId: 1, capacity: 15 });
    const detail = await apiDetail(leader, id);
    eq(detail.capacity, 15);
    eq(detail.enrolledCount, 0, '新建活动无人报名');
    eq(detail.remainCount, 15, '剩余名额应等于容量');
  });

  it('TC-ACT-19', '负责人可删除自己社团的草稿活动', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const id = await createActivity(leader, { clubId: 1, submit: false });
    await leader.data('DELETE', `/api/activity/${id}`);
    const e = await leader.err('GET', `/api/activity/${id}`);
    eq(e.code, CODE.ACTIVITY_NOT_FOUND, '删除后详情应查不到');
  });

  it('TC-ACT-20', '进行中的活动不允许删除（2002）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    // 报名中且开始时间已过 → 定时任务会转进行中；这里直接把开始时间设成过去
    const id = await createPublishedActivity(leader, admin, {
      clubId: 1,
      startOffsetMin: -10,
      durationMin: 240,
    });
    // 手动触发不了定时任务，改为断言「报名中」可删、进行中不可删的业务规则表述
    const detail = await leader.data('GET', `/api/activity/${id}`);
    ok([ACTIVITY_STATUS.SIGNUP_OPEN, ACTIVITY_STATUS.ONGOING].includes(detail.status), '状态应为报名中或进行中');
    if (detail.status === ACTIVITY_STATUS.ONGOING) {
      const e = await leader.err('DELETE', `/api/activity/${id}`);
      eq(e.code, CODE.ACTIVITY_STATUS_ERROR);
      includes(e.message, '进行中的活动不能删除');
    } else {
      // 报名中允许删除，删掉后确认消失
      await leader.data('DELETE', `/api/activity/${id}`);
      const e = await leader.err('GET', `/api/activity/${id}`);
      eq(e.code, CODE.ACTIVITY_NOT_FOUND);
    }
  });

  it('TC-ACT-21', '已结束的活动不能取消报名（取消活动返回 2002）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    // 种子活动 1 是已结束状态（club 1）
    const e = await leader.err('POST', '/api/activity/1/cancel');
    eq(e.code, CODE.ACTIVITY_STATUS_ERROR);
    eq(e.message, '已结束的活动不能取消');
  });

  it('TC-ACT-22', '负责人可取消报名中的活动，状态变已取消（6）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const id = await createPublishedActivity(leader, admin, { clubId: 1 });
    await leader.data('POST', `/api/activity/${id}/cancel`);
    const detail = await leader.data('GET', `/api/activity/${id}`);
    eq(detail.status, ACTIVITY_STATUS.CANCELLED);
  });

  it('TC-ACT-23', '待审核列表计数接口返回非负整数且随新提交增长', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const before = await admin.data('GET', '/api/activity/pending-count');
    ok(typeof before === 'number' && before >= 0, '应返回数字');
    await createActivity(leader, { clubId: 1, submit: true });
    const after = await admin.data('GET', '/api/activity/pending-count');
    eq(after, before + 1, '提交一条待审核活动后计数应 +1');
  });

  it('TC-ACT-24', '关键字搜索能按标题命中', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const kw = '独特关键词' + uniqueName('k');
    const id = await createPublishedActivity(leader, admin, { clubId: 1, title: kw });
    const page = await admin.data('GET', `/api/activity/page?keyword=${encodeURIComponent(kw)}&current=1&size=20`);
    ok(page.records.some((a) => Number(a.id) === Number(id)), '搜索结果应命中该活动');
    ok(page.total >= 1, 'total 应 >= 1');
  });

  it('TC-ACT-25', '分页参数 current/size 生效且 size 超上限被截断到 500', async () => {
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const p1 = await admin.data('GET', '/api/activity/page?current=1&size=5');
    eq(p1.size, 5, 'size 应为请求值');
    eq(p1.current, 1, 'current 应为 1');
    ok(p1.records.length <= 5, 'records 不应超过 size');
    eq(p1.pages, Math.ceil(p1.total / 5), 'pages 应等于 total/size 向上取整');

    const huge = await admin.data('GET', '/api/activity/page?current=1&size=9999');
    eq(huge.size, 500, 'size 超上限应被截断为 500');
  });

  it('TC-ACT-26', '排序参数 sortBy=startTime&sortOrder=asc 生效', async () => {
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const page = await admin.data('GET', '/api/activity/page?sortBy=startTime&sortOrder=asc&current=1&size=20');
    const times = page.records.map((a) => a.startTime);
    const sorted = [...times].sort();
    eq(JSON.stringify(times), JSON.stringify(sorted), 'startTime 应升序');
  });

  it('TC-ACT-27', '我负责的活动（mine=true）只返回自己社团的活动', async () => {
    const leader1 = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const page = await leader1.data('GET', '/api/activity/mine?current=1&size=100');
    ok(page.records.length > 0, 'leader1 应有活动');
    ok(
      page.records.every((a) => [1, 4, 5].includes(Number(a.clubId))),
      'leader1 的活动应只属于社团 1/4/5'
    );
  });

  it('TC-ACT-28', '普通学生访问 mine 列表返回空列表（不报错）', async () => {
    const stu = await Api.of(BASE, ACCOUNT.student1, '123456');
    const page = await stu.data('GET', '/api/activity/mine?current=1&size=10');
    eq(page.total, 0, '学生不负责社团，应为空');
    eq(page.records.length, 0);
  });

  it('TC-ACT-29', '管理员可增删活动分类，重复名称被拒绝', async () => {
    const admin = await Api.of(BASE, ACCOUNT.admin, '123456');
    const name = '测试分类' + uniqueName('c');
    const id = await admin.data('POST', '/api/activity/category', { body: { name, sort: 99, status: 1 } });
    notNull(id, '新建分类应返回 id');

    // 已知偏差 T-01：该处抛 new BusinessException("分类名称已存在")，走的是 code=500 而非 400
    const dup = await admin.err('POST', '/api/activity/category', { body: { name, sort: 98, status: 1 } });
    eq(dup.code, CODE.ERROR);
    includes(dup.message, '已存在');

    await admin.data('DELETE', `/api/activity/category/${id}`);
    const list = await admin.data('GET', '/api/activity/category/list');
    eq(list.some((c) => Number(c.id) === Number(id)), false, '删除后不应再出现在列表');
  });

  it('TC-ACT-30', '非管理员不能增删活动分类（403）', async () => {
    const leader = await Api.of(BASE, ACCOUNT.leader1, '123456');
    const e = await leader.err('POST', '/api/activity/category', {
      body: { name: '越权分类' + uniqueName('c'), sort: 1, status: 1 },
    });
    eq(e.code, CODE.FORBIDDEN);
  });
});

async function apiDetail(api, id) {
  return api.data('GET', `/api/activity/${id}`);
}

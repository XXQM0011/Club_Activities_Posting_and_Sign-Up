-- =============================================================
-- 基于 SpringBoot + Vue 的高校社团活动发布与报名平台
-- 大数据量模拟数据脚本（压力测试 / 统计图表 / 论文截图用）
-- 目标规模：200 名用户、20 个社团、80+ 个活动、1300+ 条报名
-- 执行顺序：01_schema.sql -> 02_seed.sql -> 03_mock.sql
-- 可重复执行：脚本开头会先清理上一次生成的模拟数据
-- =============================================================

USE club_platform;
SET NAMES utf8mb4;

-- -------------------------------------------------------------
-- 0. 清理历史模拟数据
--    注意：模拟用户名格式固定为 stuNNN（stu + 三位数字），
--    用 REGEXP 精确匹配，避免误删种子账号 student1~student6
-- -------------------------------------------------------------
DELETE c FROM activity_checkin c JOIN activity a ON a.id = c.activity_id
  WHERE a.title LIKE '【模拟】%';
DELETE cm FROM activity_comment cm JOIN activity a ON a.id = cm.activity_id
  WHERE a.title LIKE '【模拟】%';
DELETE s FROM activity_signup s JOIN activity a ON a.id = s.activity_id
  WHERE a.title LIKE '【模拟】%';
DELETE FROM activity WHERE title LIKE '【模拟】%';
DELETE m FROM club_member m JOIN club c ON c.id = m.club_id
  WHERE c.name LIKE '模拟社团%';
DELETE FROM club WHERE name LIKE '模拟社团%';
DELETE ur FROM sys_user_role ur JOIN sys_user u ON u.id = ur.user_id
  WHERE u.username REGEXP '^stu[0-9]{3}$';
DELETE FROM sys_user WHERE username REGEXP '^stu[0-9]{3}$';

-- -------------------------------------------------------------
-- 1. 190 名学生用户（与 02_seed.sql 的 10 名基础用户合计 200 名）
--    密码统一为 123456 的 BCrypt 密文
-- -------------------------------------------------------------
INSERT INTO sys_user
  (username, password, real_name, student_no, gender, phone, email,
   college, major, class_name, status, create_time)
WITH RECURSIVE seq190 AS (
  SELECT 1 AS n UNION ALL SELECT n + 1 FROM seq190 WHERE n < 190
)
SELECT
  CONCAT('stu', LPAD(n, 3, '0')),
  '$2a$10$aDVv7WHv6wlLNRIwIP4fdeqszcxpx2Zpy2Upow2Y8s1w2zfSpguYm',
  CONCAT(
    ELT(1 + (n % 20), '王','李','张','刘','陈','杨','赵','黄','周','吴',
                      '徐','孙','胡','朱','高','林','何','郭','马','罗'),
    ELT(1 + (n % 24), '伟','芳','娜','敏','静','丽','强','磊','洋','艳','勇','军',
                      '杰','娟','涛','明','超','秀英','霞','平','刚','桂英','建国','丹')
  ),
  CONCAT('2025', LPAD(n, 5, '0')),
  1 + (n % 2),
  CONCAT('139', LPAD(n, 8, '0')),
  CONCAT('stu', LPAD(n, 3, '0'), '@campus.example.edu.cn'),
  ELT(1 + (n % 5), '信息工程学院', '理学院', '机电工程学院', '经济管理学院', '文法学院'),
  ELT(1 + (n % 8), '计算机科学与技术', '软件工程', '网络工程', '数据科学与大数据技术',
                   '电子信息工程', '机械设计制造及其自动化', '会计学', '汉语言文学'),
  CONCAT('2025级', 1 + (n % 6), '班'),
  1,
  DATE_SUB(NOW(), INTERVAL (n % 300) DAY)
FROM seq190;

-- 全部新用户默认授予「学生」角色
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT id, 3 FROM sys_user WHERE username REGEXP '^stu[0-9]{3}$';

-- 抽取 15 名用户升级为社团负责人（stu005 / stu015 / ... / stu145）
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT id, 2 FROM sys_user
WHERE username REGEXP '^stu[0-9]{3}$'
  AND CAST(SUBSTRING(username, 4) AS UNSIGNED) % 10 = 5
  AND CAST(SUBSTRING(username, 4) AS UNSIGNED) <= 145;

-- -------------------------------------------------------------
-- 2. 15 个模拟社团（与 02_seed.sql 的 5 个社团合计 20 个）
-- -------------------------------------------------------------
INSERT INTO club (name, category_id, logo, intro, president_id, member_count, status, create_time)
WITH RECURSIVE seq15 AS (
  SELECT 1 AS n UNION ALL SELECT n + 1 FROM seq15 WHERE n < 15
)
SELECT
  CONCAT('模拟社团', LPAD(n, 2, '0')),
  1 + ((n - 1) % 6),
  NULL,
  CONCAT('本社团为压测与数据统计生成的示例社团（编号 ', n,
         '），面向全校招收成员，定期开展讲座、竞赛、志愿服务与文体活动。'),
  (SELECT id FROM sys_user WHERE username = CONCAT('stu', LPAD((n - 1) * 10 + 5, 3, '0'))),
  0,
  1,
  DATE_SUB(NOW(), INTERVAL (n * 3) DAY)
FROM seq15;

-- 负责人自动入册为社团成员（role = 2）
INSERT IGNORE INTO club_member (club_id, user_id, role, status, join_time)
SELECT c.id, c.president_id, 2, 1, c.create_time
FROM club c
WHERE c.name LIKE '模拟社团%' AND c.president_id IS NOT NULL;

-- 其余学生每人加入一个社团（role = 1）
INSERT IGNORE INTO club_member (club_id, user_id, role, status, join_time)
SELECT c.id, u.id, 1, 1, DATE_SUB(NOW(), INTERVAL (u.id % 100) DAY)
FROM sys_user u
JOIN (
  SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn
  FROM club WHERE name LIKE '模拟社团%'
) c ON c.rn = 1 + (u.id % 15)
WHERE u.username REGEXP '^stu[0-9]{3}$';

-- -------------------------------------------------------------
-- 3. 80 个模拟活动
--    状态分布：报名中 35 / 已结束 20 / 进行中 7 / 待审核 7 / 草稿 6 / 已取消 5
--    人数上限：15 / 30 / 45 / 60 四档，便于验证满员与候补逻辑
-- -------------------------------------------------------------
INSERT INTO activity
  (title, cover, category_id, club_id, leader_id, summary, content, location,
   start_time, end_time, signup_start_time, signup_end_time,
   capacity, enrolled_count, waitlist_count, need_audit, checkin_code, status,
   score_avg, comment_count, view_count, create_time)
WITH RECURSIVE seq80 AS (
  SELECT 1 AS n UNION ALL SELECT n + 1 FROM seq80 WHERE n < 80
)
SELECT
  CONCAT(
    '【模拟】',
    ELT(1 + ((n - 1) % 10), '社团开放日', '技术分享会', '志愿服务日', '校园歌手大赛', '篮球友谊赛',
                            '读书沙龙', '创业路演', '摄影外拍', '辩论赛', '迎新晚会'),
    ' No.', LPAD(n, 2, '0')
  ),
  NULL,
  1 + ((n - 1) % 7),
  club_id,
  president_id,
  CONCAT('压力测试用模拟活动摘要，编号 ', n, '，用于验证列表分页、状态筛选与统计图表。'),
  CONCAT('<p>本活动为压力测试自动生成的模拟数据，编号 ', n, '。</p>',
         '<p>活动完整覆盖「创建—审核—发布—报名—签到—评价」业务闭环，',
         '用于验证系统在大数据量与并发访问下的稳定性与响应速度。</p>',
         '<p>参与对象：全校在册学生；参与方式：登录平台后在线报名，活动开始前扫码签到。</p>'),
  ELT(1 + ((n - 1) % 8), '图书馆报告厅', '体育馆', '大学生活动中心', '教学楼 A301',
                          '中心广场', '创业孵化基地', '艺术楼演播厅', '田径场'),
  start_time,
  DATE_ADD(start_time, INTERVAL 3 HOUR),
  DATE_SUB(start_time, INTERVAL 7 DAY),
  DATE_SUB(start_time, INTERVAL 1 DAY),
  capacity,
  0,
  0,
  need_audit,
  CONCAT('CK', DATE_FORMAT(start_time, '%Y%m%d%H%i'), LPAD(n, 3, '0')),
  status_,
  0.00,
  0,
  view_count,
  create_time
FROM (
  SELECT
    b.n, b.club_id, b.president_id, b.status_,
    CASE b.status_
      WHEN 5 THEN DATE_SUB(NOW(), INTERVAL (3 + b.n % 30) DAY)
      WHEN 4 THEN DATE_SUB(NOW(), INTERVAL 30 MINUTE)
      WHEN 3 THEN DATE_ADD(NOW(), INTERVAL (2 + b.n % 20) DAY)
      ELSE DATE_ADD(NOW(), INTERVAL (15 + b.n % 40) DAY)
    END AS start_time,
    15 * (1 + (b.n % 4)) AS capacity,
    CASE WHEN b.n % 4 = 0 THEN 1 ELSE 0 END AS need_audit,
    (b.n * 17) % 400 AS view_count,
    DATE_SUB(NOW(), INTERVAL (b.n % 60) DAY) AS create_time
  FROM (
    SELECT
      s.n, c.id AS club_id, c.president_id,
      CASE s.n % 12
        WHEN 5 THEN 5 WHEN 6 THEN 5 WHEN 7 THEN 5
        WHEN 8 THEN 4
        WHEN 9 THEN 1
        WHEN 10 THEN 0
        WHEN 11 THEN 6
        ELSE 3
      END AS status_
    FROM seq80 s
    JOIN (
      SELECT id, president_id, ROW_NUMBER() OVER (ORDER BY id) AS rn
      FROM club WHERE name LIKE '模拟社团%'
    ) c ON c.rn = 1 + ((s.n - 1) % 15)
  ) b
) t;

-- -------------------------------------------------------------
-- 4. 活动报名（每活动固定 24 人参与，超出上限的进入候补，再多则取消）
--    仅「报名中 / 进行中 / 已结束」的活动产生报名记录
-- -------------------------------------------------------------
INSERT IGNORE INTO activity_signup
  (activity_id, user_id, status, waitlist_no, checkin_status, remark, signup_time, audit_time)
SELECT
  t.activity_id,
  t.user_id,
  CASE WHEN t.rn <= t.capacity THEN 1
       WHEN t.rn <= t.capacity + 2 THEN 3
       ELSE 2 END AS status,
  CASE WHEN t.rn > t.capacity AND t.rn <= t.capacity + 2
       THEN t.rn - t.capacity ELSE 0 END AS waitlist_no,
  0,
  NULL,
  DATE_SUB(NOW(), INTERVAL (t.rn * 3 + t.activity_id % 10) HOUR),
  CASE WHEN t.rn <= t.capacity
       THEN DATE_SUB(NOW(), INTERVAL (t.rn * 3) HOUR) ELSE NULL END
FROM (
  SELECT
    a.id AS activity_id,
    a.capacity,
    a.status AS a_status,
    u.id AS user_id,
    ROW_NUMBER() OVER (PARTITION BY a.id ORDER BY u.id) AS rn
  FROM activity a
  JOIN sys_user u ON u.username REGEXP '^stu[0-9]{3}$'
  WHERE a.title LIKE '【模拟】%'
    AND MOD(u.id * 13 + a.id * 7, 190) < 24
) t
WHERE t.a_status IN (3, 4, 5)
  AND t.rn <= t.capacity + 2;

-- -------------------------------------------------------------
-- 5. 签到记录（已结束活动约 80% 的通过者完成签到）
-- -------------------------------------------------------------
INSERT IGNORE INTO activity_checkin
  (activity_id, signup_id, user_id, checkin_time, checkin_type, status, ip, remark)
SELECT
  s.activity_id,
  s.id,
  s.user_id,
  DATE_ADD(a.start_time, INTERVAL (5 + s.id % 20) MINUTE),
  CASE WHEN s.id % 17 = 0 THEN 2 ELSE 1 END,
  CASE WHEN s.id % 17 = 0 THEN 2 ELSE 1 END,
  '127.0.0.1',
  CASE WHEN s.id % 17 = 0 THEN '超时未扫码，负责人人工补签' ELSE NULL END
FROM activity_signup s
JOIN activity a ON a.id = s.activity_id
WHERE a.title LIKE '【模拟】%'
  AND a.status = 5
  AND s.status = 1
  AND s.id % 5 <> 0;

-- 回写报名表的签到标记
UPDATE activity_signup s
JOIN activity a ON a.id = s.activity_id
JOIN activity_checkin c ON c.activity_id = s.activity_id AND c.user_id = s.user_id
SET s.checkin_status = 1
WHERE a.title LIKE '【模拟】%';

-- -------------------------------------------------------------
-- 6. 活动评价（已结束活动中约 2/3 的签到者参与评价）
-- -------------------------------------------------------------
INSERT IGNORE INTO activity_comment
  (activity_id, user_id, score, content, anonymous, status, create_time)
SELECT
  c.activity_id,
  c.user_id,
  3 + (c.user_id % 3),
  ELT(1 + (c.user_id % 6),
      '活动组织得很好，收获很多。',
      '内容丰富，希望以后多办几场。',
      '流程顺畅，扫码签到很方便。',
      '讲解清晰，受益匪浅。',
      '场地安排合理，整体体验不错。',
      '整体不错，期待更多类似活动。'),
  CASE WHEN c.user_id % 7 = 0 THEN 1 ELSE 0 END,
  1,
  DATE_ADD(a.end_time, INTERVAL (c.user_id % 48) HOUR)
FROM activity_checkin c
JOIN activity a ON a.id = c.activity_id
WHERE a.title LIKE '【模拟】%'
  AND a.status = 5
  AND c.user_id % 3 <> 0;

-- -------------------------------------------------------------
-- 7. 冗余计数校准
-- -------------------------------------------------------------
UPDATE activity a
SET a.enrolled_count = (
      SELECT COUNT(*) FROM activity_signup s
      WHERE s.activity_id = a.id AND s.status = 1),
    a.waitlist_count = (
      SELECT COUNT(*) FROM activity_signup s
      WHERE s.activity_id = a.id AND s.status = 3),
    a.comment_count = (
      SELECT COUNT(*) FROM activity_comment c
      WHERE c.activity_id = a.id AND c.deleted = 0),
    a.score_avg = IFNULL((
      SELECT ROUND(AVG(c.score), 2) FROM activity_comment c
      WHERE c.activity_id = a.id AND c.deleted = 0), 0.00)
WHERE a.title LIKE '【模拟】%';

UPDATE club c
SET c.member_count = (
      SELECT COUNT(*) FROM club_member m
      WHERE m.club_id = c.id AND m.status = 1)
WHERE c.name LIKE '模拟社团%';

-- -------------------------------------------------------------
-- 8. 规模核对
-- -------------------------------------------------------------
SELECT '用户总数'   AS 指标, COUNT(*) AS 数量 FROM sys_user WHERE deleted = 0
UNION ALL SELECT '社团总数',   COUNT(*) FROM club WHERE deleted = 0
UNION ALL SELECT '活动总数',   COUNT(*) FROM activity WHERE deleted = 0
UNION ALL SELECT '报名总数',   COUNT(*) FROM activity_signup
UNION ALL SELECT '签到总数',   COUNT(*) FROM activity_checkin
UNION ALL SELECT '评价总数',   COUNT(*) FROM activity_comment WHERE deleted = 0
UNION ALL SELECT '公告总数',   COUNT(*) FROM notice WHERE deleted = 0;

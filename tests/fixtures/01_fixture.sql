-- =============================================================
-- 自动化测试专用夹具数据（只导入 club_platform_test，不要导入生产库）
--
-- 目的：给「评价」「签到」「候补」这类依赖特定活动状态的用例，
--       提供一批状态确定、时间永远有效、可反复使用的活动。
--
-- 为什么必须用固定夹具，不能靠接口造：
--   1) 活动状态 4(进行中) / 5(已结束) 由定时任务 ActivityStatusTask 每 5 分钟推进，
--      测试脚本里无法即时把新活动变成「已结束」；
--   2) 评价要求「活动已结束 + 已通过报名 + 已签到 + 未评价」，而
--      ActivityService.validateTime 强制 signupEnd <= startTime，
--      所以「已结束」的活动报名通道必然早就关了，新学生没法补报名；
--   3) activity_comment 上有唯一索引 uk_comment_activity_user，
--      删除评价是逻辑删除（deleted=1）、唯一索引仍被占用，
--      所以种子数据里那 2 个可评价额度只能用一次，第二次跑就撞唯一索引报 500。
--
-- 活动 id 约定（导入时整段覆盖重建，可重复执行）：
--   901~905  已结束 + 6 名学生全部「已通过 + 已签到」，没有一个评价
--            → 共 30 个可评价额度，供评价用例循环取用
--   906      已结束 + 6 名学生「已通过但未签到」→ 测「未签到不能评价」
--   907      进行中（start 已过 / end 未到）+ 已通过已签到 → 测「活动未结束不能评价」
--   908      报名中且满员（capacity=3，已通过 3 人）+ 候补 2 人 → 测候补序号与递补
--
-- 若评价额度被用光，重跑本文件即可（见 tests/reset-fixture.ps1）。
-- =============================================================

USE club_platform_test;

SET NAMES utf8mb4;

-- 先清掉上一次留下的夹具，保证可重复导入
DELETE FROM activity_checkin WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM activity_comment WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM activity_signup  WHERE activity_id BETWEEN 901 AND 908;
DELETE FROM activity         WHERE id          BETWEEN 901 AND 908;

-- -------------------------------------------------------------
-- 901~905：已结束，可评价
-- -------------------------------------------------------------
INSERT INTO activity (id, title, category_id, club_id, leader_id, summary, content, location,
                      start_time, end_time, signup_start_time, signup_end_time,
                      capacity, enrolled_count, waitlist_count, need_audit, checkin_code, status,
                      audit_user_id, audit_time, audit_remark, score_avg, comment_count, view_count, create_time)
VALUES
(901, '【测试夹具】已结束活动A', 1, 1, 2, '夹具活动，供评价用例使用', '<p>夹具正文</p>', '夹具场地A',
 DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY),
 50, 6, 0, 0, 'CKT901', 5, 1, DATE_SUB(NOW(), INTERVAL 8 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 10 DAY)),
(902, '【测试夹具】已结束活动B', 2, 1, 2, '夹具活动，供评价用例使用', '<p>夹具正文</p>', '夹具场地B',
 DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY),
 50, 6, 0, 0, 'CKT902', 5, 1, DATE_SUB(NOW(), INTERVAL 8 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 10 DAY)),
(903, '【测试夹具】已结束活动C', 3, 2, 3, '夹具活动，供评价用例使用', '<p>夹具正文</p>', '夹具场地C',
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY),
 50, 6, 0, 0, 'CKT903', 5, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 9 DAY)),
(904, '【测试夹具】已结束活动D', 4, 2, 3, '夹具活动，供评价用例使用', '<p>夹具正文</p>', '夹具场地D',
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY),
 50, 6, 0, 0, 'CKT904', 5, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 9 DAY)),
(905, '【测试夹具】已结束活动E', 5, 1, 2, '夹具活动，供评价用例使用', '<p>夹具正文</p>', '夹具场地E',
 DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY),
 50, 6, 0, 0, 'CKT905', 5, 1, DATE_SUB(NOW(), INTERVAL 6 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 8 DAY));

-- -------------------------------------------------------------
-- 906：已结束但未签到 → 「完成签到后才能评价」
-- -------------------------------------------------------------
INSERT INTO activity (id, title, category_id, club_id, leader_id, summary, content, location,
                      start_time, end_time, signup_start_time, signup_end_time,
                      capacity, enrolled_count, waitlist_count, need_audit, checkin_code, status,
                      audit_user_id, audit_time, audit_remark, score_avg, comment_count, view_count, create_time)
VALUES
(906, '【测试夹具】已结束但未签到', 1, 1, 2, '夹具活动，供评价前置条件用例使用', '<p>夹具正文</p>', '夹具场地F',
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY) + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 9 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY),
 50, 6, 0, 0, 'CKT906', 5, 1, DATE_SUB(NOW(), INTERVAL 7 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 9 DAY));

-- -------------------------------------------------------------
-- 907：进行中 → 「活动尚未结束不能评价」
-- -------------------------------------------------------------
INSERT INTO activity (id, title, category_id, club_id, leader_id, summary, content, location,
                      start_time, end_time, signup_start_time, signup_end_time,
                      capacity, enrolled_count, waitlist_count, need_audit, checkin_code, status,
                      audit_user_id, audit_time, audit_remark, score_avg, comment_count, view_count, create_time)
VALUES
(907, '【测试夹具】进行中的活动', 1, 1, 2, '夹具活动，供进行中用例使用', '<p>夹具正文</p>', '夹具场地G',
 DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW() + INTERVAL 3 HOUR,
 DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY),
 50, 6, 0, 0, 'CKT907', 4, 1, DATE_SUB(NOW(), INTERVAL 5 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 7 DAY));

-- -------------------------------------------------------------
-- 908：报名中且满员（3/3）+ 候补 2 人 → 候补序号 / 取消递补
-- -------------------------------------------------------------
INSERT INTO activity (id, title, category_id, club_id, leader_id, summary, content, location,
                      start_time, end_time, signup_start_time, signup_end_time,
                      capacity, enrolled_count, waitlist_count, need_audit, checkin_code, status,
                      audit_user_id, audit_time, audit_remark, score_avg, comment_count, view_count, create_time)
VALUES
(908, '【测试夹具】满员活动（含候补）', 1, 1, 2, '夹具活动，供候补用例使用', '<p>夹具正文</p>', '夹具场地H',
 NOW() + INTERVAL 3 DAY, NOW() + INTERVAL 3 DAY + INTERVAL 4 HOUR,
 DATE_SUB(NOW(), INTERVAL 2 DAY), NOW() + INTERVAL 2 DAY,
 3, 3, 2, 0, 'CKT908', 3, 1, DATE_SUB(NOW(), INTERVAL 1 DAY), '夹具审核通过', 0.00, 0, 0,
 DATE_SUB(NOW(), INTERVAL 2 DAY));

-- -------------------------------------------------------------
-- 报名：901~907 的 6 名学生（用户 5~10）全部「已通过」
-- -------------------------------------------------------------
INSERT INTO activity_signup (activity_id, user_id, status, waitlist_no, checkin_status, signup_time, audit_time)
SELECT a.id, u.id, 1, 0, 0, DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)
FROM (SELECT 901 AS id UNION ALL SELECT 902 UNION ALL SELECT 903
      UNION ALL SELECT 904 UNION ALL SELECT 905 UNION ALL SELECT 906 UNION ALL SELECT 907) a
CROSS JOIN (SELECT 5 AS id UNION ALL SELECT 6 UNION ALL SELECT 7
            UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10) u;

-- 908 满员：5/6/7 已通过占满 3 个名额
INSERT INTO activity_signup (activity_id, user_id, status, waitlist_no, checkin_status, signup_time, audit_time)
VALUES (908, 5, 1, 0, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (908, 6, 1, 0, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
       (908, 7, 1, 0, 0, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY));

-- 908 候补：8、9 候补中，序号 1、2
INSERT INTO activity_signup (activity_id, user_id, status, waitlist_no, checkin_status, signup_time)
VALUES (908, 8, 3, 1, 0, DATE_SUB(NOW(), INTERVAL 2 DAY)),
       (908, 9, 3, 2, 0, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- -------------------------------------------------------------
-- 签到：901~905、907 的已通过报名全部签到；906 故意不签到
-- -------------------------------------------------------------
INSERT INTO activity_checkin (activity_id, signup_id, user_id, checkin_time, checkin_type, status, ip)
SELECT s.activity_id, s.id, s.user_id, DATE_SUB(NOW(), INTERVAL 2 DAY), 1, 1, '127.0.0.1'
FROM activity_signup s
WHERE s.activity_id IN (901, 902, 903, 904, 905, 907) AND s.status = 1;

-- 同步签到标记，保证 canComment / canCheckin 与签到表一致
UPDATE activity_signup s
JOIN activity_checkin c ON c.activity_id = s.activity_id AND c.user_id = s.user_id
SET s.checkin_status = 1;

-- -------------------------------------------------------------
-- 对齐计数，防止重复导入造成漂移
-- -------------------------------------------------------------
UPDATE activity a
SET a.enrolled_count = (SELECT COUNT(*) FROM activity_signup s WHERE s.activity_id = a.id AND s.status = 1 AND s.deleted = 0),
    a.waitlist_count = (SELECT COUNT(*) FROM activity_signup s WHERE s.activity_id = a.id AND s.status = 3 AND s.deleted = 0)
WHERE a.id BETWEEN 901 AND 908;

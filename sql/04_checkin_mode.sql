-- =============================================================
-- 04. 签到方式改造：活动级签到会话
--   新增 3 个字段，使负责人可以自行选择签到方式并设置签到持续时长，
--   不再依赖"活动开始时间 ± 固定分钟数"的写死时间窗。
--   执行方式（Windows 中文路径必须用重定向，不能用 source）：
--     cmd /c "mysql -uroot -p123456 -D club_platform < sql\04_checkin_mode.sql"
-- =============================================================

USE club_platform;

-- -------------------------------------------------------------
-- 1. 活动表：签到方式 + 签到起止时间
-- -------------------------------------------------------------
ALTER TABLE activity
    ADD COLUMN checkin_mode       TINYINT  DEFAULT NULL COMMENT '签到方式 1无条件 2签到码 3二维码' AFTER checkin_code,
    ADD COLUMN checkin_start_time DATETIME DEFAULT NULL COMMENT '本次签到开始时间' AFTER checkin_mode,
    ADD COLUMN checkin_end_time   DATETIME DEFAULT NULL COMMENT '本次签到结束时间' AFTER checkin_start_time;

-- -------------------------------------------------------------
-- 2. 签到记录表：扩宽签到方式取值范围
--    1 二维码签到  2 人工补签  3 无条件签到  4 签到码签到
-- -------------------------------------------------------------
ALTER TABLE activity_checkin
    MODIFY COLUMN checkin_type TINYINT NOT NULL DEFAULT 1 COMMENT '方式 1二维码 2人工补签 3无条件 4签到码';

-- -------------------------------------------------------------
-- 3. 历史数据兼容
--    旧数据没有会话时间，按"活动开始前 60 分钟 ~ 开始后 120 分钟"补一份，
--    避免升级后历史活动无法查看签到信息。
-- -------------------------------------------------------------
UPDATE activity
SET checkin_mode       = 3,
    checkin_start_time = DATE_SUB(start_time, INTERVAL 60 MINUTE),
    checkin_end_time   = DATE_ADD(start_time, INTERVAL 120 MINUTE)
WHERE checkin_mode IS NULL
  AND checkin_code IS NOT NULL
  AND checkin_code <> ''
  AND start_time IS NOT NULL;

SELECT '04_checkin_mode.sql 执行完成' AS result;

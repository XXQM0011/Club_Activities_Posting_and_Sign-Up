-- ============================================================
-- 05_notification.sql  站内通知与入社申请
-- 说明：
--   1. user_notice  —— 站内通知（「我的消息」），按用户维度存储，
--                      分类：1 校级 / 2 社团 / 3 活动 / 4 管理
--   2. club_apply   —— 入社申请（学生申请加入社团，负责人审核）
--                      club_apply 不加唯一索引：被拒后可复用同一行重新申请
--   3. 脚本可重复执行（IF NOT EXISTS），club_platform 与 club_platform_test 均可执行
-- ============================================================

USE club_platform;

-- ------------------------------------------------------------
-- 1. 站内通知表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_notice` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     BIGINT       NOT NULL COMMENT '接收用户ID',
  `category`    TINYINT      NOT NULL DEFAULT 1 COMMENT '分类：1校级 2社团 3活动 4管理',
  `biz_type`    VARCHAR(40)  NULL COMMENT '业务类型：club_apply_submit/club_apply_result/signup_submit/signup_result/checkin_start/activity_submit/activity_audit/system_notice',
  `title`       VARCHAR(150) NOT NULL COMMENT '标题',
  `content`     VARCHAR(500) NULL COMMENT '内容',
  `link_type`   VARCHAR(40)  NULL COMMENT '跳转类型：club/signup/checkin/notice/activity 等',
  `link_id`     BIGINT       NULL COMMENT '跳转目标ID',
  `is_read`     TINYINT      NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `read_time`   DATETIME     NULL COMMENT '阅读时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1删除',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_un_user_read` (`user_id`, `is_read`),
  KEY `idx_un_user_cat` (`user_id`, `category`),
  KEY `idx_un_user_time` (`user_id`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '站内通知';

-- ------------------------------------------------------------
-- 2. 入社申请表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `club_apply` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `club_id`      BIGINT       NOT NULL COMMENT '社团ID',
  `user_id`      BIGINT       NOT NULL COMMENT '申请学生ID',
  `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0待审核 1已通过 2已拒绝',
  `apply_remark` VARCHAR(200) NULL COMMENT '申请说明',
  `audit_user_id` BIGINT      NULL COMMENT '审核人ID',
  `audit_time`   DATETIME     NULL COMMENT '审核时间',
  `audit_remark` VARCHAR(200) NULL COMMENT '审核意见（拒绝时必填）',
  `deleted`      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1删除',
  `create_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_ca_club_status` (`club_id`, `status`),
  KEY `idx_ca_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '入社申请';

SELECT '05_notification.sql 执行完成' AS result;

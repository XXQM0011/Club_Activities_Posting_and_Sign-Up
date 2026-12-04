-- =============================================================
-- 基于 SpringBoot + Vue 的高校社团活动发布与报名平台
-- 数据库结构脚本  (MySQL 8.0)
-- =============================================================

DROP DATABASE IF EXISTS club_platform;
CREATE DATABASE club_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE club_platform;

-- -------------------------------------------------------------
-- 1. 角色表
-- -------------------------------------------------------------
CREATE TABLE sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码',
    role_name   VARCHAR(64)  NOT NULL COMMENT '角色名称',
    description VARCHAR(255)          DEFAULT NULL COMMENT '描述',
    sort        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1启用 0禁用',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '角色表';

-- -------------------------------------------------------------
-- 2. 权限表
-- -------------------------------------------------------------
CREATE TABLE sys_permission (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    perm_code   VARCHAR(64)  NOT NULL COMMENT '权限编码',
    perm_name   VARCHAR(64)  NOT NULL COMMENT '权限名称',
    perm_type   TINYINT      NOT NULL DEFAULT 1 COMMENT '类型 1菜单 2按钮 3接口',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父级ID',
    route_path  VARCHAR(128)          DEFAULT NULL COMMENT '前端路由',
    sort        INT          NOT NULL DEFAULT 0 COMMENT '排序',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_perm_code (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '权限表';

-- -------------------------------------------------------------
-- 3. 角色权限关联表
-- -------------------------------------------------------------
CREATE TABLE sys_role_permission (
    id            BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id       BIGINT NOT NULL COMMENT '角色ID',
    permission_id BIGINT NOT NULL COMMENT '权限ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_perm (role_id, permission_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '角色权限关联表';

-- -------------------------------------------------------------
-- 4. 用户表
-- -------------------------------------------------------------
CREATE TABLE sys_user (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username        VARCHAR(64)  NOT NULL COMMENT '登录账号',
    password        VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密密码',
    real_name       VARCHAR(64)           DEFAULT NULL COMMENT '真实姓名',
    student_no      VARCHAR(32)           DEFAULT NULL COMMENT '学号/工号',
    gender          TINYINT      NOT NULL DEFAULT 0 COMMENT '性别 0未知 1男 2女',
    phone           VARCHAR(20)           DEFAULT NULL COMMENT '手机号',
    email           VARCHAR(100)          DEFAULT NULL COMMENT '邮箱',
    avatar          VARCHAR(255)          DEFAULT NULL COMMENT '头像地址',
    college         VARCHAR(100)          DEFAULT NULL COMMENT '学院',
    major           VARCHAR(100)          DEFAULT NULL COMMENT '专业',
    class_name      VARCHAR(64)           DEFAULT NULL COMMENT '班级',
    openid          VARCHAR(64)           DEFAULT NULL COMMENT '微信 openid',
    status          TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0禁用',
    last_login_time DATETIME              DEFAULT NULL COMMENT '最后登录时间',
    last_login_ip   VARCHAR(64)           DEFAULT NULL COMMENT '最后登录IP',
    deleted         TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_openid (openid),
    KEY idx_student_no (student_no)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户表';

-- -------------------------------------------------------------
-- 5. 用户角色关联表
-- -------------------------------------------------------------
CREATE TABLE sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户角色关联表';

-- -------------------------------------------------------------
-- 6. 社团类型表
-- -------------------------------------------------------------
CREATE TABLE club_category (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(64) NOT NULL COMMENT '类型名称',
    icon        VARCHAR(255)         DEFAULT NULL COMMENT '图标',
    sort        INT         NOT NULL DEFAULT 0 COMMENT '排序',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态',
    deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_club_cat_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '社团类型表';

-- -------------------------------------------------------------
-- 7. 社团表
-- -------------------------------------------------------------
CREATE TABLE club (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name         VARCHAR(100) NOT NULL COMMENT '社团名称',
    category_id  BIGINT       NOT NULL COMMENT '社团类型ID',
    logo         VARCHAR(255)          DEFAULT NULL COMMENT '社团LOGO',
    intro        TEXT COMMENT '社团简介',
    president_id BIGINT                DEFAULT NULL COMMENT '负责人(用户ID)',
    member_count INT          NOT NULL DEFAULT 0 COMMENT '成员数',
    status       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0待审核 2停用',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_club_name (name),
    KEY idx_club_category (category_id),
    KEY idx_club_president (president_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '社团表';

-- -------------------------------------------------------------
-- 8. 社团成员表
-- -------------------------------------------------------------
CREATE TABLE club_member (
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    club_id     BIGINT   NOT NULL COMMENT '社团ID',
    user_id     BIGINT   NOT NULL COMMENT '用户ID',
    role        TINYINT  NOT NULL DEFAULT 1 COMMENT '社团内角色 1成员 2负责人',
    status      TINYINT  NOT NULL DEFAULT 1 COMMENT '状态 1在册 0退出',
    join_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_club_user (club_id, user_id),
    KEY idx_cm_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '社团成员表';

-- -------------------------------------------------------------
-- 9. 活动分类表
-- -------------------------------------------------------------
CREATE TABLE activity_category (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(64) NOT NULL COMMENT '分类名称',
    icon        VARCHAR(255)         DEFAULT NULL COMMENT '图标',
    sort        INT         NOT NULL DEFAULT 0 COMMENT '排序',
    status      TINYINT     NOT NULL DEFAULT 1 COMMENT '状态',
    deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_act_cat_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动分类表';

-- -------------------------------------------------------------
-- 10. 活动表
-- -------------------------------------------------------------
CREATE TABLE activity (
    id                 BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    title              VARCHAR(150)  NOT NULL COMMENT '活动标题',
    cover              VARCHAR(255)           DEFAULT NULL COMMENT '活动海报',
    category_id        BIGINT        NOT NULL COMMENT '活动分类ID',
    club_id            BIGINT        NOT NULL COMMENT '主办社团ID',
    leader_id          BIGINT                 DEFAULT NULL COMMENT '发布负责人ID',
    summary            VARCHAR(255)           DEFAULT NULL COMMENT '活动摘要',
    content            TEXT COMMENT '活动详情',
    location           VARCHAR(200)           DEFAULT NULL COMMENT '活动地点',
    start_time         DATETIME               DEFAULT NULL COMMENT '开始时间',
    end_time           DATETIME               DEFAULT NULL COMMENT '结束时间',
    signup_start_time  DATETIME               DEFAULT NULL COMMENT '报名开始时间',
    signup_end_time    DATETIME               DEFAULT NULL COMMENT '报名截止时间',
    capacity           INT           NOT NULL DEFAULT 0 COMMENT '人数上限',
    enrolled_count     INT           NOT NULL DEFAULT 0 COMMENT '已通过报名人数',
    waitlist_count     INT           NOT NULL DEFAULT 0 COMMENT '候补人数',
    need_audit         TINYINT       NOT NULL DEFAULT 0 COMMENT '报名是否需要审核 1是 0否',
    checkin_code       VARCHAR(64)            DEFAULT NULL COMMENT '签到码',
    status             TINYINT       NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1待审核 2已驳回 3报名中 4进行中 5已结束 6已取消 7审核不通过',
    audit_user_id      BIGINT                 DEFAULT NULL COMMENT '审核人ID',
    audit_time         DATETIME               DEFAULT NULL COMMENT '审核时间',
    audit_remark       VARCHAR(500)           DEFAULT NULL COMMENT '审核意见',
    score_avg          DECIMAL(3, 2)  NOT NULL DEFAULT 0.00 COMMENT '平均评分',
    comment_count      INT           NOT NULL DEFAULT 0 COMMENT '评价数',
    view_count         INT           NOT NULL DEFAULT 0 COMMENT '浏览量',
    deleted            TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_act_status (status),
    KEY idx_act_club (club_id),
    KEY idx_act_category (category_id),
    KEY idx_act_start (start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动表';

-- -------------------------------------------------------------
-- 11. 报名表（唯一索引 + 候补序号保证名额安全）
-- -------------------------------------------------------------
CREATE TABLE activity_signup (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT       NOT NULL COMMENT '活动ID',
    user_id     BIGINT       NOT NULL COMMENT '报名用户ID',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 0待审核 1已通过 2已取消 3候补中 4已拒绝',
    waitlist_no INT          NOT NULL DEFAULT 0 COMMENT '候补序号 0表示非候补',
    checkin_status TINYINT   NOT NULL DEFAULT 0 COMMENT '签到状态 0未签到 1已签到',
    remark      VARCHAR(255)          DEFAULT NULL COMMENT '备注/驳回原因',
    signup_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
    audit_time  DATETIME              DEFAULT NULL COMMENT '审核时间',
    cancel_time DATETIME              DEFAULT NULL COMMENT '取消时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_signup_activity_user (activity_id, user_id),
    KEY idx_signup_user (user_id),
    KEY idx_signup_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动报名表';

-- -------------------------------------------------------------
-- 12. 签到记录表
-- -------------------------------------------------------------
CREATE TABLE activity_checkin (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id  BIGINT      NOT NULL COMMENT '活动ID',
    signup_id    BIGINT               DEFAULT NULL COMMENT '报名记录ID',
    user_id      BIGINT      NOT NULL COMMENT '用户ID',
    checkin_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '签到时间',
    checkin_type TINYINT     NOT NULL DEFAULT 1 COMMENT '方式 1扫码 2人工补签',
    status       TINYINT     NOT NULL DEFAULT 1 COMMENT '结果 1正常 2异常',
    ip           VARCHAR(64)          DEFAULT NULL COMMENT '签到IP',
    remark       VARCHAR(255)         DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (id),
    UNIQUE KEY uk_checkin_activity_user (activity_id, user_id),
    KEY idx_checkin_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动签到表';

-- -------------------------------------------------------------
-- 13. 评价表
-- -------------------------------------------------------------
CREATE TABLE activity_comment (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id   BIGINT        NOT NULL COMMENT '活动ID',
    user_id       BIGINT        NOT NULL COMMENT '评价用户ID',
    score         TINYINT       NOT NULL DEFAULT 5 COMMENT '评分 1-5',
    content       VARCHAR(1000) NOT NULL COMMENT '评价内容',
    anonymous     TINYINT       NOT NULL DEFAULT 0 COMMENT '是否匿名 1匿名',
    reply_content VARCHAR(1000)          DEFAULT NULL COMMENT '负责人回复',
    reply_user_id BIGINT                 DEFAULT NULL COMMENT '回复人ID',
    reply_time    DATETIME               DEFAULT NULL COMMENT '回复时间',
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '状态 1显示 0隐藏',
    deleted       TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_comment_activity_user (activity_id, user_id),
    KEY idx_comment_activity (activity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '活动评价表';

-- -------------------------------------------------------------
-- 14. 公告表
-- -------------------------------------------------------------
CREATE TABLE notice (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title        VARCHAR(150) NOT NULL COMMENT '标题',
    content      TEXT COMMENT '正文',
    type         TINYINT      NOT NULL DEFAULT 1 COMMENT '类型 1系统公告 2社团通知',
    club_id      BIGINT                DEFAULT NULL COMMENT '所属社团',
    publisher_id BIGINT                DEFAULT NULL COMMENT '发布人ID',
    is_top       TINYINT      NOT NULL DEFAULT 0 COMMENT '是否置顶',
    status       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1已发布 0草稿 2已下线',
    view_count   INT          NOT NULL DEFAULT 0 COMMENT '浏览量',
    publish_time DATETIME              DEFAULT NULL COMMENT '发布时间',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_notice_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '公告表';

-- -------------------------------------------------------------
-- 15. 操作日志表
-- -------------------------------------------------------------
CREATE TABLE sys_operation_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT                DEFAULT NULL COMMENT '操作人ID',
    username    VARCHAR(64)           DEFAULT NULL COMMENT '操作人账号',
    module      VARCHAR(64)           DEFAULT NULL COMMENT '所属模块',
    operation   VARCHAR(128)          DEFAULT NULL COMMENT '操作描述',
    method      VARCHAR(255)          DEFAULT NULL COMMENT '方法名',
    request_uri VARCHAR(255)          DEFAULT NULL COMMENT '请求URI',
    params      TEXT COMMENT '请求参数',
    ip          VARCHAR(64)           DEFAULT NULL COMMENT 'IP',
    cost_time   BIGINT       NOT NULL DEFAULT 0 COMMENT '耗时(ms)',
    success     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否成功',
    error_msg   VARCHAR(1000)         DEFAULT NULL COMMENT '异常信息',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_log_user (user_id),
    KEY idx_log_time (create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '操作日志表';

-- -------------------------------------------------------------
-- 16. 文件表
-- -------------------------------------------------------------
CREATE TABLE sys_file (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    original_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_name     VARCHAR(255) NOT NULL COMMENT '存储文件名',
    file_path     VARCHAR(500) NOT NULL COMMENT '存储路径',
    url           VARCHAR(500) NOT NULL COMMENT '访问地址',
    size          BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
    content_type  VARCHAR(128)          DEFAULT NULL COMMENT 'MIME类型',
    biz_type      VARCHAR(32)  NOT NULL DEFAULT 'common' COMMENT '业务类型 cover/logo/avatar/common',
    uploader_id   BIGINT                DEFAULT NULL COMMENT '上传人',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_file_uploader (uploader_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '文件表';

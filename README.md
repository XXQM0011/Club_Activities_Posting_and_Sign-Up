<div align="center">

# 高校社团活动发布与报名平台

**基于 Spring Boot 3 + Vue 3 + 微信小程序的社团活动全生命周期管理平台**

创建 → 审核 → 发布 → 报名 / 候补 → 扫码签到 → 评价反馈 → 数据统计

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.14-6DB33F?logo=springboot&logoColor=white)
![Vue](https://img.shields.io/badge/Vue-3.5-4FC08D?logo=vuedotjs&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-5.0%20(optional)-DC382D?logo=redis&logoColor=white)
![WeChat](https://img.shields.io/badge/MiniProgram-native-07C160?logo=wechat&logoColor=white)

**102** 个 REST 接口 · **18** 张表 · **34** 个 Web 页面 · **14** 个小程序页面 · **310** 条自动化用例

</div>

---

## 目录

- [项目简介](#项目简介)
- [功能概览](#功能概览)
- [技术栈](#技术栈)
- [系统架构](#系统架构)
- [核心业务流程](#核心业务流程)
- [设计要点](#设计要点)
- [数据库设计](#数据库设计)
- [快速开始](#快速开始)
- [自动化测试](#自动化测试)
- [项目结构](#项目结构)
- [文档](#文档)
- [已知限制](#已知限制)

---

## 项目简介

高校社团办活动，长期存在几个具体麻烦：名额靠人工登记容易超卖、临时有人退出名额就空着、到场签到靠纸笔容易代签、活动结束后数据散落在各个群里没法复盘。

本项目把这条链路做成一套系统：社团负责人线上创建活动并提交审核，管理员审核通过后活动进入报名期，学生报名（名额满则进候补队列，有人取消自动递补），到场后用签到码 / 二维码 / 一键签到完成实名签到，活动结束后评价打分，所有数据沉淀到统计看板。

一套后端 API 同时服务 **Web 管理端**（管理员、负责人使用）和 **微信小程序**（学生现场使用）。

---

## 功能概览

### 三类角色

| 角色 | 职责 |
| --- | --- |
| **管理员 `ADMIN`** | 用户与角色、社团档案、活动审核、分类维护、公告、全平台统计、操作日志 |
| **社团负责人 `LEADER`** | 负责社团的活动创建与提交审核、报名名单审核与导出、发起签到、回复评价、本社团统计 |
| **学生 `STUDENT`** | 浏览检索、报名 / 取消 / 候补、按负责人设定的方式签到、评价打分、查看个人数据 |

### 功能矩阵

| 模块 | 管理员 | 社团负责人 | 学生 |
| :--- | :--- | :--- | :--- |
| 账号 | 登录 · 改密 · 改资料 | 登录 · 改密 · 改资料 | 注册 · 登录 · 改密 · 改资料 |
| 用户管理 | 列表 · 禁用 · 重置密码 · 分配角色 | — | — |
| 角色权限 | 角色列表 · 权限树配置 | — | — |
| 社团 | 增删改 · 指定负责人 · 停用 | 查看并编辑本社团 · 审核入社申请 | 浏览 · 申请加入 / 退出 · 我的社团 |
| 活动 | 全平台查询 · 删除 | 创建 · 编辑 · 提交审核 · 删除 | 浏览 · 检索 · 详情 |
| 活动审核 | 通过 / 驳回（可改后重提）/ 审核不通过（终态） | 查看驳回原因或不通过理由 | — |
| 报名 | — | 名单 · 审核 · 导出 Excel | 报名 · 取消 · 候补 |
| 签到 | — | 签到管理 → 发起签到（三种方式 + 自定时长）· 中途结束 · 签到率 · 人工补签 | 一键签到 / 输入签到码 / 扫码或上传二维码图片 |
| 评价 | 删除违规评价 | 回复评价 | 发表评价（1–5 星，匿名可选） |
| 分类 | 活动分类 · 社团类型 | — | — |
| 公告 | 发布系统公告（同时推送站内通知） | 发布社团通知 | 浏览 |
| 通知 | 通知中心（四分类）· 管理通知 · 公告管理已独立为「通知公告」模块 | 通知中心 · 审核入社申请 · 报名与活动审核提醒 | 通知中心 · 入社结果 · 报名结果 · 签到提醒 |
| 提醒 | 顶栏铃铛未读角标 + 登录后首页弹窗汇总未读，可关闭或一键跳转通知中心 | 同左 | 同左 |
| 统计 | 平台总览 · 趋势 · 分类占比 · 社团排行 | 与管理员同一套看板（当前未按社团过滤） | — |
| 日志 | 操作日志查询 | — | — |

完整功能点清单（含 `U-01` / `A-07` / `S-05` 等编号与优先级）见 [项目方案.md](./项目方案.md) 第七章。

---

## 技术栈

### 后端

| 组件 | 版本 | 用途 |
| :--- | :--- | :--- |
| Java | 17 (Corretto) | 开发语言 |
| Spring Boot | 3.5.14 | Web / Validation / AOP / Data-Redis |
| MyBatis-Plus | 3.5.18.1 | ORM、分页、条件构造器、逻辑删除 |
| MySQL | 8.0.28 | 关系型数据库（utf8mb4） |
| Redis | 5.0.14 | 浏览量批量累加、分类与统计缓存（**可降级**） |
| JJWT | 0.12.7 | JWT 签发与校验（HS256） |
| Spring Security Crypto | — | BCrypt 密码加密 |
| ZXing | 3.5.3 | 生成签到二维码 + 图片解码识别 |
| EasyExcel | 3.3.4 | 报名名单导出 xlsx |
| Lombok | — | 简化样板代码 |
| Maven | 3.10.1 | 构建工具 |

### 前端

| 端 | 技术 |
| :--- | :--- |
| Web 管理端 | Vue 3 + Vite 6 + Element Plus + Pinia + Vue Router + Axios + ECharts + wangEditor 5 |
| 学生移动端 | 微信原生小程序（WXML / WXSS / JS） |

---

## 系统架构

![系统分层架构](<docs/images/fig-04-01-系统分层架构.png>)

```
浏览器 / 微信小程序
        │  HTTP + JSON（Authorization: Bearer <JWT>）
        ▼
┌─────────────────────────────────────────────────┐
│  Controller  RESTful 控制器（102 个接口）        │
│  ├─ @RequireRole / @RequirePermission  权限注解 │
│  └─ @OperationLog  操作日志切面                 │
├─────────────────────────────────────────────────┤
│  Service  业务逻辑（事务边界在这一层）          │
├─────────────────────────────────────────────────┤
│  Mapper  MyBatis-Plus（复杂 SQL 用注解）        │
└─────────────────────────────────────────────────┘
        │                          │
        ▼                          ▼
     MySQL 8.0                 Redis 5.0（可选）
   18 张表 / 事务              缓存 + 浏览量累加
```

**横切关注点**：`AuthInterceptor` 统一解析 JWT 并写入 `UserContext`；`GlobalExceptionHandler` 把业务异常翻译成统一响应体；`JacksonConfig` 统一 `LocalDateTime` 序列化格式。

---

## 核心业务流程

```
负责人创建活动(草稿)
      ↓ 提交审核
    待审核 ──管理员驳回（须填理由）──→ 已驳回 ──(修改后重新提交)──→ 待审核
      │
      └──管理员审核不通过（须填理由）──→ 审核不通过（终态，不可再提交）
      ↓ 管理员通过
    报名中 ──→ 学生报名
                ├── 名额未满 → 已通过（占名额）
                └── 名额已满 → 候补中（waitlist_no 排队）
                                └── 有人取消 → 队首自动转正
      ↓ 到达开始时间（定时任务每 10 秒扫描，约 0.5 秒内自动流转）
    进行中 ──→ 负责人发起签到 ──→ 学生按方式签到
      ↓ 到达结束时间
    已结束 ──→ 学生评价 ──→ 负责人 / 管理员查看统计
```

每一步状态变化都会向相关角色投递一条站内通知，点开即可直达处理页：

| 业务事件 | 接收人 | 分类 | 点开后去哪 |
| :--- | :--- | :---: | :--- |
| 负责人提交活动 | 全部管理员 | 管理 | 活动审核页 |
| 管理员审核活动 | 该活动负责人 | 管理 | 我的活动（看通过 / 驳回原因） |
| 学生申请入社 | 该社团负责人 | 社团 | 我负责的社团 → 入社申请页签 |
| 负责人审核入社 | 申请学生 | 社团 | 我的社团 |
| 学生报名（需审核） | 该活动负责人 | 活动 | 报名名单页 |
| 负责人审核报名 | 报名学生 | 活动 | 我的报名 |
| 负责人发起签到 | 已通过报名的学生 | 活动 | 活动详情（签到入口） |
| 管理员发布系统公告 | 全部启用用户 | 校级 | 公告详情 |

### 状态机

![活动状态机](<docs/images/fig-03-02-活动状态机.png>)

**活动状态**（8 种）

| 值 | 状态 | 允许动作 |
| :---: | :--- | :--- |
| 0 | 草稿 | 编辑 · 删除 · 提交审核 |
| 1 | 待审核 | 管理员通过 / 驳回 / 审核不通过（后两者须填理由） |
| 2 | 已驳回 | 编辑 · 重新提交（列表与编辑页均显示驳回原因） |
| 3 | 报名中 | 报名 · 候补 · 删除；到开始时间自动转进行中 |
| 4 | 进行中 | 发起签到 · 签到 · 人工补签；**不可删除** |
| 5 | 已结束 | 评价 · 统计 · 删除（终态） |
| 6 | 已取消 | 查看 · 删除（终态） |
| 7 | 审核不通过 | 仅查看（终态，**不可编辑、不可重新提交、不可取消**） |

**报名状态**（5 种）

| 值 | 状态 | 说明 |
| :---: | :--- | :--- |
| 0 | 待审核 | 活动开启「报名需审核」时 |
| 1 | 已通过 | 占名额，可签到 |
| 2 | 已取消 | 释放名额，触发候补转正 |
| 3 | 候补中 | `waitlist_no` 记录排队序号 |
| 4 | 已拒绝 | 负责人驳回申请 |

### 报名与候补流转

![报名与候补流程](<docs/images/fig-03-03-报名与候补流程.png>)

---

## 设计要点

### 1. 名额绝不超卖：不用「先查后改」

超卖的经典成因是「先 `SELECT` 判断剩余名额，再 `UPDATE` 扣减」——两步之间别人也能读到同样的剩余数。本项目把判断和扣减压进**一条 SQL**，用受影响行数判定成败：

```sql
UPDATE activity
   SET enrolled_count = enrolled_count + 1
 WHERE id = #{activityId}
   AND enrolled_count < capacity
   AND deleted = 0
```

- 返回 `1` → 抢到名额，继续插入报名记录；
- 返回 `0` → 名额已满，转入候补队列。

配合 `activity_signup` 上的唯一索引 `uk_signup_activity_user(activity_id, user_id)`，双重保险：即使并发穿透到插入阶段，数据库也会用 `DuplicateKeyException` 拦下重复报名。**这条链路不依赖 Redis，缓存整体下线也不影响名额正确性。**

### 2. 候补自动转正：一个事务里完成一串动作

有人取消报名时，`SignupService.cancel` 在一个事务内依次执行：

1. 把当前报名置为已取消（`status = 2`、记下取消时间、清空 `waitlist_no`）；
2. 按「原来是否占名额」分别释放 `enrolled_count` 或 `waitlist_count`（`releaseSlot` 带 `> 0` 保护，不会减成负数）；
3. 若原来占的是名额，调 `promoteFirstWaitlist`：先 `SELECT ... FOR UPDATE` 锁住活动行，再取 `waitlist_no` 最小的候补者转正 —— 转正的更新语句自带 `AND status = 3` 条件，防止并发下同一个人被转正两次。

`waitlist_no` 在活动维度内递增，取消后不重排，保持「先来先得」的语义。

> **这里有个已知漏洞**：锁是在「转正」这一步才加的，`cancel` 入口本身没有锁、`updateById` 也没带 `WHERE status = 1`，所以两个人同时点取消时两次都会通过状态检查，各自减一次名额（并发用例 `TC-CON-06` 实测 5 次并发取消全部成功）。名额计数会偏小。修法是把锁提到方法开头，或把更新改成带状态条件的原子语句。详见文末「已知限制」。

### 3. 三种签到方式，由负责人发起时决定

| 方式（`activity.checkin_mode`） | 值 | 学生端交互 |
| :--- | :---: | :--- |
| 无条件签到 | 1 | 点一下「立即签到」即完成 |
| 签到码签到 | 2 | 输入负责人设定的签到码（可自定义，最长 64 字符） |
| 二维码签到 | 3 | 扫负责人展示的二维码，或上传二维码图片识别 |

签到记录表另用 `checkin_type` 区分实际发生的方式（1 扫码 / 2 人工补签 / 3 无条件 / 4 签到码），这样看名单能区分「到场是扫的码还是点的立即签到」。

负责人发起签到时同时设定**持续时长**（1 分钟 ~ 7 天），系统写入 `activity.checkin_start_time` / `checkin_end_time`，取代原来「活动开始前 60 分钟 ~ 开始后 120 分钟」的写死窗口。中途可「结束签到」，把结束时间提前到当前时刻。

两个实现细节：

- **二维码图片解码**（ZXing `MultiFormatReader` + `TRY_HARDER`）失败时会**放大 2 倍重试一次**，应对手机截图分辨率偏低的情况；解码后不仅校验内容格式，还比对 `code` 与活动当前的签到码是否一致 —— 否则学生把昨天截图发群里，今天照样能签。
- **二维码签到保留两条途径**：真机调摄像头扫码、无摄像头环境上传二维码图片。两者由配置 `club.checkin.qr-scan-mode`（`image` / `camera` / `both`）切换，后端转成两个布尔开关随会话下发，两端只按开关渲染，不在客户端写死逻辑。

### 4. 缓存：只做能证明收益的事

Redis 在这里承担三类工作，**都不参与正确性判定**：

| 用途 | Key | TTL | 失效方式 |
| :--- | :--- | :--- | :--- |
| 浏览量累加 | `club:activity:view:`（Hash，field = 活动 ID） | 2 天 | 定时批量回写 |
| 分类列表 | `club:category:activity` / `club:category:club` | 10 分钟 | 写操作主动删除 |
| 统计聚合 | `club:stat:dashboard` / `club:stat:overview:*` | 60 秒 | 写操作事务提交后 SCAN 删除 |

几个刻意的选择：

- **浏览量用 Hash 累加 + 30 秒批量回写**，而不是每次浏览 `UPDATE activity SET view_count + 1`。后者高频访问时会在同一行上排队等行锁。回写时用 `HINCRBY -delta` **扣减而不是删除**字段 —— 删掉会把回写窗口内新产生的浏览一起吞掉。
- **统计缓存只在事务提交后失效**。若在事务内就删缓存，存在这样的竞态：请求 A 删了缓存但尚未提交 → 请求 B 未命中，用旧数据回填 → A 才提交 → 缓存里留下脏数据，一直等到 TTL 过期。
- **按前缀清理用 `SCAN` 不用 `KEYS`**。`KEYS` 会阻塞整个 Redis 实例。
- **故障自动降级 + 自愈**：Redis 挂掉时所有读路径回落到数据库（功能不受影响，仅性能下降），`/api/health` 会显示 `"redis":"DEGRADED","cacheMode":"database-only"`；浏览量的定时回写任务每 30 秒顺带 `PING` 一次，连上即自动切回，**不需要重启后端**。

> **关于「Redis 预扣名额」**：方案初期曾计划用它做第三层防护，实际评估后放弃 —— 缓存与数据库之间存在无法消除的不一致窗口，预扣成功而落库失败需要补偿回滚，预扣键丢失又得靠数据库兜底，而兜底逻辑本身就是上面那两行原子 SQL。在本科毕设的数据量级下，这一层只有性能收益却要承担补偿与对账的复杂度，性价比为负。详细论证见 [docs/系统设计与实现.md](./docs/系统设计与实现.md) 3.3.2。

### 5. 权限：注解声明 + 数据级隔离

- `AuthInterceptor` 统一解析 JWT 写入 `UserContext`；Controller 方法用 `@RequireRole` 声明所需角色（52 处），拦截器另实现 `@RequirePermission` 权限点校验，管理员默认通行；
- **数据级隔离**在 Service 层做：负责人的列表查询带 `mine=true` 时按 `presidentId` 过滤（管理员不受限）；写操作统一走 `assertLeader(clubId)`，越权返回业务码 `3004`「仅本社团负责人可以操作」；
- 负责人无法通过接口篡改 `presidentId` / `status` 这两个字段 —— 这两个赋值被限制在管理员分支内。

### 6. 删除活动要连带清理，否则学生会看到「幽灵报名」

`activity` 是逻辑删除，但报名 / 签到 / 评价表都以 `activity_id` 关联。学生端「我的报名」是拿报名记录回查活动补标题的 —— 活动被删后查不到，就会留下标题空白、状态未知的孤儿条目。

所以删除动作在同一事务里依次清理 `activity_signup`、`activity_comment`、`activity_checkin`（这张表没有 `deleted` 字段，是物理删除），最后逻辑删除 `activity`；**进行中的活动禁止删除**，必须先结束或取消。

批量删除接口逐条校验而非整批回滚：部分成功时返回 `{ deletedCount, skipped: [{ id, title, reason }] }`，把「为什么这条没删掉」明确告诉前端。

### 7. 站内通知：业务代码只管发，投递失败不许拖垮主流程

通知是「一条业务事件 → 若干接收人 × 一条消息」的映射。实现上只做两件事：业务方法在关键节点调 `notificationService.push / pushAll / pushAdmins / pushClubLeader`，剩下的交给 `NotificationService`。

- **四类分桶**：`category` 取 1 校级 / 2 社团 / 3 活动 / 4 管理。分类权限写在 `NoticeCategory.roles()` 一处 —— 分类 4（管理通知）只允许 `ADMIN` / `LEADER` 可见，`page` 与 `readAll` 入口都会先校验，学生直接传 `category=4` 会拿到 `403`，而不是拉回一堆不该看的通知。
- **通知不能反噬业务**：`push` 内部 `try/catch` 吞掉异常并只 `log.warn`，通知写失败绝不让报名 / 审核 / 签到这些主事务回滚。也**没有**为了隔离而给 `push` 开 `REQUIRES_NEW` —— 那会挂起外层事务并额外占用一条连接，压测下 20~40 并发就能打满连接池，与「不影响主业务」的目标正好相反。
- **点击即处理**：每条通知带 `linkType` + `linkId`，前端 `utils/noticeLink.js` 把 9 种 `linkType` 翻译成路由 —— 负责人点「新的入社申请」直接打开该社团抽屉的「入社申请」页签，管理员点「活动提交审核」直达审核页，学生点「发起签到」直达活动详情。渲染前先调 `POST /api/notification/{id}/read` 标记已读。
- **未读数与弹窗**：`GET /api/notification/unread-count` 返回总数与四个分类计数，前端 `stores/notice.js` 每 60 秒轮询一次并驱动顶栏铃铛角标；`NoticePopup` 在进入系统后按天弹一次未读汇总（`sessionStorage` 去重），可「知道了」关闭或「查看全部」跳通知中心。
- **埋点按状态迁移写，不按接口写**：活动进入「待审核」有三条路 —— 新建时勾选「保存并提交审核」、编辑草稿/已驳回时勾选「保存并提交审核」、列表里点「提交审核」。三条路统一调 `ActivityService.notifyActivitySubmitted`，否则最常见的「保存并提交审核」一旦漏埋，管理员就一条提醒都收不到（这个坑真实踩过）。

---

## 数据库设计

![E-R 图](<docs/images/fig-03-01-E-R图.png>)

共 **18 张表**：

| 分组 | 表 |
| :--- | :--- |
| 权限体系 | `sys_role` · `sys_permission` · `sys_role_permission` · `sys_user` · `sys_user_role` |
| 社团 | `club_category` · `club` · `club_member` |
| 活动 | `activity_category` · `activity` |
| 报名与签到 | `activity_signup` · `activity_checkin` |
| 互动 | `activity_comment` · `notice` · `user_notice`（站内通知） · `club_apply`（入社申请） |
| 支撑 | `sys_operation_log` · `sys_file` |

**关键设计**

- `activity_signup` 唯一索引 `uk_signup_activity_user(activity_id, user_id)` —— 数据库层面杜绝重复报名；
- 冗余计数 `activity.enrolled_count` / `waitlist_count` —— 高频读场景避免 `COUNT(*)`，事务内同步维护，另有每日 03:00 的全表校准任务兜底；
- `activity_checkin` 唯一索引 `uk_checkin_activity_user` —— 一人一活动只能签一次；
- 逻辑删除 `deleted` + 自动填充 `create_time` / `update_time`；
- 索引覆盖外键列、`status` 与时间范围查询列。

完整的字段说明见 [docs/数据库设计说明书.md](./docs/数据库设计说明书.md)。

---

## 快速开始

> **想省事**：项目根目录双击 **`启动.bat`**。它会自动检查环境、拉起 MySQL 与 Redis、按需打包并启动后端 8088、启动前端 5273、轮询健康检查并用真实账号试登录一次，最后打开浏览器。用完双击 **`停止.bat`**。
> 脚本本体是 `scripts/start.ps1` / `scripts/stop.ps1`，`start.ps1` 支持 `-Build`（强制重打包）、`-NoBrowser`、`-NoPause`、`-Timeout`（默认 120 秒）；`stop.ps1` 支持 `-NoPause`、`-IncludeRedis`（默认不停 Redis）。

### 环境要求

| 组件 | 要求 | 说明 |
| :--- | :--- | :--- |
| JDK | 17+ | 若系统默认是 1.8，需显式指定 `JAVA_HOME` |
| Maven | 3.6+ | |
| MySQL | 8.0+ | 默认 3306，账号 `root` / `123456` |
| Redis | 5.0+ | **可选**，脚本会自动尝试启动；未启动则自动降级 |
| Node.js | 18+ | |

### 初始化数据库

```bash
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/01_schema.sql
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/02_seed.sql
# 必须执行：给 activity 补签到方式与签到起止时间三个字段（实体类已引用，缺了会报 Unknown column）
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/04_checkin_mode.sql
# 必须执行：新增站内通知表 user_notice 与入社申请表 club_apply（缺了通知中心与加入社团都会报错）
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/05_notification.sql
# 可选：批量演示数据（200 用户 / 80 活动，用于统计图表效果）
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/03_mock.sql
```

> `01_schema.sql` 是改造前的基础表结构，`04_checkin_mode.sql` 与 `05_notification.sql` 是在它之上的增量脚本，三者缺一不可。`03_mock.sql` 只造演示数据，不装也能正常跑。

**默认账号（密码统一 `123456`）**

| 账号 | 角色 | 说明 |
| :--- | :--- | :--- |
| `admin` | 管理员 | 平台最高权限 |
| `leader1` | 社团负责人 | 计算机协会、青年志愿者协会、创业俱乐部 |
| `leader2` | 社团负责人 | 篮球社 |
| `leader3` | 社团负责人 | 摄影协会 |
| `student1` ~ `student6` | 学生 | 用于报名 / 签到演示 |

### 启动后端

```bash
cd backend
mvn -B clean package -DskipTests
java -jar target/club-platform.jar
```

访问 `http://localhost:8088/api/health`，响应体固定形状为 `{ code, message, data, timestamp, success }`，其中 `data` 为 `{"status":"UP","redis":"UP","cacheMode":"redis"}`（Redis 未启动时后两项为 `DEGRADED` / `database-only`，不影响其他接口）。

> 若 Maven 默认仓库目录不可写，用 `-s` 指定一份自定义 `settings.xml`，把 `localRepository` 指到可写目录。

### 启动 Web 端

```bash
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5273`。Vite 已把 `/api` 与 `/files` 代理到 `http://localhost:8088`。

### 启动小程序

1. 微信开发者工具 → 导入项目，目录选择 `miniprogram/`
2. AppID 可用测试号（本项目未接入微信登录，走账号密码登录）
3. 修改 `miniprogram/config.js` 的 `BASE_URL` 指向后端地址
4. 开发者工具中勾选「不校验合法域名」

> 注意：开发者工具自身没有摄像头，`wx.scanCode` 会用「选择图片」模拟取景，这是工具限制。真机上会正常调起相机。

---

## 自动化测试

项目自带 **310 条**接口用例、13 个套件，零第三方依赖（Node.js 原生 `fetch` + 自写断言），覆盖认证、活动、报名、签到、评价、社团、用户、公告、文件、统计、安全、并发与性能。

```bash
# 1) 准备夹具库（脚本带护栏，指向生产库会直接拒绝执行）
powershell -NoProfile -ExecutionPolicy Bypass -File tests/reset-fixture.ps1

# 2) 跑全部
node tests/run.mjs

# 只跑某组 / 某条
node tests/run.mjs signup
node tests/run.mjs --grep TC-CON-03
```

| 套件 | 用例数 | 套件 | 用例数 |
| :--- | :---: | :--- | :---: |
| 01-auth 认证 | 22 | 08-notice 公告 | 21 |
| 02-activity 活动 | 34 | 09-file 文件 | 31 |
| 03-signup 报名 | 28 | 10-stat 统计 | 16 |
| 04-checkin 签到 | 19 | 11-security 安全 | 35 |
| 05-comment 评价 | 19 | 12-concurrency 并发 | 12 |
| 06-club 社团 | 30 | 13-performance 性能 | 16 |
| 07-user 用户 | 27 | **合计** | **310** |

测试默认打 `http://127.0.0.1:8090` + `club_platform_test` 库，与开发库隔离。用例明细见 [docs/测试用例设计.md](./docs/测试用例设计.md)，结论与压测数据见 [docs/测试报告.md](./docs/测试报告.md)。

---

## 项目结构

```
.
├── backend/               Spring Boot 后端（142 个 Java 文件）
│   └── src/main/
│       ├── java/com/club/platform/
│       │   ├── common/    统一响应、异常、分页
│       │   ├── config/    MyBatis-Plus、WebMvc、Jackson
│       │   ├── security/  JWT、拦截器、用户上下文、权限注解
│       │   ├── constant/  状态常量、签到方式、缓存 key
│       │   ├── entity/ mapper/ service/ controller/ dto/ vo/
│       │   ├── aspect/    操作日志切面
│       │   └── task/      定时任务（状态流转、浏览量回写）
│       └── resources/
│           └── application.yml
│                          （复杂 SQL 以 @Select / @Update 注解写在 Mapper 接口里）
├── frontend/              Vue 3 Web 端（34 个页面）
│   └── src/{api,views,router,stores,components,layout,utils,styles}
├── miniprogram/           微信小程序（14 个页面）
│   ├── app.js / app.json / app.wxss / config.js
│   └── pages/{index,activity,club,notice,my,checkin,login}
├── sql/                   01_schema / 02_seed / 03_mock / 04_checkin_mode / 05_notification
├── tests/                 310 条接口用例（13 个套件）
├── docs/                  设计文档、接口文档、测试报告
│   └── images/            示意图（E-R 图、状态机、流程图）
├── scripts/               一键启停与运维脚本
├── 启动.bat / 停止.bat
└── *.md                   项目方案、开发文档、启动说明
```

---

## 文档

| 文档 | 内容 |
| :--- | :--- |
| [项目方案.md](./项目方案.md) | 需求与设计总纲：功能点清单、权限矩阵、状态机、数据库设计、页面规划 |
| [开发文档.md](./开发文档.md) | 开发者手册：环境搭建、代码规范、模块详解、测试、常见问题 |
| [启动说明.md](./启动说明.md) | 从零拉起项目：环境清单、连库、一键启动、故障排查 |
| [docs/系统设计与实现.md](./docs/系统设计与实现.md) | 架构、模块划分、核心流程的实现说明 |
| [docs/数据库设计说明书.md](./docs/数据库设计说明书.md) | E-R 图、表结构详表、索引说明 |
| [docs/接口文档.md](./docs/接口文档.md) | 102 个 REST 接口的路径、参数、响应示例 |
| [docs/测试用例设计.md](./docs/测试用例设计.md) | 310 条用例的设计方法与明细 |
| [docs/测试报告.md](./docs/测试报告.md) | 功能测试结论、并发压测结果、已知问题 |

---

## 已知限制

写在这里是为了让评估者少走弯路，也避免后续误判：

- **并发下候补序号会重复**：`ActivitySignupMapper.nextWaitlistNo` 是 `SELECT IFNULL(MAX(waitlist_no), 0) + 1 ... WHERE activity_id = ?`，这条查询没有加锁。多个事务同时进入候补分支时会读到同一个 `MAX`，拿到相同序号（并发用例 `TC-CON-03` 实测 10 个候补全部拿到 `waitlist_no = 1`）。名额计数不受影响，但候补的「先来先得」顺序会失效。正确做法是取号前先 `selectByIdForUpdate` 锁活动行，或用 Redis `INCR`。
- **并发取消同一报名会重复释放名额**：`SignupService.cancel` 先 `selectById` 读状态、再 `updateById` 改状态，既没加行锁也没在 `UPDATE` 上带 `WHERE status = 1` 条件。两个人同时点「取消」时两次都会通过状态检查，各自把 `enrolled_count` 减 1（`TC-CON-06` 实测 5 次并发取消全部返回成功），计数会比实际通过人数偏小。
- **签到码空间小且无唯一约束**：`generateCheckinCode()` 是 `"CK" + yyyyMMddHHmm + 三位随机数`，同一分钟内只有 1000 种取值，而 `activity.checkin_code` 上没有唯一索引。活动量大时存在撞码风险 —— 学生输入本活动的码，可能签到落到另一个同码活动上（`TC-CHK-19` 实测有重复）。
- **取消报名后不能再次报名同一活动**：`uk_signup_activity_user(activity_id, user_id)` 是普通唯一索引，取消只是把 `status` 置为 2、物理行仍然存在，所以同一用户再次报名会撞唯一索引，被兜底捕获后返回 `2005 你已报名该活动`。修复方向是取消时物理删除该行，或把索引改为只约束有效状态（`status IN (0,1,3)` 的函数索引）。当前版本未修，演示时请避开"取消后重报"这条路径。
- **部分业务异常返回 500 而非语义码**：归类在 `BusinessException(String)` 的校验失败（分类重名、社团重名、重复入社、负责人退社、删除仍有活动的社团等）统一落到 `ResultCode.ERROR`（业务码 `500`），而 `ResultCode` 里其实已定义了 `409` / `6002` 等更贴切的码。功能上会拦住，但前端只能提示「服务器开小差了」。完整清单见 [docs/测试报告.md](./docs/测试报告.md) 6.2 的 `T-01`。
- **未实现微信登录**：小程序登录页有「微信一键登录」按钮，但后端没有对应接口（`/api/auth/wx-login` 只在 `WebMvcConfig` 的免登录白名单里预留了路径，`AuthController` 中并无该方法），点击会返回 `500`。请用「快速开始 → 默认账号」里的账号密码登录。
- **负责人统计未按社团隔离**：`/api/stat/*` 只校验 `ADMIN` / `LEADER` 角色，SQL 未按 `club_id` 过滤，所以负责人看到的看板与管理员一致。若要做成「只看本社团」，需在 `StatMapper` 的九条查询上补社团条件。
- **无生产部署产物**：仓库只有开发形态，没有 Nginx 配置与 `prod` 配置档；上线需自行构建并配置反向代理。
- **未做容器化与 CI**：没有 Dockerfile / docker-compose / 流水线配置。
- **压测规模有限**：并发用例验证的是正确性（不超卖、不重复签到），未做长时间高负载压测，因此不提供 QPS 类指标。
- **界面截图未入库**：`docs/images/` 只保留不含个人信息的示意图；界面截图含演示账号的姓名与学号，已由 `.gitignore` 排除。
- **单机单实例**：定时任务与缓存均按单实例设计，多实例部署需要引入分布式锁与任务调度协调。

---

<div align="center">



</div>

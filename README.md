# 基于 SpringBoot + Vue 的高校社团活动发布与报名平台

面向高校社团场景的**活动全生命周期管理平台**：社团负责人创建活动 → 管理员审核把关 → 学生移动端报名 / 候补 → 现场扫码签到 → 活动结束评价反馈 → 数据统计沉淀，形成从"创建"到"复盘"的完整业务闭环。

---

## 一、项目特色

| 特色 | 说明 |
| --- | --- |
| **名额绝不超卖** | 唯一索引防重复报名 + 条件原子更新抢名额，两层数据库防护，不依赖缓存 |
| **候补自动转正** | 名额满后进候补队列，有人取消时在同一事务内自动把队首转正 |
| **签到方式自选** | 负责人发起签到时可选无条件 / 签到码 / 二维码三种方式并自定义时长，小程序按方式自动切换签到界面 |
| **状态机驱动** | 活动 7 种状态、报名 5 种状态，流转规则集中的状态机管理，非法流转直接拦截 |
| **三端统一** | Web 管理端与微信小程序共用同一套 RESTful 接口与 RBAC 权限体系 |
| **移动优先** | 小程序免安装，到场即签（点一下 / 输码 / 扫码），适配校园线下活动场景 |

---

## 二、技术栈

### 后端

| 组件 | 版本 | 用途 |
| --- | --- | --- |
| Java | 17 (Amazon Corretto) | 开发语言 |
| Spring Boot | 3.5.14 | 基础框架（Web / Validation / AOP / Data-Redis） |
| MyBatis-Plus | 3.5.18.1 | ORM、分页插件、条件构造器、逻辑删除 |
| MySQL | 8.0.28 | 关系型数据库，utf8mb4 |
| Redis | 5.0.14 | 浏览量批量累加、分类与统计聚合缓存（**可降级**，未启动不影响功能） |
| JJWT | 0.12.7 | JWT 签发与校验（HS256） |
| Spring Security Crypto | — | BCrypt 密码加密 |
| ZXing | 3.5.3 | 生成签到二维码 |
| EasyExcel | 3.3.4 | 报名名单导出 xlsx |
| Jsoup | — | 富文本 HTML 白名单过滤（防 XSS） |
| Lombok | — | 简化样板代码 |
| Maven | 3.10.1 | 构建工具 |

### 前端

| 端 | 技术 |
| --- | --- |
| Web 管理端 | Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios + ECharts + wangEditor |
| 学生移动端 | 微信原生小程序（WXML / WXSS / JS） |

---

## 三、功能模块

### 三类角色

- **系统管理员（ADMIN）**：管人、管社团、管审核、看全局数据
- **社团负责人（LEADER）**：管自己社团的活动、报名、签到、评价
- **学生（STUDENT）**：浏览、报名、签到、评价

### 功能清单

| 模块 | 管理员 | 社团负责人 | 学生 |
| --- | --- | --- | --- |
| 账号 | 登录、改密、改资料 | 登录、改密、改资料 | 注册、登录、改密、改资料 |
| 用户管理 | 列表、禁用、重置密码、分配角色 | — | — |
| 角色权限 | 角色列表、权限树配置 | — | — |
| 社团 | 增删改、指定负责人、停用 | 编辑本社团 | 浏览、申请加入 |
| 活动 | 全平台活动查询 | 创建、编辑、提交审核、撤回 | 浏览、检索、看详情 |
| 活动审核 | 通过 / 驳回 / 退回修改 | 查看审核进度与意见 | — |
| 报名 | — | 查看名单、审核报名、导出 Excel | 报名、取消、候补 |
| 签到 | — | 签到管理（按社团筛出进行中/报名中的活动）→ 发起签到（无条件 / 签到码 / 二维码，自定时长）、中途结束、看签到率、人工补签 | 按时段按方式签到（点一下即签 / 输入签到码 / 扫码或上传二维码图片） |
| 评价 | 隐藏违规评价 | 回复评价 | 发表评价 |
| 分类 | 活动分类、社团类型管理 | — | — |
| 公告 | 发布系统公告 | 发布社团通知 | 浏览 |
| 统计 | 平台总览、趋势图、分类饼图、社团排行 | 本社团活动统计 | 个人参与数据 |
| 日志 | 操作日志查询 | — | — |

完整 76 个功能点（含优先级编号 `U-01`、`A-07`、`S-05`…）见 [项目方案.md](./项目方案.md) 第七章。

---

## 四、业务流程

```
负责人创建活动(草稿)
      ↓ 提交审核
   待审核
      ↓ 管理员审核
   ├── 通过 ──→ 已发布(报名中) ──→ 学生报名
   │                                  ├── 名额未满 → 报名成功(已通过)
   │                                  └── 名额已满 → 候补队列(候补中)
   │                                                   └── 有人取消 → 自动转正队首
   ├── 驳回 ──→ 已驳回 ──(修改后重新提交)──→ 待审核
   └── 退回修改 ──→ 草稿（保留审核意见）
      ↓
报名成功 → 负责人发起签到（无条件 / 签到码 / 二维码，可设时长）→ 学生在签到时间内按对应方式签到
      ↓
   活动结束 → 学生评价（1–5 星 + 文字） → 负责人 / 管理员查看统计
```

### 状态机

**活动状态**

| 值 | 状态 | 可执行动作 |
| --- | --- | --- |
| 0 | 草稿 | 编辑、删除、提交审核 |
| 1 | 待审核 | 管理员通过/驳回/退回；负责人撤回 |
| 2 | 已驳回 | 编辑、重新提交 |
| 3 | 报名中 | 报名、候补；到开始时间自动转进行中 |
| 4 | 进行中 | 签到；到结束时间自动转已结束 |
| 5 | 已结束 | 评价、统计（终态） |
| 6 | 已取消 | 终态 |

**报名状态**

| 值 | 状态 | 说明 |
| --- | --- | --- |
| 0 | 待审核 | 活动开启"报名需审核"时 |
| 1 | 已通过 | 占名额，可签到 |
| 2 | 已取消 | 释放名额，触发候补转正 |
| 3 | 候补中 | `waitlist_no` 记录排队序号 |
| 4 | 已拒绝 | 负责人驳回申请 |

---

## 五、目录结构

```
基于SpringBoot+Vue的高校社团活动发布与报名平台的设计与实现/
├── README.md                  本文件：项目说明与快速开始
├── 开发文档.md                 开发者手册：环境、规范、模块详解
├── 项目方案.md                 需求与设计总纲（功能清单、权限矩阵、状态机）
├── sql/
│   ├── 01_schema.sql          建库建表（16 张表）
│   ├── 02_seed.sql            基础种子数据
│   └── 03_mock.sql            批量演示数据（可选导入）
├── backend/                   Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/club/platform/
│       │   ├── ClubPlatformApplication.java
│       │   ├── common/        统一响应、异常、分页
│       │   ├── config/        MyBatis-Plus、WebMvc、Jackson 序列化
│       │   ├── security/      JWT、认证拦截器、用户上下文、权限注解
│       │   ├── constant/      活动/报名状态、签到方式、缓存 key
│       │   ├── entity/        实体类
│       │   ├── mapper/        Mapper 接口
│       │   ├── service/       业务接口与实现
│       │   ├── controller/    RESTful 控制器
│       │   ├── dto/           请求对象
│       │   ├── vo/            响应对象
│       │   ├── aspect/        操作日志切面
│       │   └── task/          定时任务（状态流转、浏览量回写）
│       └── resources/
│           ├── application.yml
│           └── mapper/        复杂 SQL 的 XML
├── frontend/                  Vue3 Web 端
│   ├── package.json
│   ├── vite.config.js
│   └── src/{api,views,router,stores,components,utils,styles}
├── miniprogram/               微信小程序
│   ├── app.js / app.json / app.wxss
│   └── pages/...
├── scripts/                   一键启动/停止脚本（start.ps1 / stop.ps1）
├── tests/                     接口自动化用例（306 条，13 个套件）
│   ├── run.mjs                入口：node tests/run.mjs
│   ├── reset-fixture.ps1      重置夹具库
│   ├── lib/                   harness / api / fixture / jwt
│   ├── fixtures/01_fixture.sql
│   └── suites/01-auth.test.mjs ... 13-performance.test.mjs
├── docs/                      设计文档、接口文档、测试报告、测试用例设计
│   └── images/                论文插图（E-R 图、状态机、流程图；界面截图含个人信息，未入库）
```

---

## 六、数据库设计

共 16 张表：

| # | 表名 | 中文名 | 说明 |
| --- | --- | --- | --- |
| 1 | `sys_role` | 角色表 | ADMIN / LEADER / STUDENT |
| 2 | `sys_permission` | 权限表 | 功能权限点 |
| 3 | `sys_role_permission` | 角色权限关联 | 角色 ↔ 权限 |
| 4 | `sys_user` | 用户表 | 账号、实名、学院专业、openid |
| 5 | `sys_user_role` | 用户角色关联 | 用户 ↔ 角色 |
| 6 | `club_category` | 社团类型 | 学术科技 / 文化艺术 / 体育竞技 … |
| 7 | `club` | 社团表 | 社团档案、负责人、成员数 |
| 8 | `club_member` | 社团成员 | 成员与社团内角色 |
| 9 | `activity_category` | 活动分类 | 讲座论坛 / 文艺演出 / 体育竞赛 … |
| 10 | `activity` | 活动表 | 主表：名额、状态、签到码、评分 |
| 11 | `activity_signup` | 报名表 | 报名 / 候补 / 审核，唯一索引防重 |
| 12 | `activity_checkin` | 签到表 | 签到时间、方式、结果、IP |
| 13 | `activity_comment` | 评价表 | 评分、内容、负责人回复 |
| 14 | `notice` | 公告表 | 系统公告 + 社团通知 |
| 15 | `sys_operation_log` | 操作日志 | 审计追溯 |
| 16 | `sys_file` | 文件表 | 海报 / LOGO / 头像元数据 |

### 关键设计

- **`activity_signup` 唯一索引 `uk_signup_activity_user(activity_id, user_id)`**：从数据库层面杜绝重复报名
- **冗余计数字段** `activity.enrolled_count` / `waitlist_count`：高频读场景避免 `COUNT(*)`，事务内同步更新
- **`waitlist_no`**：活动维度内递增，取消后不重排，保持"先来先得"语义
- **逻辑删除** `deleted` + 自动填充 `create_time` / `update_time`
- **索引策略**：外键列、`status`、时间范围查询列（`start_time`）建普通索引

---

## 七、快速开始

> **想省事**：项目根目录双击 **`启动.bat`** —— 它会自动检查环境、起 MySQL、打包/启动后端 8088、启动前端 5273、验证数据库连通，最后自动打开浏览器。用完双击 **`停止.bat`** 收工。
> 脚本本体在 `scripts/start.ps1`（启动）与 `scripts/stop.ps1`（停止），支持 `-Build`（强制重打包）、`-NoBrowser`、`-Timeout 180` 等参数。
> 下面是手动分步的做法，出问题对照排查用。

### 7.1 环境要求

| 组件 | 版本要求 | 本项目实测版本 |
| --- | --- | --- |
| JDK | 17+ | 17.0.6 (Corretto，路径 `C:\Java\jdk-17`) |
| Maven | 3.6+ | 3.10.1 |
| MySQL | 8.0+ | 8.0.28，端口 3306 |
| Redis | 5.0+ | 5.0.14（**可选**，一键脚本会自动尝试启动；未启动自动降级） |
| Node.js | 18+ | 24.16.0 |

### 7.2 初始化数据库

```bash
# 建库建表
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/01_schema.sql

# 基础种子数据（10 用户 / 5 社团 / 10 活动 / 15 报名 / 7 签到 / 5 评价 / 4 公告）
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/02_seed.sql

# 批量演示数据（可选，200 用户 / 80 活动，用于统计图表与压测）
mysql -uroot -p123456 --default-character-set=utf8mb4 < sql/03_mock.sql
```

**默认账号（密码统一 `123456`）**

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `admin` | 管理员 | 平台最高权限账号 |
| `leader1` | 社团负责人 | 李明，计算机协会 |
| `leader2` | 社团负责人 | 王芳，篮球社 |
| `leader3` | 社团负责人 | 陈晨，摄影协会 |
| `student1` ~ `student6` | 学生 | 赵一鸣、钱多多、孙晓晓、李思远、周雨桐、吴俊杰 |

### 7.3 启动后端

```powershell
# 注意：若系统默认 java 是 1.8，必须显式指定 JDK 17
$env:JAVA_HOME = "C:\Java\jdk-17"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path

cd backend
mvn -B -s C:\Maven\settings.xml clean package -DskipTests
java -jar target/club-platform.jar
```

或直接 `mvn spring-boot:run`。启动后访问 `http://localhost:8088/api/health` 验证。

> **依赖仓库**：如果 Maven 默认的 `%USERPROFILE%\.m2\repository` 所在磁盘不可写，可用 `-s` 指定一份自定义 `settings.xml`，把 `localRepository` 指到其他目录，例如 `mvn -B -s C:\Maven\settings.xml clean package -DskipTests`。

### 7.4 启动 Web 端

```powershell
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5273`。开发环境 Vite 已配置 `/api` 代理到 `http://localhost:8088`。

### 7.5 启动小程序

1. 打开微信开发者工具
2. 导入项目，目录选择 `miniprogram/`
3. AppID 选择"测试号"即可（不使用真实微信登录）
4. 修改 `config.js` 中的 `BASE_URL` 为 `http://127.0.0.1:8088`
5. 开发者工具需勾选"不校验合法域名"

### 7.6 生产部署（Nginx）

本项目当前只提供开发形态，仓库里**没有**现成的 Nginx 配置与 `prod` 配置档，按下面四步自己做：

```bash
# 1) 构建前端（产物在 frontend/dist）
cd frontend && npm run build

# 2) 打包后端（产物 backend/target/club-platform.jar）
cd ../backend && mvn -s C:\Maven\settings.xml clean package -DskipTests

# 3) 启动后端（后台常驻，8088 可改成想要的端口）
java -jar backend/target/club-platform.jar --server.port=8088
```

Nginx 要做两件事：把 `frontend/dist` 当静态根目录，把 `/api` 与 `/files` 反代到后端：

```nginx
server {
    listen       80;
    server_name  localhost;

    root  D:/path/to/frontend/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;   # Vue Router history 模式必需
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8088;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }

    location /files/ {                       # 上传文件（Spring 静态映射）
        proxy_pass http://127.0.0.1:8088;
    }
}
```

上线前还要改 `application.yml` 里的数据库密码与 `club.jwt.secret`，别把开发用的值带上生产。

### 7.7 跑自动化测试

项目自带 306 条接口用例，零第三方依赖。要点是**别打生产库**：另建 `club_platform_test`，
把后端起在 8090，导入夹具后一条命令跑完。

```powershell
# 1) 重置夹具（脚本自带护栏，Database 写成 club_platform 会直接拒绝执行）
powershell -NoProfile -ExecutionPolicy Bypass -File tests\reset-fixture.ps1

# 2) 跑全部 306 条
node tests/run.mjs

# 只看某一组 / 某一条
node tests/run.mjs signup
node tests/run.mjs --grep TC-CON-03
```

实测结果：306 条全部通过，耗时约 30~35 秒。用例明细与设计思路见
[docs/测试用例设计.md](./docs/测试用例设计.md)，跑测步骤与写用例的注意事项见
[开发文档.md](./开发文档.md) 第七节。

---

## 八、接口约定

### 统一响应体

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {},
  "timestamp": 1732086000000
}
```

- `code = 200` 成功，其余为业务错误码
- 错误码区间：`1xxx` 账号权限、`2xxx` 活动、`3xxx` 报名、`4xxx` 签到、`5xxx` 评价、`6xxx` 社团、`7xxx` 文件

### 分页约定

请求：`page`（从 1 开始）、`size`
响应：`{ records, total, current, size, pages }`

### 认证

请求头 `Authorization: Bearer <token>`，Token 有效期 7 天。

### 路径规范

`/api/{模块}/{资源}`，动作型接口 `/api/{模块}/{资源}/{id}/{action}`

完整接口文档见 [docs/接口文档.md](./docs/接口文档.md)。

---

## 九、开发里程碑

| 阶段 | 内容 | 状态 |
| --- | --- | --- |
| M0 | 环境验证、16 张表、种子数据 | ✅ 已完成 |
| M1 | 后端基础设施：统一响应、异常、JWT、RBAC、日志、文件上传 | ✅ 已完成 |
| M2 | 后端核心业务：用户权限、社团、活动、报名候补、签到、评价、公告、统计 | ✅ 已完成 |
| M3 | 后端联调：接口冒烟、并发压测、异常验证 | ✅ 已完成 |
| M4 | Web 端 31 个页面 | ✅ 已完成 |
| M5 | 小程序 13 个页面 | ✅ 已完成 |
| M6 | 端到端联调、部署、全流程走查、界面截图 | ✅ 已完成 |
| M7 | 系统设计文档、数据库设计文档、接口文档、测试报告 | ✅ 已完成 |
| M8 | 毕业论文 | ✅ 已完成 |

---

## 十、相关文档

| 文档 | 说明 |
| --- | --- |
| [项目方案.md](./项目方案.md) | 需求与设计总纲：76 个功能点、权限矩阵、状态机、数据库设计、页面规划 |
| [启动说明.md](./启动说明.md) | 从零拉起项目：环境、连库、一键启动、常见问题 |
| [开发文档.md](./开发文档.md) | 开发者手册：环境搭建、代码规范、模块详解、测试、常见问题 |
| [docs/接口文档.md](./docs/接口文档.md) | 全部 RESTful 接口说明与示例 |
| [docs/数据库设计说明书.md](./docs/数据库设计说明书.md) | E-R 图、表结构详表、索引说明 |
| [docs/测试用例设计.md](./docs/测试用例设计.md) | 306 条用例的设计方法、明细、缺陷清单与运行方式 |
| [docs/测试报告.md](./docs/测试报告.md) | 功能测试结论、并发压测结果、已知问题 |
| [docs/系统设计与实现.md](./docs/系统设计与实现.md) | 架构、模块、核心流程的实现说明 |
| `docs/images/` | 论文插图：E-R 图、状态机、流程图（界面截图含演示账号姓名/学号/学院，已由 `.gitignore` 排除） |

---

## 十一、说明

本项目为本科毕业设计作品，代码与文档均为原创实现，用于教学与答辩演示。

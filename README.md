# 宿舍报修系统（Baoxiu · DormCare）

基于 Spring Boot 3 + MyBatis-Plus + MySQL 的宿舍报修 / 维修工单平台。前后端一体：后端提供 REST API，前端为单页应用（原生 HTML + CSS + JS，零依赖）。支持**学生、维修员、管理员**三种角色，覆盖报修提交、抢单、开工完工、评价评分、返修、工单留言、数据看板与平台管理的完整业务闭环。

## 功能特性

### 账号与权限

- 注册（角色二选一：学生 / 维修员；维修员可同时登记擅长类别与补充说明）、登录、退出登录，基于数据库会话令牌（`user_session` 表）
- 管理员账号由系统预置：`admin / admin123`，注册接口不允许创建管理员
- 账号启用 / 禁用：被禁用的账号登录返回 403，已签发的令牌立即失效；管理员不能禁用自己
- 越权防护：非 ADMIN 角色访问 `/api/admin/**` 返回 403；工单详情、历史、留言、照片仅限报修学生本人、当前负责人或管理员查看
- 个人中心（`PUT /api/auth/profile`）：修改显示名；维修员可调整擅长类别与补充说明（实时影响评分榜筛选）
- 修改密码（`POST /api/auth/password`）：校验原密码、新旧不能相同，成功后该账号全部会话立即失效（需重新登录）

### 学生

- 提交报修：类别（水管 / 电路 / 空调 / 其他）+ **紧急程度（普通 / 紧急 / 特急）** + 宿舍号 + 联系电话（选填）+ 期望上门时间（选填）+ 故障描述，最多 6 张现场照片（前端实时预览，支持点击与拖拽）
- 查看本人报修列表（按状态分页签 + 关键字搜索）、工单详情（照片缩略图可点击放大、处理时间线、留言、评价）
- 取消本人待接单的工单；对已接单 / 维修中的工单催单提醒负责人
- 工单内**留言**：学生、负责维修员、管理员三方可在工单下沟通，对方收到站内通知
- 对已完成（DONE）的工单评价：1–5 星 + 评语，每个工单限评价一次
- **申请返修**：已完成且尚未评价的工单可申请返修（可填原因），工单回到维修中并通知原负责人；已评价的工单不可返修

### 维修员

- 待接池：按**紧急程度（特急 → 紧急 → 普通）** 排序展示，可分类别 / 关键字筛选；抢单并发仅一人成功，失败方不产生历史记录
- 对本人负责的工单开工、完工：填写处理说明（必填）+ 现场照片（选填，最多 4 张；前端会先上传照片再提交状态变更）
- 工单详情中可补传现场照片（已接单 / 维修中状态）、与学生 / 管理员留言沟通
- 查看本人任务列表（状态分页签）与维修员评分榜、个人评分统计（平均分、评价数、平均分、收到评价次数），在工作台编辑擅长类别
- 被抢单关联的学生催单、被评价、被改派、收到留言 / 返修申请时收到站内通知

### 管理员

- **数据看板**（`GET /api/admin/dashboard`）：工单总数 / 待处理 / 已完成 / 平均评分 / 平台用户 5 项 KPI、近 7 天每日新增柱状图、工单状态分布环形图、故障类别分布条、运营指标（平均处理时长、完成率、取消率、评价率）与维修员排行
- 工单管理：全部工单表格，前端支持关键字（单号 / 宿舍 / 描述 / 姓名）+ 状态 + 类别 + 优先级筛选、分页、**导出 CSV**（带 BOM，Excel 可直接打开）；可查看任何工单详情并留言；对已接单 / 维修中的工单**改派**负责人
- 账号管理：账号统计卡 + 按角色 / 状态 / 关键字筛选，启用 / 禁用账号

### 消息通知中心

- 顶部铃铛显示未读数（30 秒轮询 + 操作后即时刷新），点开抽屉查看通知列表（图标 + 内容 + 时间 + 未读圆点）
- 点击通知自动标记已读并打开对应工单详情；支持全部已读
- 全事件触发：抢单 / 开工 / 完工 / 改派通知学生；被评价 / 被催单 / 被改派 / 收到留言 / 被申请返修通知维修员；管理员留言通知学生与维修员

### 工单状态机与处理留痕

#### 分级调度

| 等级 | 处理方式 |
| --- | --- |
| 普通 | 进入待接池，维修员自由抢单 |
| 紧急 | 开放抢单 30 分钟，超时退出待接池并自动派单 |
| 特急 | 提交后立即通知管理员并自动派单，维修员有 5 分钟确认 |

维修员在工作台切换值班状态，并在个人资料登记擅长类别。系统从已启用、值班且技能匹配的维修员中，按在手工单数从少到多、平均评分从高到低选择。拒绝或确认超时后，系统尝试下一位，排除本单已尝试的人选。无人符合条件时，工单进入待人工调度并通知管理员。管理员可查看符合技能的人员、值班状态和任务量，手动指派或改派，抢单与指派接口都会校验技能。紧急及特急工单进入人工调度后，如果有匹配且尚未尝试的维修员上线，系统会重新尝试派单。

维修员可同时登记水管、电路、空调以及多项自定义技能。其他工单按具体技能匹配，管理员可在「维修技能」维护名称、别名和人员。学生可采用百炼图文分析给出的类别与技能建议，也可自行选择或填写具体需求。缺少明确技能的其他工单由管理员确认后进入相应的调度流程。

学生可参考 AI 建议升档。对爆管、大量漏水和明显危险描述，服务端会主动升级为特急。紧急工单显示确认接单后 4 小时的完工目标，特急工单显示确认后 30 分钟的到场目标，到场时间以维修员记录开工为准。通知在站内保存，页面每 5 秒查询一次调度消息。

Spring 启动时会补齐调度数据列。默认时限可通过 `REPAIR_DISPATCH_URGENT_SECONDS`、`REPAIR_DISPATCH_CONFIRM_SECONDS` 和 `REPAIR_DISPATCH_POLL_MS` 调整，默认分别为 1800 秒、300 秒和 5000 毫秒。已有未接紧急单首次进入调度时开启抢单时限，已有未接特急单进入自动派单。

```
OPEN（待接单） → ASSIGNED（已接单） → IN_PROGRESS（维修中） → DONE（已完成）
OPEN（待接单） → CANCELLED（已取消，仅学生本人在无人接单前）
DONE（已完成，未评价） → IN_PROGRESS（维修中，学生申请返修）
```

- 数据库 CHECK 约束保证状态取值合法，且「待接单 / 已取消时无负责人、其余状态必有负责人」
- 每次状态变更与催单（REMIND）、取消（CANCEL）、改派（REASSIGN）、返修（REOPEN）都写入 `order_event` 表，形成可追溯的工单历史

### 界面风格

- 暖白 + 森林绿校园主题：以 `#faf7ef` 暖白为底色、深绿色为主色，搭配米白卡片、柔和阴影与线性 SVG 图标
- 登录页与工作台使用校园宿舍实景图（`static/campus/*.webp`），水管 / 电路 / 空调 / 其他四类故障卡片各有对应场景配图
- 三端工作台：学生（工作台 / 我要报修 / 我的报修 / 维修员榜）、维修员（工作台 / 待接池 / 我的任务 / 维修员榜）、管理员（数据看板 / 工单管理 / 账号管理）
- 响应式布局：窄屏自动收起导航为抽屉，统计卡 / 图表 / 列表自适应列数
- 详情弹窗、确认弹窗、星级评价、图片灯箱、Toast 提示、骨架屏加载态；AI 报修助手结果在宽弹窗中按两列卡片展示

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.5.8（Java 17） |
| 持久层 | MyBatis-Plus 3.5.7 |
| 数据库 | MySQL 8.x |
| 接口文档 | springdoc-openapi 2.8.14（Swagger UI） |
| 参数校验 | Bean Validation（spring-boot-starter-validation） |
| 前端 | 原生 HTML + CSS + JS 单页应用（`static/index.html` + `app.css` + `app.js`），无任何构建与第三方依赖 |

## 环境要求

- JDK 17
- Maven 3.6+
- MySQL 8.x

## 快速开始

1. **建库**（表结构无需手动导入，应用启动时会自动执行 `src/main/resources/db/schema.sql`，已存在的库会自动补齐新增列与新表）：

   ```sql
   CREATE DATABASE dorm_repair_day02 DEFAULT CHARACTER SET utf8mb4;
   ```

2. **数据库账号**：本机默认使用 `dorm_repair / DormRepair@2026`（也可用环境变量 `DORM_DB_USER`、`DORM_DB_PASSWORD` 覆盖，或直接修改 `src/main/resources/application.yml`）。

3. **启动**（任选其一，命令行需将 `JAVA_HOME` 指向 JDK 17）：

   - **推荐：双击项目根目录的 `yjqd.cmd`**（自动检查 MySQL 服务、定位 JDK 17、启动项目并打开系统首页，可加 `--no-browser` 只启动不打开浏览器）。
   - IDE 中运行 `com.example.RepairApplication`。
   - 命令行执行：

     ```bash
     mvn spring-boot:run
     ```

4. **访问**：

   - 前端页面：<http://127.0.0.1:8080/>
   - Swagger 接口文档：<http://127.0.0.1:8080/swagger-ui.html>

5. **登录**：管理员使用预置账号 `admin / admin123`（登录页可点「一键填入」）；学生与维修员在页面注册后即可使用。

6. **演示维修员（可选）**：执行 `sql/demo-workers.sql` 可添加 4 个维修员账号，密码均为 `worker123`：
   - `worker02` 李师傅（电路、其他）
   - `worker03` 王师傅（空调、电路）
   - `worker04` 赵师傅（水管、其他）
   - `worker05` 陈师傅（水管、空调）

> 服务默认绑定 `127.0.0.1:8080`，仅本机可访问；如需局域网演示请修改 `application.yml` 中的 `server.address`。

## 接口清单

除注册与登录外，所有接口都需要请求头 `Authorization: <令牌>`。

### 账号认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/register` | 注册（STUDENT / WORKER），成功自动登录并返回令牌 |
| POST | `/api/auth/login` | 登录，返回令牌 |
| POST | `/api/auth/logout` | 退出登录，当前令牌失效 |
| GET | `/api/auth/me` | 当前登录用户信息 |
| PUT | `/api/auth/profile` | 修改显示名；维修员可更新擅长类别与补充说明 |
| POST | `/api/auth/password` | 修改密码（原密码校验，成功后全部旧令牌失效） |

### 学生报修

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/orders` | 提交报修（可选 `priority` / `contactPhone` / `expectTime`，不传 `priority` 默认 NORMAL，兼容旧请求格式） |
| GET | `/api/orders/mine` | 查看本人报修 |
| POST | `/api/orders/{id}/images` | 上传工单现场照片（image/*，≤5MB；报修学生本人或当前负责维修员，终态工单不可传） |
| GET | `/api/orders/{id}/images` | 查看工单照片列表 |
| POST | `/api/orders/{id}/cancel` | 取消本人未被接单的工单 |
| POST | `/api/orders/{id}/remind` | 催单：提醒当前负责人 |
| POST | `/api/orders/{id}/review` | 评价已完成工单（1–5 星 + 评语） |
| GET | `/api/orders/{id}/review` | 查看工单评价 |
| POST | `/api/orders/{id}/reopen` | 申请返修（仅报修学生本人、DONE 且未评价，可带 `note`） |
| POST | `/api/orders/{id}/comments` | 发表工单留言（学生本人 / 当前负责人 / 管理员） |
| GET | `/api/orders/{id}/comments` | 查看工单留言列表 |
| POST | `/api/repair-assistant` | AI 报修助手（`multipart/form-data`：`category`、`description`、可重复 `photos`，仅学生可用） |

### 维修员作业

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/orders/available` | 查看待接工单（按 特急 → 紧急 → 普通 排序） |
| GET | `/api/orders/tasks` | 查看本人任务 |
| POST | `/api/orders/{id}/claim` | 抢单 |
| POST | `/api/orders/{id}/start` | 开工 |
| POST | `/api/orders/{id}/finish` | 完工（需先上传照片：DONE 后接口不再接受上传） |
| GET | `/api/workers` | 维修员评分榜（有评价优先 → 平均分降序 → 同分评价数多者优先 → 编号升序，可按 `category` 筛选） |
| GET | `/api/workers/{id}/rating` | 单个维修员评分统计（含显示名、擅长类别、补充说明） |

### 工单通用

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/orders/{id}` | 工单详情（报修学生、当前负责人或管理员） |
| GET | `/api/orders/{id}/history` | 工单处理历史（报修学生、当前负责人或管理员） |

### 管理员（仅 ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/overview` | 平台数据概览 |
| GET | `/api/admin/dashboard` | 数据看板：近 7 天新增、状态分布、类别分布、维修员排行、平均处理时长 |
| GET | `/api/admin/orders` | 全部工单，可按 `status` / `category` / `keyword` 筛选（keyword 匹配单号、宿舍、描述、学生名、维修员名） |
| GET | `/api/admin/users` | 全部账号列表 |
| POST | `/api/admin/users/{id}/status` | 启用 / 禁用账号（不能禁用自己） |
| POST | `/api/admin/orders/{id}/reassign` | 指派或改派工单负责人，后端校验维修技能 |

### 消息通知

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/notifications` | 我的通知列表（id 降序，最多 50 条） |
| GET | `/api/notifications/unread-count` | 我的未读通知数 |
| POST | `/api/notifications/{id}/read` | 标记单条已读 |
| POST | `/api/notifications/read-all` | 全部标记已读 |

### 静态资源

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/uploads/{uuid}.{ext}` | 报修照片（无需令牌，UUID 文件名即访问凭据） |

## 数据库表

| 表 | 作用 |
| --- | --- |
| `work_order` | 工单主表：类别、紧急程度（`priority`）、宿舍、联系电话、期望上门时间、描述、状态、负责人；含类别 / 状态 CHECK 约束与学生、负责人索引 |
| `order_event` | 工单处理事件留痕：操作人、动作（CREATE / CLAIM / START / FINISH / REVIEW / REMIND / CANCEL / REASSIGN / REOPEN）、状态、说明、时间 |
| `order_comment` | 工单留言：工单、作者、作者角色、内容、时间（索引 `order_id, id`） |
| `order_review` | 工单评价：评分（1–5，CHECK 约束）+ 评语，一个工单唯一一条 |
| `order_image` | 工单现场照片记录：UUID 文件名、MIME、大小、上传人 |
| `notification` | 站内通知：接收人、类型、关联工单、内容、已读标记 |
| `worker_skill` | 维修员擅长类别（注册时多选 / 个人中心可改，用于评分榜筛选） |
| `app_user` | 账号：用户名唯一、角色 CHECK（STUDENT / WORKER / ADMIN）、启用开关 |
| `user_session` | 登录会话令牌 |

> 旧库升级：`schema.sql` 末尾包含幂等迁移（基于 `information_schema` 判断），启动时自动为 `work_order` 补充 `priority` / `contact_phone` / `expect_time` 列、为 `app_user` 补充 `skill_note` 列，创建 `order_comment` / `order_image` / `notification` / `worker_skill` 等新表，并补齐 `idx_order_status`、`idx_session_created` 索引。`sql/day02-init.sql` 是包含建库、账号授权与完整表结构的初始化脚本。

## 项目结构

```
demo1
├── pom.xml
├── README.md
├── yjqd.cmd                              # Windows 一键启动脚本（检查 MySQL、定位 JDK17、启动并打开首页）
├── sql/
│   ├── day02-init.sql                    # 完整建库与初始化脚本
│   └── demo-workers.sql                  # 演示维修员种子数据（worker02–worker05，可重复执行）
├── docs/design/wireframes/               # 设计线框图
├── 实验一-报修提交与查询-测试记录.md
├── 实验二-抢单与进度跟踪-测试记录.md
└── src/main
    ├── java/com/example
    │   ├── RepairApplication.java        # 启动类
    │   ├── config/OpenApiConfig.java     # Swagger 分组与令牌方案
    │   ├── config/WebConfig.java         # Actor 参数注入 + /uploads/** 静态资源映射
    │   ├── controller/                   # 接口层：Auth / Order / Worker / Admin / Notification / RepairAssistant
    │   ├── dto/                          # 请求与响应对象（含参数校验注解）：CreateOrderRequest、UpdateProfileRequest、PasswordRequest、AdminDashboard 等
    │   ├── entity/                       # 实体：WorkOrder / OrderComment / OrderEvent / OrderReview / OrderImage / AppUser / UserSession / Notification / WorkerSkill
    │   ├── exception/ApiErrors.java      # 统一业务异常、参数错误与兜底异常处理
    │   ├── mapper/                       # MyBatis-Plus Mapper（含评分聚合 SQL）
    │   ├── security/AuthService.java     # 注册 / 登录 / 令牌解析 / 角色校验 / 个人资料与密码（BCrypt + 会话过期）
    │   ├── security/ActorArgumentResolver.java # 自动注入当前登录身份（支持令牌与课堂凭据）
    │   └── service/                      # 业务层：OrderService / AdminService / ImageService / NotificationService / RepairAssistant
    └── resources
        ├── application.yml               # 端口、数据源、multipart 上限、schema 初始化、springdoc、AI 服务配置
        ├── db/schema.sql                 # 建表、预置管理员与幂等迁移（启动时自动执行）
        └── static
            ├── index.html                # 页面骨架 + SVG 图标库
            ├── app.css                   # 设计系统（暖白森林绿校园主题、组件样式、响应式）
            ├── app.js                    # 单页应用逻辑（状态管理、API 封装、各页面渲染）
            ├── repair-assistant.js       # 报修页 AI 报修助手交互（入口 + 宽弹窗结果）
            ├── repair-robot.svg          # AI 报修助手装饰图标
            └── campus/                   # 校园宿舍 / 水电 / 空调 / 其他场景配图（webp）
```

上传的照片保存在运行目录的 `uploads/`（可用 `app.upload-dir` 配置为绝对路径），已加入 `.gitignore`。

调用链：`Controller → Service → Mapper → MySQL`。

## 测试与验收记录

- [实验一-报修提交与查询-测试记录.md](实验一-报修提交与查询-测试记录.md)：接口实测、任务 6 验收（6/6 通过）、调用关系与思考题
- [实验二-抢单与进度跟踪-测试记录.md](实验二-抢单与进度跟踪-测试记录.md)：状态机、标准四步流程实测、异常 / 越权 / 并发验证（8/8 通过）、并发唯一胜者原理

## 本地增强与优化（合并后保留）

### AI 故障分析

学生在「我要报修」填写故障类别、故障描述并选好现场照片后，在右侧「AI 故障分析」卡片点击「AI 分析故障」即可获得固定模板的分析结果；照片只需在左侧上传一次（最多 6 张，AI 读取其中前 3 张 JPG / PNG），也可以直接提交报修。分析结果在宽弹窗中按两列展示，关闭后右栏仅保留一条「查看结果」入口，页面首页不会被撑长。

固定输出模板依次为：**1. 故障分析**、**2. 可能原因**、**3. 先做这几步简单排查**（优先考虑开关未开、遥控器模式不对、局部停水停电、阀门被关小、地漏表面遮挡、门锁低电量等小问题，仅给出无需工具、无需拆装的安全排查）、**4. 安全提醒 · 规避风险**、**5. 给维修员的提示**。危险等级分为可先简单排查（ROUTINE）、建议尽快报修（URGENT）和请勿自行处理（STOP）。

- 接口：`POST /api/repair-assistant`（`multipart/form-data`：`category`、`description`、可重复 `photos`），仅学生账号可用。
- 配置：启动时读取 `${user.home}/.dorm-repair/ai.properties`（可选），也可通过环境变量 `REPAIR_AI_API_KEY`、`REPAIR_AI_ENDPOINT`、`REPAIR_AI_MODEL`、`REPAIR_AI_DISABLE_THINKING` 配置；未配置或服务异常时不影响正常报修。
- 安全：描述中出现冒烟、焦味、火花、漏电、燃气泄漏等风险词会直接返回安全提示；照片仅用于当次分析，不落盘。

### 维修员榜排序与演示账号

- 评分榜排序规则：**有评价的维修员优先 → 平均分从高到低 → 同分时评价数多者优先 → 仍相同按账号编号升序**；学生提交评价后刷新榜单即可看到最新排名。
- `sql/demo-workers.sql` 提供 4 个演示维修员（`worker02` 李师傅、`worker03` 王师傅、`worker04` 赵师傅、`worker05` 陈师傅，密码均为 `worker123`），并预设各自擅长类别；与已有的 `work01`、演示维修员一起参与排序和类别筛选。

### 优化项

- **安全**：密码使用 BCrypt 加盐哈希，兼容旧版 `SHA-256(username:password)` 并在首次登录成功后自动升级；登录令牌默认 24 小时过期（`auth.session.ttl-hours`），过期自动清理；课堂凭据可通过 `demo.classroom.enabled` 关闭。
- **性能**：管理员概览与维修员评分榜改用数据库聚合 SQL，避免整表加载和逐人查询；`work_order.status`、`user_session.created_at` 增加索引（`schema.sql` 中幂等补齐）。
- **结构**：`ActorArgumentResolver` 统一注入当前登录身份（`Authorization: Bearer <token>` 优先，`X-Demo-Key` 兼容课堂验收）；参数类型错误统一返回 400 JSON。
- **工程化**：19 个单元测试（`mvn test`），`yjqd.cmd` 一键启动并自动打开首页。

> 旧版「元气维修站」线框图仍保存在 `docs/design/wireframes/`；当前界面采用暖白 + 森林绿校园主题，使用 `static/campus/` 下的宿舍实景图，并已接入 AI 报修助手与维修员评分榜排序。

## 说明

- 密码以 BCrypt 加盐哈希存储、会话令牌落库并带过期时间；课堂环境已兼容旧 SHA-256 哈希自动升级。
- 预置管理员口令写在 `schema.sql` 中（`admin / admin123` 的 BCrypt 哈希），部署前请自行修改。
- `/uploads/**` 为静态映射、不校验令牌，靠不可枚举的 UUID 文件名作为访问凭据；生产环境应改为经鉴权的下载接口。
- 待接池仅展示工单卡片上的关键信息（类别、紧急程度、宿舍、描述、期望时间、已等待时长）；维修员抢单成功后才能进入工单详情查看联系电话、现场照片并留言（详情 / 历史接口对未接单维修员返回 403）。

# 宿舍报修系统（Baoxiu）

基于 Spring Boot 3 + MyBatis-Plus + MySQL 的宿舍报修 / 维修工单平台。前后端一体：后端提供 REST API，前端为单页应用（原生 HTML + CSS + JS）。支持**学生、维修员、管理员**三种角色，覆盖报修提交、抢单、开工完工、评价评分、平台管理的完整业务闭环。

## 功能特性

### 账号与权限

- 注册（角色二选一：学生 / 维修员；维修员可同时登记擅长类别）、登录、退出登录，基于数据库会话令牌（`user_session` 表）
- 管理员账号由系统预置：`admin / admin123`，注册接口不允许创建管理员
- 账号启用 / 禁用：被禁用的账号登录返回 403，已签发的令牌立即失效；管理员不能禁用自己
- 越权防护：非 ADMIN 角色访问 `/api/admin/**` 返回 403；工单详情与历史仅限报修学生本人或当前负责人查看

### 学生

- 提交报修（类别：电路 / 水管 / 空调 / 其他），生成工单，可随单上传多张现场照片
- 查看本人报修列表、工单详情（含照片缩略图）与处理历史；工单结束前可补传照片
- 取消本人未被接单的工单；对已接单 / 维修中的工单催单提醒负责人
- 对已完成（DONE）的工单评价：1–5 星 + 评语，每个工单限评价一次

### 维修员

- 查看待接工单并**抢单**（并发抢单仅一人成功，失败方不产生历史记录）
- 对本人负责的工单开工、完工，并填写进度说明
- 查看本人任务列表、维修员评分榜与个人评分统计（平均分 + 评价数）
- 被抢单关联的学生催单、被管理员改派时收到站内通知

### 管理员

- 平台概览：工单总数、各状态数量（含已取消）、平均评分、账号总数、学生数、维修员数、评价数等 11 项指标
- 工单管理：查看全部工单，支持按状态 / 类别筛选；对已接单 / 维修中的工单**改派**负责人
- 账号管理：全部账号列表，启用 / 禁用账号

### 消息通知中心

- 顶部铃铛显示未读数（30 秒轮询 + 操作后即时刷新），点开浮层查看通知列表
- 支持单条标记已读与全部已读
- 全事件触发：抢单 / 开工 / 完工通知学生，被评价 / 被催单 / 被改派通知维修员（改派同时通知新旧负责人）

### 工单状态机与处理留痕

```
OPEN（待接单） → ASSIGNED（已接单） → IN_PROGRESS（维修中） → DONE（已完成）
OPEN（待接单） → CANCELLED（已取消，仅学生本人在无人接单前）
```

- 数据库 CHECK 约束保证状态取值合法，且「待接单 / 已取消时无负责人、其余状态必有负责人」
- 每次状态变更与催单（REMIND）、取消（CANCEL）、改派（REASSIGN）都写入 `order_event` 表，形成可追溯的工单历史

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.5.8（Java 17） |
| 持久层 | MyBatis-Plus 3.5.7 |
| 数据库 | MySQL 8.x |
| 接口文档 | springdoc-openapi 2.8.14（Swagger UI） |
| 参数校验 | Bean Validation（spring-boot-starter-validation） |
| 前端 | 原生 HTML + CSS + JS 单页应用（`src/main/resources/static/index.html`） |

## 环境要求

- JDK 17
- Maven 3.6+
- MySQL 8.x

## 快速开始

1. **建库**（表结构无需手动导入，应用启动时会自动执行 `src/main/resources/db/schema.sql`）：

   ```sql
   CREATE DATABASE dorm_repair_day02 DEFAULT CHARACTER SET utf8mb4;
   ```

2. **数据库账号**：默认 `root / 123456`，可用环境变量 `DORM_DB_USER`、`DORM_DB_PASSWORD` 覆盖，或直接修改 `src/main/resources/application.yml`。

3. **启动**（命令行需将 `JAVA_HOME` 指向 JDK 17）：

   ```bash
   mvn spring-boot:run
   ```

4. **访问**：

   - 前端页面：<http://127.0.0.1:8080/>
   - Swagger 接口文档：<http://127.0.0.1:8080/swagger-ui.html>

5. **登录**：管理员使用预置账号 `admin / admin123`；学生与维修员在页面注册后即可使用。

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

### 学生报修

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/orders` | 提交报修，生成工单 |
| GET | `/api/orders/mine` | 查看本人报修 |
| POST | `/api/orders/{id}/images` | 上传工单现场照片（image/*，≤5MB） |
| GET | `/api/orders/{id}/images` | 查看工单照片列表 |
| POST | `/api/orders/{id}/cancel` | 取消本人未被接单的工单 |
| POST | `/api/orders/{id}/remind` | 催单：提醒当前负责人 |
| POST | `/api/orders/{id}/review` | 评价已完成工单 |
| GET | `/api/orders/{id}/review` | 查看工单评价 |

### 维修员作业

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/orders/available` | 查看待接工单 |
| GET | `/api/orders/tasks` | 查看本人任务 |
| POST | `/api/orders/{id}/claim` | 抢单 |
| POST | `/api/orders/{id}/start` | 开工 |
| POST | `/api/orders/{id}/finish` | 完工 |
| GET | `/api/workers` | 维修员评分榜（按平均分降序） |
| GET | `/api/workers/{id}/rating` | 单个维修员评分统计 |

### 工单通用

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/orders/{id}` | 工单详情（报修学生或当前负责人） |
| GET | `/api/orders/{id}/history` | 工单处理历史（报修学生或当前负责人） |

### 管理员（仅 ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/admin/overview` | 平台数据概览 |
| GET | `/api/admin/orders` | 全部工单，可按 `status` / `category` 筛选 |
| GET | `/api/admin/users` | 全部账号列表 |
| POST | `/api/admin/users/{id}/status` | 启用 / 禁用账号（不能禁用自己） |
| POST | `/api/admin/orders/{id}/reassign` | 改派工单负责人（仅已接单 / 维修中） |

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
| `work_order` | 工单主表：类别、宿舍、描述、状态、负责人；含类别 / 状态 CHECK 约束与学生、负责人索引 |
| `order_event` | 工单处理事件留痕：操作人、动作（CREATE / CLAIM / START / FINISH / REVIEW / REMIND / CANCEL / REASSIGN）、状态、说明、时间 |
| `order_review` | 工单评价：评分（1–5，CHECK 约束）+ 评语，一个工单唯一一条 |
| `order_image` | 工单现场照片记录：UUID 文件名、MIME、大小、上传人 |
| `notification` | 站内通知：接收人、类型、关联工单、内容、已读标记 |
| `worker_skill` | 维修员擅长类别（注册时多选，用于评分榜筛选） |
| `app_user` | 账号：用户名唯一、角色 CHECK（STUDENT / WORKER / ADMIN）、启用开关 |
| `user_session` | 登录会话令牌 |

## 项目结构

```
demo1
├── pom.xml
├── README.md
├── 实验一-报修提交与查询-测试记录.md
├── 实验二-抢单与进度跟踪-测试记录.md
└── src/main
    ├── java/com/example
    │   ├── RepairApplication.java        # 启动类
    │   ├── config/OpenApiConfig.java     # Swagger 分组与令牌方案
    │   ├── config/WebConfig.java         # /uploads/** 静态资源映射
    │   ├── controller/                   # 接口层：Auth / Order / Worker / Admin / Notification
    │   ├── dto/                          # 请求与响应对象（含参数校验注解）
    │   ├── entity/                       # 实体：WorkOrder / OrderEvent / OrderReview / OrderImage / AppUser / UserSession / Notification
    │   ├── exception/ApiErrors.java      # 统一业务异常
    │   ├── mapper/                       # MyBatis-Plus Mapper
    │   ├── security/AuthService.java     # 注册 / 登录 / 令牌解析 / 角色校验
    │   └── service/                      # 业务层：OrderService / AdminService / ImageService / NotificationService
    └── resources
        ├── application.yml               # 端口、数据源、multipart 上限、schema 初始化、springdoc 配置
        ├── db/schema.sql                 # 建表与预置管理员（启动时自动执行）
        └── static/index.html             # 单页前端（学生 / 维修员 / 管理员三套视图 + 通知铃铛）
```

上传的照片保存在运行目录的 `uploads/`（可用 `app.upload-dir` 配置为绝对路径），已加入 `.gitignore`。

调用链：`Controller → Service → Mapper → MySQL`。

## 测试与验收记录

- [实验一-报修提交与查询-测试记录.md](实验一-报修提交与查询-测试记录.md)：接口实测、任务 6 验收（6/6 通过）、调用关系与思考题
- [实验二-抢单与进度跟踪-测试记录.md](实验二-抢单与进度跟踪-测试记录.md)：状态机、标准四步流程实测、异常 / 越权 / 并发验证（8/8 通过）、并发唯一胜者原理

## 说明

- 密码以 SHA-256 摘要存储、会话令牌落库，属教学演示实现；生产环境请改用 BCrypt 加盐哈希与更完善的会话方案。
- 预置管理员口令写在 `schema.sql` 中，部署前请自行修改。
- `/uploads/**` 为静态映射、不校验令牌，靠不可枚举的 UUID 文件名作为访问凭据；生产环境应改为经鉴权的下载接口。

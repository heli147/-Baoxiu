# 宿舍报修与工单调度系统（DormCare）

面向学生、维修员和管理员的 JavaWeb 应用。学生提交宿舍故障，系统按紧急程度和维修技能分流，维修员处理后由学生评价。工单历史保留派单、确认、开工、完工、返修等关键事件。

项目使用 Java 17、Spring Boot 3.5.8、MyBatis-Plus 3.5.7 和 MySQL 8。前端使用原生 HTML、CSS 和 JavaScript，由 Spring Boot 提供页面和静态文件，无需安装 Node.js。接口文档使用 springdoc-openapi 2.8.14。

## 快速启动

1. 安装 JDK 17、Maven 和 MySQL 8，将 `JAVA_HOME` 指向 JDK 17。在项目根目录用 MySQL 管理员执行 [建库脚本](sql/day02-init.sql)。下面的重定向命令可在 Windows 命令提示符（CMD）中直接运行。

   ```cmd
   mysql -u root -p --default-character-set=utf8mb4 < sql/day02-init.sql
   ```

   脚本创建 `dorm_repair_day02` 数据库并授权本地演示账号。用已有数据库账号时，可建同名库并通过 `DORM_DB_USER`、`DORM_DB_PASSWORD` 覆盖账号配置。数据库地址可通过 `SPRING_DATASOURCE_URL` 覆盖。应用启动会执行 [当前建表与迁移脚本](src/main/resources/db/schema.sql)，补齐已有库缺少的字段和表。

2. 在项目根目录启动服务。

   ```bash
   mvn spring-boot:run
   ```

   也可在 IDE 运行 `com.example.RepairApplication`。Windows 一键脚本 [yjqd.cmd](yjqd.cmd) 使用本机的 `MySQL80` 服务、用户目录下的 `ms-17.*` JDK 和脚本内设置的 Maven 路径。路径不同的电脑可直接用 Maven 命令启动。已有应用占用 8080 时，先停止旧实例再启动新版。

3. 打开 [系统首页](http://127.0.0.1:8080/) 或 [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html)。服务默认监听本机 `127.0.0.1:8080`。

4. 学生和维修员在页面注册。管理员使用本地预置演示账号 `admin / admin123`，登录后可在个人中心修改密码。可选的 [维修员演示脚本](sql/demo-workers.sql) 会创建 `worker02` 至 `worker05`，密码均为 `worker123`。演示自动派单前需要登录维修员账号并开启值班。演示开锁等具体技能时，请在个人中心或管理员的「维修技能」页面登记对应标签。

需要以 JAR 启动时，先运行 `mvn clean package`，再运行 `java -jar target/demo1-1.0.0.jar`。报修附件默认保存在应用运行目录下的 `uploads/`，可通过 `app.upload-dir` 调整。

## 三端功能

| 角色 | 主要操作 |
| --- | --- |
| 学生 | 发起报修，选择故障类别、紧急程度和技能，填写宿舍与故障描述。可选填联系电话、期望上门时间，在提交页面添加最多 6 张照片。可查看处理进度、留言、取消待接工单或催单，完工后可评价，未评价时可申请返修。 |
| 维修员 | 在注册页或个人中心登记擅长类别和技能标签，工作台可切换值班。待接池可按类别和关键词筛选，收到派单后可确认或填写原因拒绝。可对本人任务开工、完工、留言和上传现场照片。 |
| 管理员 | 在工单管理中筛选、指派、改派、调整待确认工单的等级或确认「其他」工单所需技能。可导出 CSV，启用或禁用账号，并在「维修技能」维护技能、别名和对应人员。数据看板展示新增趋势、状态分布和维修员排行。「调度中心」可查看自动重试与待确认派单、暂停或恢复单个工单，并调整各等级的调度时限。 |

三端可通过站内通知查看相关进展并跳转到工单。学生与维修员可以查阅评分榜，按有无评价、平均分、评价次数和账号编号排序。

### 工单分级与派单

| 等级 | 默认抢单窗口 | 自动派单确认时限 | 无人可派时重试间隔 |
| --- | --- | --- | --- |
| 普通 `NORMAL` | 2 小时 | 10 分钟 | 10 分钟 |
| 紧急 `URGENT` | 30 分钟 | 5 分钟 | 5 分钟 |
| 特急 `CRITICAL` | 提交即自动派单 | 2 分钟 | 1 分钟 |

自动派单筛选已启用、值班且技能匹配的维修员。综合分由在手工单数（35%）、学生评价（25%）、历史派单确认速度（20%）、历史服务目标达标率（15%）和距上一次派单的时间（5%）组成。同分时按账号编号升序。缺少评价、响应或达标记录时，对应项使用该项满分的 60%。服务目标按紧急单接单后 4 小时完工、特急单接单后 30 分钟到场计算，到场以开工记录为准。

维修员拒绝或确认超时后，系统尝试下一位。冷却时长取确认时限与两倍重试间隔中的较大值。冷却结束后可以再次匹配。暂无合适人员时，系统记录下一次重试时间。

### 管理员分级提醒

| 工单 | 触发条件 | 管理员通知栏 |
| --- | --- | --- |
| 普通 | 抢单到期仍无人接单，或派单确认超时 | 「普通单超时提醒」使用时钟图标和浅黄色未读底色。按时抢单不会触发超时提醒。 |
| 紧急 | 进入待接池时立即提醒，抢单超时和派单确认超时分别再提醒 | 「紧急单重点提醒」使用红色未读标记和加粗文字，轮询收到新消息时显示红色提示。 |
| 特急 | 提交时立即通知，默认 5 分钟未确认时提醒、10 分钟未确认时升级告警，接单后 30 分钟仍未开工时提醒到场超时 | 打开通知或工单历史核对各阶段记录。 |

普通和紧急单的超时通知会说明已发出新派单、等待自动重试或暂停后需人工协调。无人可派时，超时与重试合并为一条管理员通知。连续空轮询只更新下一次匹配时间，新的派单再次超时会产生新提醒。管理员点击右上角铃铛可查看记录，点击消息会标为已读并打开工单。管理员专用类型为 `NORMAL_TIMEOUT` 和 `URGENT_FOCUS`，学生和维修员按各自角色接收进度通知。

管理员可手动指派或改派技能匹配的维修员，也可立即匹配、暂停、恢复或调整待响应工单的等级。暂停会收回尚未确认的派单，管理员仍可手动指派。抢单、派单和人工操作通过事务与状态校验防止同一工单同时交给两人。

管理员在「调度中心 → 调度设置」保存的时限会在新一轮抢单、派单或重试时生效，且优先于环境变量中的初始值。首次运行可用下列环境变量配置默认值。

| 配置范围 | 变量 | 单位 |
| --- | --- | --- |
| 抢单窗口 | `REPAIR_DISPATCH_NORMAL_SECONDS`、`REPAIR_DISPATCH_URGENT_SECONDS` | 秒 |
| 派单确认时限 | `REPAIR_DISPATCH_NORMAL_CONFIRM_SECONDS`、`REPAIR_DISPATCH_URGENT_CONFIRM_SECONDS`、`REPAIR_DISPATCH_CRITICAL_CONFIRM_SECONDS` | 秒 |
| 重试间隔 | `REPAIR_DISPATCH_NORMAL_RETRY_SECONDS`、`REPAIR_DISPATCH_URGENT_RETRY_SECONDS`、`REPAIR_DISPATCH_CRITICAL_RETRY_SECONDS` | 秒 |
| 特急响应和到场告警 | `REPAIR_DISPATCH_CRITICAL_WARN_SECONDS`、`REPAIR_DISPATCH_CRITICAL_ESCALATE_SECONDS`、`REPAIR_DISPATCH_CRITICAL_ARRIVAL_SECONDS` | 秒 |
| 服务端检查间隔 | `REPAIR_DISPATCH_POLL_MS`，默认 5000 | 毫秒 |
| 学生端校内应急电话 | `REPAIR_DISPATCH_EMERGENCY_PHONE`，填写学校提供的号码 | 文本 |

### 技能匹配

水管、电路和空调按类别匹配。「其他」按**具体技能**匹配，例如「锁具维修」可通过别名归入「开锁」。学生可在目录中选择技能，也可填写具体需求。系统结合目录和别名解析，无法确定时等待管理员确认所需技能，确认后按当前优先级进入调度。维修员可以同时登记多个类别和多个自定义标签。

验证时可准备两个维修员，一个登记「开锁」，另一个只登记「换纱窗」。学生提交普通开锁工单后，开锁维修员可在待接池领取。管理员打开指派弹窗时，可用同一工单核对候选人是否只包含匹配人员。

### 状态与历史

```text
OPEN（待接） → ASSIGNED（已分配） → IN_PROGRESS（维修中） → DONE（已完成）
OPEN（待接） → CANCELLED（学生取消）
DONE（已完成且尚未评价） → IN_PROGRESS（学生申请返修）
```

`ASSIGNED` 叠加 `OFFERED` 表示派单待确认，维修员确认后才能开工。`OPEN` 叠加 `RETRY`、`MANUAL`、`PAUSED` 分别表示自动重试、待确认维修技能、已暂停自动调度。状态更新和关键业务事件一起写入事务，可在工单时间线查询。

## AI 报修助手

学生在「我要报修」填写故障描述后，点击「分析并生成草稿」。可以只分析文字，也可以结合现场照片。提交报修表单最多可添加 6 张附件，AI 只读取其中前 3 张符合要求的 JPG 或 PNG，每张不超过 5 MB。

AI 给出故障摘要、可能原因、安全提醒、专业维修建议以及类别和技能建议。普通风险结果可展示最多 3 项预设的安全自检，紧急和特急风险结果隐藏自检。学生可核对并采纳建议，确认后自行提交表单。对爆管、大量漏水等明确危险描述，提交时由后端规则提升至特急。AI 未配置或调用失败时，仍可按常规流程报修。发起分析时，选中的照片会发往配置的模型服务，应用只在正式上传工单附件时保存图片。

在 Windows 用户目录的 `.dorm-repair/ai.properties` 中配置模型。以下以本项目联调使用的百炼视觉模型名为例，接口地址和密钥请填写自己的值。

```properties
repair.ai.endpoint=<兼容 OpenAI Chat Completions 的完整 HTTPS 地址>
repair.ai.model=qwen3-vl-plus
repair.ai.api-key=<模型服务密钥>
repair.ai.disable-thinking=true
```

也可通过 `REPAIR_AI_ENDPOINT`、`REPAIR_AI_MODEL`、`REPAIR_AI_API_KEY`、`REPAIR_AI_DISABLE_THINKING` 环境变量配置。照片分析需要所选模型支持图片输入。密钥保存在本机配置或环境变量中。

## 常用接口

从登录接口取得令牌后，使用 `Authorization: Bearer <token>`。完整参数和响应结构可在 Swagger UI 中查看。

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| POST | `/api/auth/register`、`/api/auth/login`、`/api/auth/logout` | 注册、登录和退出 |
| GET | `/api/auth/me` | 当前登录用户 |
| PUT | `/api/auth/profile` | 修改显示名与维修技能，自定义标签通过 `skillNote` 传入 |
| POST | `/api/auth/password` | 修改密码，成功后重新登录 |
| POST | `/api/orders` | 提交报修，`OTHER` 类别可传 `skillId` 或 `skillRequest` |
| GET | `/api/orders/mine`、`/api/orders/{id}`、`/api/orders/{id}/history` | 本人报修、工单详情与处理历史 |
| POST | `/api/orders/{id}/cancel`、`/api/orders/{id}/remind`、`/api/orders/{id}/reopen` | 取消、催单和返修 |
| GET / POST | `/api/orders/{id}/images`、`/api/orders/{id}/comments`、`/api/orders/{id}/review` | 照片、留言和评价 |
| POST | `/api/repair-assistant` | 学生上传 `category`、`description` 和可重复的 `photos`，请求格式为 `multipart/form-data` |
| GET | `/api/repair-skills`、`/api/workers/me/skills` | 查询具体技能目录与本人技能 |
| GET | `/api/orders/available`、`/api/orders/tasks` | 维修员待接池与本人任务 |
| GET / PUT | `/api/workers/me/duty` | 查询、切换值班状态，更新时传 `onDuty` |
| POST | `/api/orders/{id}/claim`、`/api/orders/{id}/start`、`/api/orders/{id}/finish` | 抢单、开工和完工 |
| POST | `/api/orders/{id}/dispatch-response` | 确认或拒绝派单，传 `accept` 和当前派单的 `offerDueAt`，拒绝时填写 `reason` |
| GET | `/api/workers`、`/api/workers/{id}/rating` | 维修员评分榜与个人评分 |
| GET | `/api/admin/overview`、`/api/admin/dashboard`、`/api/admin/orders`、`/api/admin/users` | 管理员概览、看板、工单和账号列表 |
| POST | `/api/admin/users/{id}/status` | 启用或禁用账号 |
| GET | `/api/dispatch/guidance` | 校内应急电话与特急到场时限 |
| GET / PUT | `/api/admin/dispatch/settings` | 查询或保存管理员调度时限 |
| POST | `/api/admin/dispatch/orders/{id}/control` | 立即匹配、暂停或恢复，传 `command`（`RETRY`、`PAUSE`、`RESUME`） |
| GET | `/api/admin/dispatch/workers?orderId={id}` | 查询工单的候选维修员 |
| POST | `/api/admin/orders/{id}/reassign` | 指派或改派负责人，传 `workerId` |
| PUT | `/api/admin/orders/{id}/priority` | 调整尚未确认接单的工单等级，变更时填写 `reason` |
| PUT | `/api/admin/orders/{id}/skill` | 确认「其他」工单需要的技能，传 `skillId` |
| GET / POST | `/api/admin/repair-skills` | 查看或新增技能，新增时传 `name` 和可选的 `aliases` |
| PUT | `/api/admin/repair-skills/{id}` | 修改技能名称和别名 |
| PUT | `/api/admin/repair-skills/{id}/workers/{workerId}` | 更新技能与维修员的关系，传 `member` |
| GET | `/api/notifications`、`/api/notifications/unread-count` | 通知列表与未读数量 |
| POST | `/api/notifications/{id}/read`、`/api/notifications/read-all` | 标记一条或全部通知为已读 |

工单详情、历史、留言、照片列表和评价只对报修学生、当前负责人和管理员开放。图片文件由 `/uploads/**` 静态映射提供，持有文件链接即可打开。公开部署前应为文件下载加鉴权、替换默认演示口令，并关闭 `demo.classroom.enabled`。账号密码以 BCrypt 哈希保存，旧版密码记录在成功登录后自动升级。

## 项目结构与数据表

| 路径 | 用途 |
| --- | --- |
| [application.yml](src/main/resources/application.yml) | 数据源、端口、上传、OpenAPI 和 AI 的配置 |
| [controller](src/main/java/com/example/controller/) | REST API 和参数入口 |
| [service](src/main/java/com/example/service/) | 工单、调度、技能匹配、AI 分析、通知等业务逻辑 |
| [mapper](src/main/java/com/example/mapper/) | 数据访问与条件更新 |
| [schema.sql](src/main/resources/db/schema.sql) | 应用启动时执行的建表和迁移 |
| [static](src/main/resources/static/) | 三端页面、AI 分析和技能管理交互 |
| [src/test](src/test/) | 认证与工单服务单元测试 |

`work_order` 保存工单状态、紧急程度、技能和调度时间。`dispatch_policy` 保存管理员设置的调度时限。工单历史、留言、评价、图片和通知分别保存在 `order_event`、`order_comment`、`order_review`、`order_image`、`notification`。账号与会话使用 `app_user` 和 `user_session`。基本维修类别登记在 `worker_skill`，具体技能、名称及别名、人员与技能关系分别保存在 `repair_skill`、`repair_skill_term`、`worker_repair_skill`。

## 测试与验收

运行 `mvn test` 可执行认证服务和工单服务的 19 项单元测试。课程实验记录见 [报修提交与查询](实验一-接口测试记录与思考.md) 和 [抢单与进度跟踪](实验二-接口测试记录与思考.md)。

新版曾在隔离的 MySQL 和浏览器环境中验证并发抢单、技能不匹配拦截、别名归并、超时派单、值班重试和旧技能数据迁移。百炼联调验证了门锁描述匹配「开锁」以及空调图文分析返回维修建议。演示超时行为时，可在独立测试库中临时缩短等待时间，便于在一次演示中看完整个调度流程。


在独立 MySQL 8 和 Chromium 中复测分级提醒时，普通和紧急抢单窗口均设为 4 秒，确认时限为 15 秒，重试间隔为 2 秒，后端每 400 毫秒检查一次。普通单及时领取时无超时提醒。两类工单均经历一次抢单超时、一次确认超时后，管理员分别收到 2 条普通提醒和 3 条紧急提醒。无人值班时，连续重试 5 秒未增加重复提醒。

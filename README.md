# 宿舍报修与工单调度系统（demo1）项目文档

> 当前版本：**实验二　抢单与进度跟踪**（在实验一「报修提交与查询」基础上继续开发）
> 技术栈：Spring Boot 3.5.8 + Spring MVC + MyBatis-Plus 3.5.7 + MySQL 8.0 + springdoc-openapi（Swagger UI）
> 配套文档：
> - [`实验二-接口测试记录与思考.md`](实验二-接口测试记录与思考.md)（完整四步历史、反例/越权/并发测试记录与思考题）
> - [`实验一-接口测试记录与思考.md`](实验一-接口测试记录与思考.md)（实验一原始测试记录，归档参考）
> - 状态流程图：[`docs/状态流程图.png`](docs/状态流程图.png)（矢量源文件 [`docs/状态流程图.svg`](docs/状态流程图.svg)）
> - 数据库脚本：[`sql/day02-init.sql`](sql/day02-init.sql)（建库 + 授权 + 两张表）

---

## 快速开始（跑通实验二）

> **一键启动**：直接双击项目根目录的 `yjqd.cmd`（自动检查 MySQL、切换到 JDK 17、启动整个项目并打开系统首页 `http://127.0.0.1:8080/`），等待浏览器自动弹出即可。也可以按下面步骤手动启动。

1. 确认 MySQL 服务 `MySQL80` 正在运行（本机 `127.0.0.1:3306`）。
2. 确认数据库 `dorm_repair_day02` 已存在且 `dorm_repair` 账号已获授权（本机已建好；换电脑见 5.1 的 SQL）。
3. 用 IDEA 打开 `D:\Demo1\demo1`，项目 SDK 选 **JDK 17**（`ms-17`），运行 `com.example.RepairApplication` 的 `main` 方法。
4. 控制台出现 `Started RepairApplication in ... seconds` 即启动成功（监听 `127.0.0.1:8080`）。
5. 打开浏览器访问：**http://127.0.0.1:8080/swagger-ui/index.html**
6. 点右上角 **Authorize** → Value 填 `student-101` → 点弹窗内 **Authorize** → 点 **Close**（切换身份时先点 **Logout** 再重新 Authorize）。
7. 按第六章“浏览器 Swagger 操作指南”依次调用接口（提交 → 待接池 → 抢单 → 开工 → 完工 → 历史），即可完成实验二验收。
8. 回到 IDEA 的数据库工具窗口，展开 `dorm_repair_day02` → 表 `work_order` / `order_event`，按 **Ctrl+F5** 刷新即可看到数据。

---

## 元气维修站与 AI 故障分析

项目首页提供登录、注册、学生报修、维修员工作台和管理员工作台。学生在「新建报修」填写故障描述后，可以选传最多 3 张 JPG 或 PNG 照片（每张不超过 5 MB），再点「开始分析」。分析会给出初步判断、适用的安全自检和建议维修员现场检查的部位。照片只用于当次分析，提交报修仍使用原有工单接口。

后端通过 HTTPS 调用兼容 OpenAI Chat Completions 的图文模型，请使用支持图片输入和 JSON 输出的模型。启动时会自动读取当前用户目录下的 `.dorm-repair/ai.properties`。本机已配置阿里云百炼北京地域的 `qwen3-vl-plus`，重启项目后生效。

在另一台电脑配置百炼时，可在该本机文件中填写下列属性。密钥无需写入项目目录。

```properties
repair.ai.endpoint=https://<业务空间专属域名>/compatible-mode/v1/chat/completions
repair.ai.model=qwen3-vl-plus
repair.ai.api-key=<百炼 API Key>
repair.ai.disable-thinking=true
```

没有本机配置文件时，也可在同一个 PowerShell 窗口配置环境变量并启动项目，或在 IDEA 运行配置中设置这些变量。例如使用 OpenAI 时，可设置下面三项。

```powershell
$env:REPAIR_AI_API_KEY = '<你的模型服务 API Key>'
$env:REPAIR_AI_ENDPOINT = 'https://api.openai.com/v1/chat/completions'
$env:REPAIR_AI_MODEL = 'gpt-4.1-mini'
.\yjqd.cmd
```

密钥由 Spring Boot 读取。更换供应商时，将地址改为其完整的 Chat Completions 接口，模型改为该供应商的视觉模型标识。AI 接口仅接受学生账号的登录令牌。未配置密钥或分析服务异常时，学生可直接提交工单。照片和故障描述仅在主动点击分析时发送给配置的 AI 服务。

接口为 `POST /api/repair-assistant`，请求使用 `multipart/form-data`，字段为 `category`、`description` 和可重复的 `photos`。

---

## 一、项目简介与接口清单

学生提交报修后生成工单（状态 `OPEN`）；维修员查看待接单工单并抢单（`OPEN → ASSIGNED`，同时记录负责人）；抢单成功的维修员负责开工（`ASSIGNED → IN_PROGRESS`）和完工（`IN_PROGRESS → DONE`）；学生和当前负责人可以查看工单的完整处理历史。两名维修员同时抢同一张工单时，系统保证只有唯一负责人。

| 方法 | 路径 | 允许身份 | 参数 | 成功响应 |
| --- | --- | --- | --- | --- |
| POST | `/api/orders` | 学生 | 请求头 `X-Demo-Key`；JSON 请求体 `{category, room, description}` | **201**，新建工单（`status=OPEN`，`workerId=null`） |
| GET | `/api/orders/mine` | 学生 | 请求头 `X-Demo-Key` | **200**，本人报修数组（按 id 降序） |
| GET | `/api/orders/available` | 维修员 | 请求头 `X-Demo-Key` | **200**，待接单数组（仅 `status=OPEN`，按 id 升序） |
| GET | `/api/orders/tasks` | 维修员 | 请求头 `X-Demo-Key` | **200**，本人任务数组（`worker_id=当前编号`，按 id 降序） |
| POST | `/api/orders/{id}/claim` | 维修员 | 请求头 `X-Demo-Key`、路径参数 `id` | **200**，已分配工单（`status=ASSIGNED`，`workerId=当前编号`） |
| POST | `/api/orders/{id}/start` | 当前负责人 | 请求头、路径 `id`、JSON `{ "note": "..." }`（必填，≤200 字符） | **200**，维修中工单（`status=IN_PROGRESS`） |
| POST | `/api/orders/{id}/finish` | 当前负责人 | 请求头、路径 `id`、JSON `{ "note": "..." }`（必填，≤200 字符） | **200**，已完成工单（`status=DONE`） |
| GET | `/api/orders/{id}/history` | 报修学生本人或当前负责人 | 请求头、路径 `id` | **200**，历史事件数组（按事件 id 升序；字段 id、actorId、action、status、note、createdAt） |

> 历史接口返回的 JSON 中不包含 `orderId`（实体属性已加 `@JsonIgnore`，仅数据库保存/查询用）。

### 身份与权限（课堂凭据表）

| 请求头 `X-Demo-Key` 的值 | 用户编号 | 角色 |
| --- | --- | --- |
| `student-101` | 101 | STUDENT（学生） |
| `student-102` | 102 | STUDENT（学生） |
| `worker-201` | 201 | WORKER（维修员） |
| `worker-202` | 202 | WORKER（维修员） |

> 凭据必须**完全一致**（全小写、中间一个短横线，不能带 `**`、空格或中文标点），否则返回 **401**「请输入有效的课堂凭据」。

### 状态机

![实验二状态流程图](docs/状态流程图.png)

```text
新工单 ──学生提交(CREATE)──▶ OPEN 待接单
OPEN 待接单 ──维修员抢单(CLAIM)──▶ ASSIGNED 已接单（worker_id=负责人）
ASSIGNED 已接单 ──当前负责人开工(START)──▶ IN_PROGRESS 维修中
IN_PROGRESS 维修中 ──当前负责人完工(FINISH)──▶ DONE 已完成
```

- `ASSIGNED` 工单**不能直接完工**（必须先开工，否则 409「工单状态已变化」）。
- 学生**不能抢单**、不能查看待接池（403「当前角色无此操作权限」）。
- 非当前负责人不能开工/完工（403「只能更新本人负责的工单」）。
- 每次成功流转都会在同一个 `@Transactional` 事务里：更新 `work_order` 当前状态 + 向 `order_event` 追加一条历史；失败操作不会追加历史。

---

## 二、技术栈与环境要求

| 组件 | 版本 / 要求 | 说明 |
| --- | --- | --- |
| JDK | **17**（本机：Microsoft OpenJDK 17.0.21.1，路径 `C:\Users\27732\.jdks\ms-17.0.21.1`） | Spring Boot 3.x 最低要求 JDK 17 |
| Maven | 3.6.3 及以上（本机 `D:\maven\apache-maven-3.6.3`） | 依赖管理与启动 |
| Spring Boot | 3.5.8 | `spring-boot-starter-parent` |
| Spring Web（Spring MVC） | 随 Spring Boot | 内置 Tomcat 10.1.x，端口 8080 |
| Bean Validation | 随 Spring Boot | `@Valid` 校验 `CreateOrderRequest`、`ProgressRequest` |
| MyBatis-Plus | 3.5.7 | `BaseMapper`、`QueryWrapper`、`UpdateWrapper` |
| springdoc-openapi | 2.8.14 | Swagger UI 与 `/v3/api-docs` |
| MySQL | 8.0.16 及以上（本机 8.0.43/8.0.44） | 数据库 `dorm_repair_day02`，端口 3306 |

> ⚠️ **本机注意**：系统默认 `JAVA_HOME` 是 JDK 8，直接在终端敲 `mvn` 会用 JDK 8 构建并报错。IDEA 里运行没问题（项目 SDK 已配成 `ms-17`）；在终端运行请先按 6.3 切换 JDK 17。

---

## 三、数据库设计（`dorm_repair_day02`）

| 表 | 作用 | 关键字段 |
| --- | --- | --- |
| `work_order` | 工单主表，保存**当前**状态与负责人 | `id`、`student_id`、`category`、`room`、`description`、`status`（OPEN/ASSIGNED/IN_PROGRESS/DONE）、`worker_id`、`created_at`、`updated_at` |
| `order_event` | 工单历史事件表，一条工单对应多条事件（一对多） | `id`（自增事件编号）、`order_id`（外键→`work_order.id`）、`actor_id`、`action`（CREATE/CLAIM/START/FINISH）、`status`（操作后的状态）、`note`、`created_at` |

`order_event` 完整建表语句（与 `src/main/resources/db/schema.sql` 末尾一致）：

```sql
CREATE TABLE IF NOT EXISTS order_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action VARCHAR(12) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    note VARCHAR(200),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_event_order (order_id, id),
    CONSTRAINT fk_event_order FOREIGN KEY (order_id) REFERENCES work_order(id)
) ENGINE=InnoDB;
```

> 表**不用手动创建**：应用启动时 `spring.sql.init.mode: always` 会自动执行 `classpath:db/schema.sql`（`CREATE TABLE IF NOT EXISTS`，不会删除已有数据）。`sql/day02-init.sql` 是用于提交/换电脑手工初始化的完整脚本。

---

## 四、项目结构

```text
demo1/
├── pom.xml                                  Maven 配置（Spring Boot 3.5.8、MyBatis-Plus、springdoc、MySQL 驱动）
├── yjqd.cmd                             一键启动脚本（检查 MySQL/JDK17/Maven -> 启动整个项目 -> 自动打开系统首页）
├── README.md                                本文件（项目文档：启动、浏览器操作、数据库查看、排错）
├── 实验二-接口测试记录与思考.md              实验二测试记录、状态图说明、思考题解答
├── 实验一-接口测试记录与思考.md              实验一归档测试记录
├── sql/
│   └── day02-init.sql                       实验二数据库初始化脚本（建库、授权、work_order、order_event）
├── docs/
│   ├── 状态流程图.png / 状态流程图.svg        实验二状态流程图（提交用）
│   ├── api-test-day02.py                    实验二自动验收脚本（完整流程+反例+3 轮并发）
│   ├── day02-test-raw.json                  上述脚本输出的完整请求/响应/断言原始记录
│   └── screenshots/                         实测截图（day02-swagger.png、实验一 01～05）
└── src/main/
    ├── java/com/example/
    │   ├── RepairApplication.java           启动类（@SpringBootApplication）
    │   ├── config/OpenApiConfig.java        Swagger 文档信息与 classroom 授权方案（X-Demo-Key）
    │   ├── controller/OrderController.java  REST 控制器：8 个接口（/api/orders/**）
    │   ├── service/OrderService.java        业务层：create / mine / available / tasks / claim / progress / history
    │   ├── mapper/OrderMapper.java          工单 Mapper（BaseMapper<WorkOrder>）
    │   ├── mapper/OrderEventMapper.java     历史事件 Mapper（BaseMapper<OrderEvent>）
    │   ├── entity/WorkOrder.java            工单实体（work_order）
    │   ├── entity/OrderEvent.java           历史事件实体（order_event，orderId 带 @JsonIgnore）
    │   ├── dto/CreateOrderRequest.java      提交报修请求体（record + 校验）
    │   ├── dto/ProgressRequest.java         开工/完工请求体（record：@NotBlank @Size(max=200) note）
    │   ├── security/DemoIdentity.java       身份映射（4 个凭据：student-101/102、worker-201/202）
    │   └── exception/ApiErrors.java         统一异常处理（400/401/403/404/409 的 JSON 响应）
    └── resources/
        ├── application.yml                  端口、数据源（dorm_repair_day02）、SQL 初始化、MyBatis-Plus、springdoc
        └── db/schema.sql                    建表脚本（work_order + order_event）
```

### 代码调用关系

```text
浏览器 / Swagger UI / PowerShell
   │  HTTP + 请求头 X-Demo-Key
   ▼
OrderController（controller）
   │  ① DemoIdentity.resolve(key) 识别身份；无效凭据 → 401
   │  ② @Valid 校验请求体；不合法 → 400（ApiErrors 统一返回）
   ▼
OrderService（service，create/claim/progress 标注 @Transactional）
   │  角色校验 → 404 查询 → 归属校验 → UpdateWrapper 条件更新（检查 rows）
   │  成功后 log(...) 向 order_event 追加事件 → find(id) 回查工单
   ▼
OrderMapper / OrderEventMapper（MyBatis-Plus BaseMapper）
   ▼
MySQL：dorm_repair_day02.work_order / order_event
```

---

## 五、启动方式

### 5.1 启动前准备

1. 确认 MySQL 服务已启动（Windows 服务名 `MySQL80`，端口 3306）：

   ```powershell
   Get-Service MySQL80
   ```

2. 确认 `dorm_repair_day02` 数据库与授权（**本机已完成**，无需重复执行）。换电脑首次使用时，用 MySQL 管理员账号执行 [`sql/day02-init.sql`](sql/day02-init.sql)，或至少执行：

   ```sql
   CREATE DATABASE IF NOT EXISTS dorm_repair_day02
       CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

   CREATE USER IF NOT EXISTS 'dorm_repair'@'%' IDENTIFIED BY 'DormRepair@2026';
   GRANT ALL PRIVILEGES ON `dorm_repair_day02`.* TO 'dorm_repair'@'%';
   FLUSH PRIVILEGES;
   ```

   > 本机曾遇到的情况：`dorm_repair` 只有 `dorm_repair_day01` 的权限、没有建库权限，因此建库和授权要用 `root` 等管理员账号执行（在 IDEA/DataGrip 的数据库控制台或 MySQL 命令行执行均可）。

3. 数据库连接信息在 `src/main/resources/application.yml`（已指向 `dorm_repair_day02`，并保留本机实际使用的 `dorm_repair` / `DormRepair@2026`）：

   ```yaml
   spring:
     datasource:
       url: "jdbc:mysql://127.0.0.1:3306/dorm_repair_day02?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai&sslMode=DISABLED&allowPublicKeyRetrieval=true"
       username: "${DORM_DB_USER:dorm_repair}"
       password: "${DORM_DB_PASSWORD:DormRepair@2026}"
   ```

   如果换电脑后账号/密码不同：改冒号后面的默认值，或在启动前设置环境变量 `DORM_DB_USER`、`DORM_DB_PASSWORD`。**不要**把数据库名改回 `dorm_repair_day01`，否则实验二的新表和历史不会出现在 `dorm_repair_day02`。

### 5.2 方式一：双击一键启动脚本（推荐，最省事）

直接双击项目根目录的 **`yjqd.cmd`**，脚本会自动完成：

1. 检查 `MySQL80` 服务是否运行（未运行会尝试执行 `net start MySQL80`）；
2. 自动定位 `%USERPROFILE%\.jdks\ms-17.*` 并切换 `JAVA_HOME` 为 JDK 17（不会用系统默认的 JDK 8）；
3. 使用 `D:\maven\apache-maven-3.6.3\bin\mvn.cmd` 和本地仓库 `C:\Users\27732\.m2\repository` 执行 `spring-boot:run`；
4. 等待 `/v3/api-docs` 返回接口后，自动在默认浏览器打开系统首页 **http://127.0.0.1:8080/**（接口文档仍在 http://127.0.0.1:8080/swagger-ui/index.html）；
5. 若检测到服务已在运行，不会重复启动，直接打开系统首页；若 8080 被其他程序占用，会给出明确提示。

> 启动窗口**不要关闭**（服务运行在该窗口中），按 `Ctrl+C` 或直接关闭窗口即可停止服务。如果只想启动不自动打开浏览器，可在命令行执行 `yjqd.cmd --no-browser`。

### 5.3 方式二：在 IDEA 中启动

1. 用 IDEA 打开项目根目录 `D:\Demo1\demo1`，等待右下角 Maven 依赖加载完成。
2. 确认项目 SDK 是 17（`文件 → 项目结构 → 项目 → SDK` 选 `ms-17`）。
3. 打开 `src/main/java/com/example/RepairApplication.java`，点击 `main` 方法左侧绿色三角运行（或点右上角绿色 Run）。
4. 控制台出现以下日志即启动成功：

   ```text
   Tomcat started on port 8080 (http) with context path '/'
   Started RepairApplication in 3.123 seconds
   ```

> 若 IDEA 提示 8080 端口已被占用，说明已有一个实例在运行：先停掉旧实例（见 5.6），再重新运行。

### 5.4 方式三：命令行 Maven 启动

PowerShell 中执行（**先切换到 JDK 17**，并把 `-Dmaven.repo.local=...` 用引号包住，避免 PowerShell 把 `-D` 后面的内容解析错）：

```powershell
$env:JAVA_HOME = "C:\Users\27732\.jdks\ms-17.0.21.1"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
cd D:\Demo1\demo1
& 'D:\maven\apache-maven-3.6.3\bin\mvn.cmd' '-Dmaven.repo.local=C:\Users\27732\.m2\repository' spring-boot:run
```

看到 `Started RepairApplication` 即成功，窗口保持打开即服务保持运行（按 `Ctrl+C` 停止）。

> 本机 Maven 的 `settings.xml` 把本地仓库指到了不存在的 `D:\path\to\local\repo`，所以命令行加 `-Dmaven.repo.local=C:\Users\27732\.m2\repository` 复用已有依赖仓库；IDEA 里构建一般不受影响。

### 5.5 启动成功后：在浏览器打开这些地址

启动成功后**不要关闭运行窗口 / 不要点 Stop**，打开浏览器访问：

| 浏览器地址 | 正常情况下看到什么 |
| --- | --- |
| **http://127.0.0.1:8080/** | 宿舍报修系统前端首页（学生 / 维修员 / 管理员登录与操作；管理员 `admin / admin123`） |
| **http://127.0.0.1:8080/swagger-ui/index.html** | Swagger UI 页面：标题「宿舍报修与工单调度」，`order-controller` 下有 8 个接口（POST `/api/orders`、POST `/{id}/claim`、POST `/{id}/start`、POST `/{id}/finish`、GET `/available`、GET `/tasks`、GET `/mine`、GET `/{id}/history`），右上角有 **Authorize** 按钮（见截图） |
| http://127.0.0.1:8080/v3/api-docs | 一长串 JSON（OpenAPI 3.1 文档），能搜到上面 8 个接口路径和 `ProgressRequest`、`OrderEvent` 等模型 |
| http://127.0.0.1:8080/swagger-ui.html | 自动跳转到 `swagger-ui/index.html` |

![实验二 Swagger UI 接口总览](docs/screenshots/day02-swagger.png)

也可以在 PowerShell 里检查 8080 端口是否在监听：

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen
```

> 注意：直接在浏览器地址栏打开 `http://127.0.0.1:8080/api/orders/available` 会返回 401，这是因为浏览器地址栏不会带 `X-Demo-Key` 请求头；业务接口请在 Swagger UI 中授权后调用，或用第 6.6 节的 PowerShell 命令带请求头调用。

### 5.6 停止服务

- 一键启动脚本 / 命令行窗口中：按 `Ctrl+C` 或直接关闭窗口。
- IDEA 中：点击运行窗口左侧的红色方块 Stop。
- 命令行/隐藏进程：找到占用 8080 的进程并结束：

  ```powershell
  Get-NetTCPConnection -LocalPort 8080 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
  ```

> 同一时间只能有一个实例占用 8080。电脑重启后服务不会自动启动，直接双击项目根目录的 `yjqd.cmd` 即可（数据仍保存在 MySQL 中，不会丢失）。

---

## 六、浏览器 Swagger 操作指南（手把手完成实验二）

### 6.1 先学会 Authorize 授权与切换身份（最容易出错的一步）

1. 打开 `http://127.0.0.1:8080/swagger-ui/index.html`。
2. 点页面右上角绿色 **Authorize** 按钮，弹窗里有 `Value` 输入框。
3. 在 `Value` 中**只填**对应凭据字符串（例如 `student-101`，不要多打空格、引号或 `**`）。
4. 点弹窗内绿色的 **Authorize** 按钮（弹窗不会自动关闭），再点 **Close** 关闭弹窗。
5. 切换身份：再次点右上角 **Authorize** → 点 **Logout**（清空前一个凭据）→ 重新在 Value 填入新凭据 → **Authorize** → **Close**。
6. 每次调用前确认当前身份：右上角 Authorize 锁图标显示已授权，且接口响应 401 通常就是凭据填错或没授权。

| 要做的事 | 当前应授权的 Value |
| --- | --- |
| 学生提交报修、查看本人报修、查看历史 | `student-101`（或 `student-102`） |
| 查看待接池、查看本人任务、抢单、开工、完工、负责人查历史 | `worker-201`（或 `worker-202`） |

### 6.2 完整流程（6 步，Swagger 点击步骤）

按顺序操作同一张新工单，**记录第 1 步生成的 id**（下文假设为 `1`，实际以页面返回的 `id` 为准）：

**第 1 步　student-101 提交报修**
- Authorize 填 `student-101` → Authorize → Close。
- 展开 **POST /api/orders** → 点 **Try it out** → Request body 文本框粘贴：
  ```json
  {"category":"PLUMBING","room":"3栋 402","description":"水龙头漏水"}
  ```
- 点 **Execute** → Server response 应显示 **201**，响应 JSON 中 `"id":1`、`"status":"OPEN"`、`"workerId":null`。

**第 2 步　worker-201 查看待接单**
- 点 Authorize → Logout → 输入 `worker-201` → Authorize → Close。
- 展开 **GET /api/orders/available** → **Try it out** → **Execute** → **200**，返回数组中包含刚提交的工单（id=1、`status=OPEN`）。

**第 3 步　worker-201 抢单**
- 展开 **POST /api/orders/{id}/claim** → **Try it out** → `id` 填 `1` → **Execute** → **200**，响应 `"status":"ASSIGNED"`、`"workerId":201`。
- 可选核对：再执行 **GET /api/orders/available**，id=1 已不在待接池；执行 **GET /api/orders/tasks**，返回包含 id=1。

**第 4 步　worker-201 开工**
- 展开 **POST /api/orders/{id}/start** → **Try it out** → `id` 填 `1` → Request body 粘贴：
  ```json
  {"note":"到场检查，定位漏点"}
  ```
- 点 **Execute** → **200**，响应 `"status":"IN_PROGRESS"`、`"workerId":201`。

**第 5 步　worker-201 完工**
- 展开 **POST /api/orders/{id}/finish** → **Try it out** → `id` 填 `1` → Request body 粘贴：
  ```json
  {"note":"更换接头，试水正常"}
  ```
- 点 **Execute** → **200**，响应 `"status":"DONE"`、`"workerId":201`。

**第 6 步　student-101 查看历史**
- 点 Authorize → Logout → 输入 `student-101` → Authorize → Close。
- 展开 **GET /api/orders/{id}/history** → **Try it out** → `id` 填 `1` → **Execute** → **200**，返回 4 条历史：

  | 顺序 | action | actorId | status | note |
  | --- | --- | --- | --- | --- |
  | 1 | CREATE | 101 | OPEN | 提交报修 |
  | 2 | CLAIM | 201 | ASSIGNED | 维修员 201 |
  | 3 | START | 201 | IN_PROGRESS | 到场检查，定位漏点 |
  | 4 | FINISH | 201 | DONE | 更换接头，试水正常 |

  注意：每条记录只有 `id`、`actorId`、`action`、`status`、`note`、`createdAt`，**没有 `orderId`**（正常，`@JsonIgnore` 已生效）。

### 6.3 反例测试在 Swagger 中怎么点

用 `student-101` 再提交一张新工单（如 `{"category":"ELECTRICAL","room":"5栋 201","description":"插座没电"}`），得到第二张工单 id（记为 `2`），用 `worker-201` 抢单（200，ASSIGNED；历史变为 CREATE、CLAIM 两条），然后：

| 反例 | 身份（Authorize 填） | 接口与输入 | 预期结果 |
| --- | --- | --- | --- |
| 抢单后未开工直接完工 | `worker-201` | POST `/api/orders/2/finish`，body `{"note":"抢完直接完工"}` | **409** `工单状态已变化`；工单仍 ASSIGNED；history 仍只有 CREATE、CLAIM |
| 非负责人给别人的单开工 | `worker-202` | POST `/api/orders/2/start`，body `{"note":"越权开工"}` | **403** `只能更新本人负责的工单`；history 无新增 |
| 其他学生查历史 | `student-102` | GET `/api/orders/1/history` | **403** `无权查看该工单的记录` |
| 已完成工单再次完工 | `worker-201` | POST `/api/orders/1/finish`，body `{"note":"重复完工"}` | **409** `工单状态已变化`；history 仍 4 条 |
| 开工接口空 note | `worker-201` | POST `/api/orders/2/start`，body `{"note":""}` | **400** `输入校验失败`，`fields.note: 处理说明不能为空` |
| 抢不存在的工单 | `worker-201` | POST `/api/orders/999999/claim` | **404** `工单不存在` |
| 学生尝试抢单 | `student-101` | POST `/api/orders/2/claim` | **403** `当前角色无此操作权限` |

> 每做完一个失败用例，建议再调用对应 `tasks` 或 `history` 接口（以及刷新数据库），确认任务列表/历史记录没有被改变。

### 6.4 并发抢单测试（Swagger 双窗口）

1. 用 `student-101` 新建一张 OPEN 工单，记录 id（记为 `3`）。
2. 同一台电脑打开两个浏览器窗口（一个普通窗口、一个无痕窗口），都访问 `http://127.0.0.1:8080/swagger-ui/index.html`。
3. 两个窗口分别 Authorize：一个填 `worker-201`，另一个填 `worker-202`。
4. 两个窗口都展开 **POST /api/orders/{id}/claim**、`id` 都填 `3`，尽量同时点击 **Execute**。
5. 预期结果：一个窗口返回 **200**（ASSIGNED、负责人为对应维修员），另一个返回 **409** `工单状态已变化`。
6. 分别查看两个维修员的 **GET /api/orders/tasks**（只有胜者的列表里有 id=3），再切回 `student-101` 查看 **GET /api/orders/3/history**（只有 CREATE 和一条 CLAIM）。
7. 可多建几张工单重复测试；也可直接运行 6.5 的自动验收脚本一次完成 3 轮并发验证。

### 6.5 一键自动验收（可选，最省事）

服务启动且 `dorm_repair_day02` 为空库时，在 PowerShell 中执行：

```powershell
cd D:\Demo1\demo1
python -X utf8 docs\api-test-day02.py
```

脚本会自动完成：完整四步流程 + 实验一回归 + 全部反例/越权/参数校验 + 3 轮双线程并发抢单，并生成 `docs/day02-test-raw.json`。若需重跑，先清空两张表：

```sql
USE dorm_repair_day02;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE order_event;
TRUNCATE TABLE work_order;
SET FOREIGN_KEY_CHECKS = 1;
```

### 6.6 不用 Swagger：PowerShell 直接带请求头调用

```powershell
# 1) student-101 提交报修（中文请求体需按 UTF-8 发送）
$body = '{"category":"PLUMBING","room":"3栋 402","description":"水龙头漏水"}'
$order = Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/orders' -Method Post `
  -Headers @{ 'X-Demo-Key' = 'student-101' } -ContentType 'application/json; charset=utf-8' `
  -Body ([Text.Encoding]::UTF8.GetBytes($body))
$id = $order.id
"新工单 id = $id"

# 2) worker-201 查看待接池
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/orders/available' -Headers @{ 'X-Demo-Key' = 'worker-201' }

# 3) worker-201 抢单
Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/orders/$id/claim" -Method Post -Headers @{ 'X-Demo-Key' = 'worker-201' }

# 4) worker-201 开工
$start = '{"note":"到场检查，定位漏点"}'
Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/orders/$id/start" -Method Post `
  -Headers @{ 'X-Demo-Key' = 'worker-201' } -ContentType 'application/json; charset=utf-8' `
  -Body ([Text.Encoding]::UTF8.GetBytes($start))

# 5) worker-201 完工
$finish = '{"note":"更换接头，试水正常"}'
Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/orders/$id/finish" -Method Post `
  -Headers @{ 'X-Demo-Key' = 'worker-201' } -ContentType 'application/json; charset=utf-8' `
  -Body ([Text.Encoding]::UTF8.GetBytes($finish))

# 6) student-101 查看历史
Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/orders/$id/history" -Headers @{ 'X-Demo-Key' = 'student-101' }
```

> PowerShell 7 对 4xx 默认会抛异常；想直接看到 409/403/400/404 的状态码和响应体，可加 `-SkipHttpErrorCheck` 参数，例如：
> `Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/orders/999999/claim' -Method Post -Headers @{ 'X-Demo-Key'='worker-201' } -SkipHttpErrorCheck`

---

## 七、在数据库工具中查看/验证数据

用 IDEA 右侧 **Database** 工具窗口（数据源 `@127.0.0.1`）或 DataGrip 连接 `127.0.0.1:3306`，展开 `dorm_repair_day02` → **tables**（注意不是 `dorm_repair_day01`，也不是“服务器对象”节点）：

1. 运行查询：

   ```sql
   USE dorm_repair_day02;
   SELECT * FROM work_order ORDER BY id;
   SELECT * FROM order_event ORDER BY order_id, id;
   ```

2. 在 Database 工具窗口里查看表数据时，改完数据/调完接口后按 **Ctrl+F5**（或右键表 → **Refresh**）刷新，否则界面可能停留在旧快照，看起来“数据库里面什么都没有”。
3. 如果只看到旧数据或什么都没有：
   - 确认当前连接的数据库/schema 是 `dorm_repair_day02`（不是 `dorm_repair_day01`）；
   - 确认 `application.yml` 的 url 里是 `dorm_repair_day02`，并且服务已重启（改配置后必须重启）；
   - 确认接口返回成功（201/200），失败的请求（4xx）本来就不会产生数据；
   - 确认是在 `dorm_repair_day02.work_order` / `dorm_repair_day02.order_event` 里查询，而不是旧的 day01 表。

也可以直接用命令行 MySQL 核对（本机账号 `dorm_repair` / `DormRepair@2026`）：

```powershell
$env:MYSQL_PWD = 'DormRepair@2026'
& 'D:\MySQL\MySQL Server 8.0\bin\mysql.exe' --user=dorm_repair --host=127.0.0.1 --port=3306 `
  --database=dorm_repair_day02 --default-character-set=utf8mb4 --table `
  --execute="SELECT id, student_id, category, room, status, worker_id FROM work_order ORDER BY id; SELECT id, order_id, actor_id, action, status, note FROM order_event ORDER BY order_id, id;"
```

测试结束后的实际数据（详细核对见 [`实验二-接口测试记录与思考.md`](实验二-接口测试记录与思考.md) 第五章）：`work_order` 有 5 行（id 1 为 DONE/201，其余为反例与并发测试单），`order_event` 有 12 条。

---

## 八、交付与相关文件

| 交付内容 | 文件 / 位置 |
| --- | --- |
| Maven 项目源码 | `D:\Demo1\demo1`（`src/`、`pom.xml`） |
| 数据库脚本 | `src/main/resources/db/schema.sql`（应用自动执行）；`sql/day02-init.sql`（手工初始化/提交版） |
| 状态流程图 | `docs/状态流程图.png`、`docs/状态流程图.svg` |
| 完整四步历史 + 反例 + 并发测试记录与思考 | `实验二-接口测试记录与思考.md`；原始数据 `docs/day02-test-raw.json`；验收脚本 `docs/api-test-day02.py` |
| 一键启动脚本 | `yjqd.cmd`（双击运行：检查 MySQL80 → 切换 JDK 17 → Maven 启动整个项目 → 自动打开系统首页 `http://127.0.0.1:8080/`；加 `--no-browser` 只启动不弹浏览器） |
| 启动/浏览器操作文档 | 本文件 `README.md` |
| 实验一备份（未改动） | `D:\Demo1\demo1-实验一备份`；`dorm_repair_day01` 数据库及实验一测试记录 `实验一-接口测试记录与思考.md` |

---

## 九、常见问题排查

| 现象 | 重点检查 / 解决办法 |
| --- | --- |
| 启动报 `Error creating bean` / 连不上数据库 | 确认 MySQL80 服务在运行；确认 `dorm_repair_day02` 已创建且 `dorm_repair` 有权限；确认 `application.yml` 账号密码正确（本机默认 `dorm_repair` / `DormRepair@2026`） |
| 接口返回 401 `请输入有效的课堂凭据` | Authorize 里的 Value 不是四个凭据之一：必须精确填 `student-101`、`student-102`、`worker-201`、`worker-202`，不能带 `**`、空格、引号；或缺少请求头 `X-Demo-Key` |
| 接口返回 403 `当前角色无此操作权限` | 身份用错：学生不能调 `/available`、`/tasks`、`/claim`、`/start`、`/finish`；维修员不能调 `/mine` 或提交报修；在 Swagger 里先 **Logout** 再换凭据 |
| 接口返回 403 `只能更新本人负责的工单` | 当前维修员不是该工单负责人（例如 `worker-202` 去开工/完工 `worker-201` 抢到的单）；先看 `/tasks` 确认负责人 |
| 接口返回 409 `工单状态已变化` | 当前状态不满足流转：抢单要求 `OPEN`；开工要求 `ASSIGNED`；完工要求 `IN_PROGRESS`。ASSIGNED 不能直接完工，必须先 `/start`；已被别人抢走的单再抢也会 409 |
| 接口返回 404 `工单不存在` | 路径里的 `{id}` 写错，或该 id 是别的数据库/别的工单号；先在 `/mine` 或数据库里确认真实 id |
| 接口返回 400 且 `fields.note` 提示 | 开工/完工的请求体 `note` 为空白或超过 200 个字符；填写 1～200 字说明，例如 `{"note":"到场检查，定位漏点"}`。忘了填请求体也会 400 |
| 报修提交返回 400 | `category` 只能是 `ELECTRICAL`、`PLUMBING`、`AC`、`OTHER`；`room`、`description` 不能为空，长度不超过 80/500 |
| 执行成功但数据库查不到数据 | ① 确认查的是 `dorm_repair_day02` 而不是 `dorm_repair_day01`；② 在 IDEA 数据库窗口按 **Ctrl+F5** 刷新；③ 看接口实际状态码是否为 201/200（4xx 不会写入）；④ 表在 `dorm_repair_day02` 数据库节点下的 tables 里，不在“服务器对象”节点 |
| 启动后 Swagger 页面没有新接口 | 确认运行的是 `D:\Demo1\demo1` 下最新的 `RepairApplication`，已经重新编译启动（修改代码后要重启）；浏览器 Ctrl+F5 强制刷新；数据源/端口确认是 8080 |
| IDEA 里启动报端口 8080 被占用 | 已有旧实例在运行：`Get-NetTCPConnection -LocalPort 8080 -State Listen \| ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }` 后再启动 |
| 终端 `mvn` 报 Java 版本错误 / 语法不支持 | 系统默认是 JDK 8，按 5.4 先设置 `JAVA_HOME` 为 `C:\Users\27732\.jdks\ms-17.0.21.1` 并把它加入 `Path`；或直接用 5.2 的一键启动脚本 |
| 终端 Maven 下载依赖卡住或报找不到插件 | 命令参数加引号：`'-Dmaven.repo.local=C:\Users\27732\.m2\repository'` |
| 电脑重启后接口打不开 | 服务不会开机自启，双击 `yjqd.cmd`（或重新运行 `RepairApplication`）即可，数据库里的数据仍在 |
| 实验一旧接口还能用吗？ | 可以，`POST /api/orders`、`GET /api/orders/mine` 保持原路径与逻辑，并在 `dorm_repair_day02` 中回归通过 |
| 历史 JSON 里没有 `orderId` | 正常，实体 `OrderEvent.orderId` 加了 `@JsonIgnore`，数据库 `order_event.order_id` 仍保存了工单编号 |
| 想让数据库重新回到空库重测 | 执行 6.5 中的 `TRUNCATE TABLE order_event; TRUNCATE TABLE work_order;`（注意先关闭外键检查），再重新测试 |

---

## 十、合并队友仓库说明（heli147/-Baoxiu）

本目录已于 2026-12-23 合并队友仓库 `https://github.com/heli147/-Baoxiu.git`（`origin/main` 分支，提交 `40d49c7 添加宿舍报修系统源码、README 与实验测试记录`），合并前基线已打上 git 提交，备份位于 `D:\Demo1\demo1-合并前备份`。

### 10.1 合并后新增的功能

| 模块 | 内容 |
| --- | --- |
| 账号体系 | 注册（STUDENT / WORKER）、登录（返回令牌）、退出、`GET /api/auth/me`；令牌保存于 `user_session` 表；预置管理员 `admin / admin123` |
| 学生 | 在原有提交/查询/历史基础上新增：查看工单详情 `GET /api/orders/{id}`、对已完成工单评价 `POST /api/orders/{id}/review`、查看评价 `GET /api/orders/{id}/review` |
| 维修员 | 新增维修员评分榜 `GET /api/workers`、个人评分统计 `GET /api/workers/{id}/rating` |
| 管理员 | 平台概览 `GET /api/admin/overview`、全部工单筛选 `GET /api/admin/orders`、账号列表 `GET /api/admin/users`、启用/禁用账号 `POST /api/admin/users/{id}/status` |
| 前端页面 | `src/main/resources/static/index.html`（原生 HTML+CSS+JS 单页应用，学生 / 维修员 / 管理员三套视图），启动后访问 `http://127.0.0.1:8080/` |
| 数据库 | `src/main/resources/db/schema.sql` 与 `sql/day02-init.sql` 新增 `order_review`、`app_user`、`user_session` 三张表，并预置管理员账号 |

### 10.2 身份认证：两套方式并存

- **队友版本（主方式）**：先调用 `POST /api/auth/login`（或 `/api/auth/register`）拿到令牌，再在请求头携带 `Authorization: Bearer <token>`；Swagger 中 Authorize 填 `Bearer <token>`（安全方案名 `token`）。
- **实验一/实验二兼容方式**：`/api/orders/**` 接口仍支持课堂凭据请求头 `X-Demo-Key: student-101 / student-102 / worker-201 / worker-202`（安全方案名 `classroom`），因此 `docs/api-test-day02.py` 等原有验收脚本无需改动即可运行。

### 10.3 冲突处理结果

| 文件 | 处理 |
| --- | --- |
| `pom.xml`、`.gitignore` | 两边一致，自动合并 |
| `OrderController.java` | 以队友版本为基准（新增详情/评价），并加入 `X-Demo-Key` 课堂凭据回退解析 |
| `OrderService.java` | 采用队友版本（含详情、评价、评分统计、管理员可查看） |
| `OpenApiConfig.java` | 同时声明 `token` 与 `classroom` 两个安全方案，版本号 2.0 |
| `application.yml` | 保留本机实验数据库账号 `dorm_repair / DormRepair@2026`，合并队友的 `encoding` 与 Swagger UI 增强配置 |
| `schema.sql` | 采用队友版本（包含原有 `work_order`、`order_event` 并新增三张表与管理员种子数据） |
| 实体 / Mapper / DTO / 异常处理 | 功能一致，保留 demo1 版本较完整的注释；`CreateOrderRequest` 采用队友版本；`ProgressRequest` 保留 demo1 的中文校验提示 |
| `README.md` | 保留 demo1 文档为主体，在末尾追加本节合并说明；队友原始 README 与两份测试记录归档到 `docs/队友仓库/` |

### 10.4 合并后启动与验证

- 启动方式不变：运行 `RepairApplication` 或双击 `yjqd.cmd`；应用启动时自动执行 `classpath:db/schema.sql` 补建新表。
- 前端页面：`http://127.0.0.1:8080/`；接口文档：`http://127.0.0.1:8080/swagger-ui/index.html`。
- 管理员登录：`admin / admin123`；学生、维修员可在页面注册后登录，或继续使用上面的 `X-Demo-Key` 课堂凭据。
- 队友原始说明见 [`docs/队友仓库/README.md`](docs/队友仓库/README.md)。

---

## 十一、优化改动说明（feature/optimize 分支）

### 11.1 安全

- **密码改为 BCrypt 加盐哈希**：注册使用 BCrypt 保存；登录兼容旧版 `SHA-256(用户名:密码)` 哈希，旧账号首次登录成功后自动升级为 BCrypt。预置管理员 `admin / admin123` 在 `schema.sql` 中已改为 BCrypt 哈希，启动时自动把旧库中的旧哈希升级。
- **登录令牌增加有效期**：`auth.session.ttl-hours` 默认 24 小时，过期的令牌在 `resolve()` 时自动失效并删除；每次登录/注册顺带清理过期会话。
- **课堂凭据可关闭**：`demo.classroom.enabled` 默认 `true` 以兼容实验验收，生产环境改为 `false` 后 `X-Demo-Key` 立即返回 401。
- `AppUser.passwordHash` 加 `@JsonIgnore`，避免误返回实体时泄露密码哈希。

### 11.2 性能

- 评分榜 `GET /api/workers` 改为一条 `GROUP BY worker_id` 聚合 SQL，消除逐个维修员查询的 N+1。
- 单个维修员评分 `GET /api/workers/{id}/rating` 改为一条聚合 SQL。
- 管理员概览的工单状态统计、账号角色统计、评价数量/平均分全部由数据库聚合计算。
- 新增索引：`work_order.status`、`user_session.created_at`，旧库启动时由 `schema.sql` 自动补齐（幂等）。

### 11.3 结构与工程化

- 新增 `ActorArgumentResolver`：控制器直接声明 `AuthService.Actor actor` 参数即可获得当前登录身份，`OrderController` 等去掉了重复的请求头解析代码；身份来源仍是 `Authorization: Bearer <token>` 优先、`X-Demo-Key` 回退。
- 管理员工单筛选参数 `status` / `category` 改为枚举类型，非法值返回 400。
- `ApiErrors` 增加参数类型错误处理与兜底异常处理：Spring MVC 自带异常按原状态码返回统一 JSON，未预期异常记录日志并返回 500。
- 关键业务（注册、登录失败、抢单、状态流转、评价）增加 SLF4J 日志。
- 新增 19 个单元测试：`src/test/java/com/example/service/AuthServiceTest.java`、`OrderServiceTest.java`，执行 `mvn test` 即可运行。
- `.gitignore` 忽略 IDEA 自动生成的 `.idea/vcs.xml`。

# 青禾书屋 · 乡村公益书屋图书借阅与阅读活动管理系统

馆员按馆藏码办理借还，读者可以自助续借、报名和填表，管理员负责权限、借期与审批配置。前端使用 Vue 3 和 TypeScript，后端使用 Java 17 和 Spring Boot 3.5，业务接口使用 MyBatis-Plus 3.5.7，按 Controller → Service 接口 → ServiceImpl 实现 → Mapper 分层，数据库结构由 Flyway 管理。

**[第一次看代码，从借书流程开始](docs/项目导览.md)** · [系统设计说明书](docs/系统设计说明书.pdf) · [核心业务 ER 图](database/qinghe-core-er.svg) · [完整 ER 图](database/qinghe-er.svg) · [数据库字典](database/README.md) · [核对数据的 SQL](database/check.sql)

![书屋工作台](docs/dashboard.png)

## 在 IntelliJ IDEA 里运行

1. 用 IDEA 打开仓库根目录，选择 JDK 17，加载根 [pom.xml](pom.xml)。Java 模块名是 `reading-room`。
2. 首次拉取后，在 [frontend](frontend) 目录执行 `npm ci`。推荐 Node.js 22.12 以上版本，在 IDEA 中启用 JavaScript、Vue 与 npm 支持。
3. 在右上角选择 **青禾书屋 - 一键启动**。等前端与后端都启动后，访问 [书屋首页](http://127.0.0.1:5417/)。[后端运行检查](http://127.0.0.1:18086/api/health) 的 `data.status` 应为 `UP`。需要停止时在运行窗口分别停止两个进程。
4. 登录页可选择管理员、馆员、志愿者、读者。对应演示账号为 `admin`、`librarian`、`volunteer`、`reader`，本机初始密码均为 `qh110`。这些账号仅用于本机演示。

| 位置 | 内容 |
| --- | --- |
| [frontend/src](frontend/src) | 页面、弹窗、菜单和接口请求。入口是 [main.ts](frontend/src/main.ts)。 |
| [backend/src/main/java/cn/shuxiang/room](backend/src/main/java/cn/shuxiang/room) | 后端启动、身份校验、借还规则、审批引擎和 SQL。入口是 [RoomApplication.java](backend/src/main/java/cn/shuxiang/room/RoomApplication.java)。 |
| [backend/src/main/resources](backend/src/main/resources) | 启动配置、数据库版本迁移与代码生成模板。 |
| [database](database) | 16 张应用表的说明、126 个字段、20 个外键、建表 SQL 和只读验证查询。 |
| [.run](.run) | IDEA 共享运行配置。前端 5417 通过代理访问后端 18086。 |

## 使用 DataGrip 查看 IDEA 演示库

首次启动 IDEA 后端后会生成 `backend/data/qinghe.mv.db`。在 DataGrip 中建立 H2 2.3.232 连接，用户名 `sa`，密码留空。下面是本机默认项目位置的示例。在其他电脑上将路径改为实际位置，连接地址不要带 `.mv.db` 后缀。

```text
jdbc:h2:file:D:/IDEA/code/rural-reading-room/backend/data/qinghe;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE;IFEXISTS=TRUE;SCHEMA=qinghe_library
```

- 本机配置好的 DataGrip 数据源名为 **qinghe_library**。在数据库 `qinghe` 下只勾选 `qinghe_library` 架构即可。目录中的第 17 张表 `flyway_schema_history` 仅用于版本管理。
- [check.sql](database/check.sql) 可在查询控制台直接运行。双击 `book` 看书名，`copy` 看单册状态，`loan` 看借还历史，`reading_event` 和 `signup` 看活动与报名签到。
- 需要在 IDEA 的 Database 窗口配置同一连接时，可运行 [scripts/idea-database.ps1](scripts/idea-database.ps1)。已有数据源的项目会保留原配置并打印连接串。
- [qinghe_library.sql](database/qinghe_library.sql) 用于在独立空库查阅结构，支持 PostgreSQL 17 和 H2 2.3.232 的 PostgreSQL 兼容模式。**启动项目无须手动导入此文件**。Flyway 自动执行版本脚本，再由应用初始化角色和基础数据。
- 备份前请在 DataGrip 与 IDEA 中断开数据库连接，并正常停止后端，再复制数据库文件。演示库只放虚构数据。不同启动方式使用各自的数据文件。

## 不使用 IDEA 运行配置时

前后端各开一个终端。下面的 PowerShell 命令从仓库根目录执行，要求 JAVA_HOME 指向 JDK 17。此方式使用默认端口 8080 和独立的 `backend/data/reading.mv.db`。

```powershell
Set-Location backend
$env:ROOM_DEMO="true"
.\mvnw.cmd spring-boot:run
```

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run dev -- --port 5417
```

## 验证功能

1. 馆员在“读者管理”办证，在“图书馆藏”入库两册相同的图书。选择其中一册的馆藏码办理借出，查看借阅单，续借并归还。
2. 馆员创建阅读活动并提审。管理员在审批中心通过，读者报名，工作人员在开始前 30 分钟到活动结束间办理签到。
3. 读者提交图书捐赠登记，管理员审批。打开流程详情能查到提交时的字段快照与处理意见。引擎支持 1 至 10 个按角色依次处理的节点，可配置是否允许自审。
4. 管理员在代码生成器导入字段，预览并下载实体、MyBatis-Plus 映射接口、控制器、服务接口及实现、Vue 页面、建表 SQL 和接入说明。生成器只输出源码，接入后要复核权限、迁移版本及菜单注册。

### 自动化测试

- 后端在项目根目录执行 `.\backend\mvnw.cmd clean verify`。默认采用独立 H2 内存库。覆盖权限、CSRF、借还状态、审批快照、并发竞争、数据库结构和生成代码编译。
- PostgreSQL 集成测试使用独立空架构，通过环境变量 `TEST_DB_URL`、`TEST_DB_USER`、`TEST_DB_PASSWORD`、`TEST_DB_SCHEMA` 指定。JDBC 参数 `currentSchema` 与 `TEST_DB_SCHEMA` 保持一致。
- 前端在 `frontend` 目录执行 `npm run build`，进行类型检查和生产构建。运行浏览器测试前将 `WEB_URL` 指向**独立的测试实例**，设置 `PW_CHANNEL=msedge` 使用本机 Edge，再运行 `npm run test:e2e`。测试会创建和修改示例数据。
- 数据库结构变更时追加新的 Flyway 迁移文件，再执行 `.\scripts\schema.ps1` 更新独立脚本。使用 `.\scripts\schema.ps1 -Check` 检查是否同步。

## 生产部署前

为正式环境准备独立 PostgreSQL 数据库和专用账号，提前创建该账号有权限管理的 `qinghe_library` 架构，按部署环境配置以下变量。请通过安全配置传入凭据。

| 环境变量 | 用途 |
| --- | --- |
| `DB_URL` | 例如 `jdbc:postgresql://127.0.0.1:5432/reading?currentSchema=qinghe_library` |
| `DB_USER`、`DB_PASSWORD` | PostgreSQL 账号与密码 |
| `ROOM_DEMO` | 正式环境使用 `false`，保持演示和正式数据隔离 |
| `ROOM_ADMIN_PASSWORD` | 首次初始化管理员时设置，至少 10 个字符，最多 72 个 UTF-8 字节。初始化后移除该变量 |
| `ROOM_ZONE` | 默认 `Asia/Shanghai`，控制借阅、签到与统计使用的日期 |
| `BIND_ADDRESS`、`SERVER_PORT` | 默认监听本机 8080，推荐由同机反向代理访问 |
| `COOKIE_SECURE` | 在 HTTPS 部署中设置为 `true` |

将 `frontend/dist` 发布到静态服务器，反向代理同源 `/api` 到后端 JAR。当前方案适合单书屋、单后端实例。上线前还需核对权限、设置独立审批人并演练备份恢复。会话与登录频率限制保存在单实例内存中，多实例部署前需要共享相应状态。

## 接口返回格式

[Result.java](backend/src/main/java/cn/shuxiang/room/dto/Result.java) 统一包装普通 JSON 接口。[Vue 请求工具](frontend/src/api.ts) 在成功时返回 data，失败时抛出带中文提示的错误。CSV 与 ZIP 下载成功时直接返回文件。

健康检查成功时，HTTP 状态码为 200。

```json
{"code":200,"status":"success","message":"操作成功","data":{"status":"UP"}}
```

未登录访问借阅列表时，HTTP 状态码为 401。

```json
{"code":401,"status":"error","message":"请先登录或重新登录","data":null}
```

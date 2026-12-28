# 青禾书屋数据库字典

H2 文件库名为 `qinghe`，书屋的表全部位于 `qinghe_library` 架构。下表覆盖 16 张应用表、126 个字段和 20 个外键。Flyway 的 `flyway_schema_history` 另计。

[核心业务 ER 图](qinghe-core-er.svg) 展示 8 个主要实体及部分属性。[完整 ER 图](qinghe-er.svg) 标注所有业务字段和外键，也可编辑 [Mermaid 源文件](qinghe-er.mmd)。

同一本书可以有多册。每册用馆藏码区分，每次借出新增一条借阅记录。`loan.copy_id` 保留历史，唯一的 `open_copy_id` 在还书后置空。读者和活动通过 `signup` 建立多对多联系，联合唯一约束防止同一读者重复报名同一场活动。

在 DataGrip 中从 `qinghe_library → qinghe → qinghe_library → 表` 进入。前一个 qinghe_library 是连接名称，后一个才是架构。双击表查看数据，展开列可对照字段说明。

[前后端导览](../docs/项目导览.md) · [完整建表 SQL](qinghe_library.sql) · [只读核对查询](check.sql) · [逐版迁移](../backend/src/main/resources/db/migration)

![DataGrip 表目录](../docs/datagrip.png)

## 表关系

```mermaid
erDiagram
    book ||--o{ copy : "实物复本"
    copy ||--o{ loan : "历次借阅"
    member ||--o{ loan : "办理借阅"
    member ||--o{ signup : "报名"
    reading_event ||--o{ signup : "活动名单"
    app_user ||--o{ reading_event : "策划"
    app_role ||--o{ app_user : "授权"
    member o|--o| app_user : "可选绑定"
    app_user o|--o{ audit_log : "操作"
    form_def ||--o{ form_entry : "提交"
    flow_template o|--o{ form_def : "关联审批"
    flow_template ||--o{ flow_instance : "发起"
    flow_instance ||--o{ flow_history : "处理步骤"
    app_user ||--o{ flow_history : "办理"
```

图中显示主要实体关系。单行配置表独立保存，具体外键以各表字段说明为准。

## 模块索引

| 模块 | 表名 |
| --- | --- |
| 馆藏与读者 | `book`、`copy`、`member`、`loan` |
| 阅读活动 | `reading_event`、`signup` |
| 在线表单 | `form_def`、`form_entry` |
| 顺序审批 | `flow_template`、`flow_instance`、`flow_history` |
| 权限与系统 | `app_role`、`app_user`、`room_settings`、`audit_log`、`install_info` |

字段名采用数据库原名，接口使用驼峰命名，如 `due_date` 对应 `dueDate`。下文的“必填”表示数据库不接受空值，自动编号及有默认值的字段可由数据库填写。

## 01　图书书目 · `book`

允许多种未登记 ISBN 的图书。已有 ISBN 时按书号保证唯一。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 书目编号 |
| `isbn` | `VARCHAR(20)` | 可空，唯一 | 国际标准书号，可为空 |
| `title` | `VARCHAR(120)` | 必填 | 书名 |
| `author` | `VARCHAR(80)` | 必填 | 作者或编者 |
| `publisher` | `VARCHAR(100)` | 必填，默认 `''` | 出版社 |
| `category` | `VARCHAR(30)` | 必填 | 图书类别 |
| `shelf` | `VARCHAR(50)` | 必填 | 默认书架位置 |
| `created_at` | `TIMESTAMP` | 必填 | 建档时间 |
| `rev` | `INTEGER` | 必填，默认 `0` | 并发修改版本号 |

## 02　馆藏复本，一册一码 · `copy`

一册一码。AVAILABLE 在架，ON_LOAN 在借，REPAIR 维修，RETIRED 注销。只有借还流程能产生或解除在借状态。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 复本编号 |
| `book_id` | `BIGINT` | 必填，外键 → `book.id` | 所属书目编号 |
| `barcode` | `VARCHAR(40)` | 必填，唯一 | 馆藏码，唯一 |
| `state` | `VARCHAR(16)` | 必填，默认 `'AVAILABLE'` | 状态，AVAILABLE 在架、ON_LOAN 在借、REPAIR 维修、RETIRED 注销 |
| `created_at` | `TIMESTAMP` | 必填 | 入库时间 |

## 03　读者与借阅证 · `member`

一张借阅证对应一个读者档案。读者可以只办证，不创建登录账号。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 读者编号 |
| `card_no` | `VARCHAR(32)` | 必填，唯一 | 借阅证号，唯一 |
| `name` | `VARCHAR(40)` | 必填 | 读者姓名 |
| `phone` | `VARCHAR(24)` | 必填，默认 `''` | 联系电话 |
| `village` | `VARCHAR(60)` | 必填，默认 `''` | 村组或住址 |
| `active` | `BOOLEAN` | 必填，默认 `TRUE` | 借阅证是否有效 |
| `joined_on` | `DATE` | 必填 | 办证日期 |
| `rev` | `INTEGER` | 必填，默认 `0` | 并发修改版本号 |

## 04　借阅与归还记录 · `loan`

在借时 open_copy_id 等于 copy_id，且必须唯一。还书时将 open_copy_id 清空，copy_id 永久保留。逾期条件为未归还且 due_date 早于书屋今天。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 借阅单编号 |
| `copy_id` | `BIGINT` | 必填，外键 → `copy.id` | 馆藏复本编号 |
| `member_id` | `BIGINT` | 必填，外键 → `member.id` | 借书人编号 |
| `borrowed_at` | `TIMESTAMP` | 必填 | 借出时间 |
| `due_date` | `DATE` | 必填 | 当前应还日期 |
| `renewed` | `INTEGER` | 必填，默认 `0` | 已续借次数 |
| `returned_at` | `TIMESTAMP` | 可空 | 归还时间，未归还时为空 |
| `issued_by` | `BIGINT` | 必填，外键 → `app_user.id` | 借出经办账号编号 |
| `received_by` | `BIGINT` | 可空，外键 → `app_user.id` | 归还经办账号编号 |
| `open_copy_id` | `BIGINT` | 可空，唯一，外键 → `copy.id` | 在借复本唯一键，归还后置空 |

## 05　阅读活动 · `reading_event`

ends_at 必须晚于 starts_at，容量为 1 至 10,000。状态包括 DRAFT、PENDING、PUBLISHED、REJECTED、CANCELLED、FINISHED。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 活动编号 |
| `title` | `VARCHAR(100)` | 必填 | 活动标题 |
| `kind` | `VARCHAR(30)` | 必填 | 活动类别 |
| `location` | `VARCHAR(80)` | 必填 | 活动地点 |
| `host` | `VARCHAR(40)` | 必填 | 主持人或负责人 |
| `starts_at` | `TIMESTAMP` | 必填 | 开始时间 |
| `ends_at` | `TIMESTAMP` | 必填 | 结束时间 |
| `capacity` | `INTEGER` | 必填 | 人数上限 |
| `description` | `TEXT` | 必填 | 活动说明 |
| `state` | `VARCHAR(16)` | 必填 | 草稿、待审、已发布、已驳回、已取消或已结束 |
| `creator_id` | `BIGINT` | 必填，外键 → `app_user.id` | 创建账号编号 |
| `rev` | `INTEGER` | 必填，默认 `0` | 并发修改版本号 |

## 06　活动报名与签到 · `signup`

event_id 与 member_id 构成联合唯一键，防止同场重复报名。checked_at 有值才计入签到人数。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 报名编号 |
| `event_id` | `BIGINT` | 必填，外键 → `reading_event.id` | 参加的活动编号 |
| `member_id` | `BIGINT` | 必填，外键 → `member.id` | 报名读者编号，同一场次不可重复 |
| `registered_at` | `TIMESTAMP` | 必填 | 报名时间 |
| `checked_at` | `TIMESTAMP` | 可空 | 签到时间，未签到时为空 |

## 07　在线表单定义 · `form_def`

可选关联 FORM 类型的审批模板。编辑时比对 rev，避免同时修改互相覆盖。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 表单编号 |
| `name` | `VARCHAR(60)` | 必填，唯一 | 表单名称 |
| `description` | `VARCHAR(400)` | 必填 | 表单说明 |
| `fields_json` | `TEXT` | 必填 | 字段及校验规则 JSON |
| `flow_id` | `BIGINT` | 可空，外键 → `flow_template.id` | 关联流程模板编号，可为空 |
| `published` | `BOOLEAN` | 必填，默认 `FALSE` | 是否已发布 |
| `rev` | `INTEGER` | 必填，默认 `1` | 表单版本号 |
| `updated_at` | `TIMESTAMP` | 必填 | 最近更新时间 |

## 08　在线表单填报记录 · `form_entry`

保留表单版本、字段和答案，查看历史记录不依赖最新定义。未关联流程的记录直接标记为 SUBMITTED。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 填报编号 |
| `form_id` | `BIGINT` | 必填，外键 → `form_def.id` | 表单编号 |
| `form_name` | `VARCHAR(60)` | 必填 | 提交时的表单名称 |
| `form_rev` | `INTEGER` | 必填 | 提交时的表单版本 |
| `fields_json` | `TEXT` | 必填 | 提交时的字段快照 JSON |
| `answers_json` | `TEXT` | 必填 | 填报答案 JSON |
| `state` | `VARCHAR(16)` | 必填 | 已提交、审批中、已通过、已驳回或已撤回 |
| `creator_id` | `BIGINT` | 必填，外键 → `app_user.id` | 填报账号编号 |
| `created_at` | `TIMESTAMP` | 必填 | 提交时间 |

## 09　审批流程模板 · `flow_template`

每个模板只服务一种用途，EVENT 用于活动发布，FORM 用于表单审批。节点按数组顺序执行。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 模板编号 |
| `name` | `VARCHAR(60)` | 必填，唯一 | 模板名称 |
| `purpose` | `VARCHAR(10)` | 必填 | 用途，EVENT 活动或 FORM 表单 |
| `nodes` | `TEXT` | 必填 | 顺序审批节点配置 JSON |
| `enabled` | `BOOLEAN` | 必填，默认 `TRUE` | 模板是否启用 |
| `rev` | `INTEGER` | 必填，默认 `1` | 模板版本号 |

## 10　流程实例与当前待办 · `flow_instance`

purpose 和 object_id 共同指向阅读活动或填报记录。这属于业务关联，由 FlowEngineServiceImpl 校验。当前步从 1 开始。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 实例编号 |
| `template_id` | `BIGINT` | 必填，外键 → `flow_template.id` | 流程模板编号 |
| `template_rev` | `INTEGER` | 必填 | 发起时的模板版本 |
| `flow_name` | `VARCHAR(60)` | 必填 | 流程名称快照 |
| `title` | `VARCHAR(150)` | 必填 | 待办标题 |
| `purpose` | `VARCHAR(10)` | 必填 | 业务类型，EVENT 活动或 FORM 表单 |
| `object_id` | `BIGINT` | 必填 | 关联活动或填报记录的编号 |
| `nodes` | `TEXT` | 必填 | 审批节点快照 JSON |
| `step_no` | `INTEGER` | 必填 | 当前节点序号 |
| `assigned_role` | `VARCHAR(32)` | 可空，外键 → `app_role.code` | 当前受理角色代码 |
| `state` | `VARCHAR(16)` | 必填 | 审批中、已通过、已驳回或已撤回 |
| `initiator_id` | `BIGINT` | 必填，外键 → `app_user.id` | 发起账号编号 |
| `created_at` | `TIMESTAMP` | 必填 | 发起时间 |
| `finished_at` | `TIMESTAMP` | 可空 | 办结时间 |
| `payload` | `TEXT` | 必填，默认 `'{}'` | 业务内容快照 JSON |
| `allow_self` | `BOOLEAN` | 必填，默认 `FALSE` | 当前节点是否允许发起人自审 |

## 11　流程处理历史 · `flow_history`

第 0 步表示发起，审批历史按实例和节点追踪。即使角色变化，仍可以查到当时的办理账号。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 历史记录编号 |
| `instance_id` | `BIGINT` | 必填，外键 → `flow_instance.id` | 所属流程实例编号 |
| `step_no` | `INTEGER` | 必填 | 办理节点序号 |
| `node_name` | `VARCHAR(40)` | 必填 | 办理节点名称 |
| `action` | `VARCHAR(20)` | 必填 | 审批动作 |
| `actor_id` | `BIGINT` | 必填，外键 → `app_user.id` | 办理账号编号 |
| `comment_text` | `VARCHAR(500)` | 必填 | 处理意见 |
| `created_at` | `TIMESTAMP` | 必填 | 操作时间 |

## 12　角色与权限 · `app_role`

code 是角色主键。权限之间的依赖由 Permissions.java 检查，分配权限会影响该角色下的账号。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `code` | `VARCHAR(32)` | 主键 | 角色代码 |
| `label` | `VARCHAR(40)` | 必填，唯一 | 角色名称 |
| `permissions` | `TEXT` | 必填 | 权限代码列表，逗号分隔 |
| `built_in` | `BOOLEAN` | 必填，默认 `FALSE` | 是否为内置角色 |
| `rev` | `INTEGER` | 必填，默认 `0` | 并发修改版本号 |

## 13　系统账号 · `app_user`

role_code 关联角色。member_id 只供读者账号绑定且必须唯一。编辑账号或更换密码会增加 auth_version，使旧会话失效。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 账号编号 |
| `username` | `VARCHAR(40)` | 必填，唯一 | 登录名，唯一 |
| `display_name` | `VARCHAR(40)` | 必填 | 显示姓名 |
| `password_hash` | `VARCHAR(100)` | 必填 | BCrypt 密码摘要 |
| `role_code` | `VARCHAR(32)` | 必填，外键 → `app_role.code` | 所属角色代码 |
| `member_id` | `BIGINT` | 可空，唯一，外键 → `member.id` | 绑定的读者编号，可为空且不可重复绑定 |
| `active` | `BOOLEAN` | 必填，默认 `TRUE` | 账号是否启用 |
| `auth_version` | `INTEGER` | 必填，默认 `0` | 凭据版本号，变更后旧会话失效 |
| `created_at` | `TIMESTAMP` | 必填 | 开户时间 |

## 14　书屋设置与借阅规则 · `room_settings`

全库只保留 id 为 1 的规则行。默认借期 30 天，每人 5 册，每笔可续借 1 次。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `INTEGER` | 主键 | 单例编号，固定为 1 |
| `room_name` | `VARCHAR(60)` | 必填 | 书屋名称 |
| `loan_days` | `INTEGER` | 必填 | 每次借阅天数 |
| `loan_limit` | `INTEGER` | 必填 | 每人同时在借册数上限 |
| `renew_limit` | `INTEGER` | 必填 | 每笔借阅可续借次数 |
| `block_overdue` | `BOOLEAN` | 必填 | 存在逾期时是否禁止新借 |
| `rev` | `INTEGER` | 必填，默认 `0` | 并发修改版本号 |

## 15　操作日志 · `audit_log`

记录主要操作及其目标摘要。审计记录使用操作人姓名快照，避免显示名修改影响历史追溯。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `BIGINT` | 主键，自动编号，默认 `AS` | 日志编号 |
| `actor_id` | `BIGINT` | 可空，外键 → `app_user.id` | 操作账号编号 |
| `actor_name` | `VARCHAR(40)` | 必填 | 操作人姓名快照 |
| `operation` | `VARCHAR(60)` | 必填 | 业务动作 |
| `target` | `VARCHAR(240)` | 必填 | 操作对象摘要 |
| `created_at` | `TIMESTAMP` | 必填 | 记录时间 |

## 16　数据库安装信息 · `install_info`

全库只保留 id 为 1 的安装标记。启动时用于区分演示库与正式库。

| 字段 | 类型 | 约束与默认值 | 中文说明 |
| --- | --- | --- | --- |
| `id` | `INTEGER` | 主键 | 单例编号，固定为 1 |
| `demo` | `BOOLEAN` | 必填 | 是否使用演示模式，防止混用环境 |
| `installed_at` | `TIMESTAMP` | 必填 | 首次初始化时间 |

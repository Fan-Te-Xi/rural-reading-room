/** 前后端数据约定。字段名和后端 JSON 对应，业务时间按书屋时区展示。rev 表示读到这条记录时的版本。 */

/** 当前登录人。id 是账号主键，memberId 才是读者档案主键，馆员通常没有绑定的读者档案。 */
export interface Actor {
  id: number
  username: string
  displayName: string
  roleCode: string
  roleLabel: string
  memberId: number | null
  permissions: string[]
}

/** user 为空表示未登录。token 用于防止跨站伪造写请求，today 和 now 均来自后端。 */
export interface Session {
  user: Actor | null
  token: string
  roomName: string
  demo: boolean
  today: string
  now: string
}

/** 统一分页格式，total 指全部匹配记录数，items 只包含当前页。 */
export interface Page<T> {
  items: T[]
  total: number
  page: number
  size: number
}

/** 书屋规则。loanDays 是每次借期，loanLimit 是每人同时在借册数，renewLimit 为每笔最多可续借次数。 */
export interface Settings {
  roomName: string
  loanDays: number
  loanLimit: number
  renewLimit: number
  blockOverdue: boolean
  rev: number
}

/** 可独立流通的一册书，barcode 是贴在实物上的唯一馆藏码。 */
export interface Copy {
  id: number
  barcode: string
  state: string
  createdAt: string
}

/** 书目和库存汇总。请求详情时才返回 copies，列表只需要各状态的数量。 */
export interface Book {
  id: number
  title: string
  author: string
  category: string
  shelf: string
  total: number
  available: number
  onLoan: number
  isbn: string | null
  publisher: string
  createdAt: string
  rev: number
  copies?: Copy[]
}

/** 借阅证及其当前借阅统计。borrowed 表示未归还册数，overdue 是其中已过应还日的册数。 */
export interface Member {
  id: number
  cardNo: string
  name: string
  village: string
  phone: string
  joinedOn: string
  active: boolean
  borrowed: number
  overdue: number
  rev: number
}

/** 一笔借阅单。returnedAt 为空表示仍未归还，renewed 为已经续借的次数。 */
export interface Loan {
  id: number
  title: string
  author: string
  category: string
  name: string
  memberId: number
  cardNo: string
  barcode: string
  borrowedAt: string
  dueDate: string
  returnedAt: string | null
  renewed: number
  state: string
  shelf: string
}

/** 一场阅读活动。registered 和 attended 分别统计报名与签到，signed 和 checked 表示本人的状态。 */
export interface ReadingEvent {
  id: number
  title: string
  kind: string
  location: string
  host: string
  description: string
  startsAt: string
  endsAt: string
  capacity: number
  registered: number
  attended: number
  state: string
  rev: number
  signed?: boolean
  checked?: boolean
}

/** 报名和签到共用一条记录，checkedAt 为空表示尚未签到。 */
export interface Signup {
  id: number
  memberId: number
  name: string
  cardNo: string
  registeredAt: string
  checkedAt: string | null
}

/** 同一自然日的借还次数，两条趋势线使用同一日期轴。 */
export interface DayStat {
  date: string
  borrowed: number
  returned: number
}

/** 工作台概览。借阅提醒按权限返回，因此 reminders 可能缺省。 */
export interface Board {
  today: string
  copies: number
  titles: number
  available: number
  loans: number
  members: number
  events: number
  borrowedToday: number
  returnedToday: number
  dueToday: number
  overdue: number
  joinedMonth: number
  upcoming: number
  trend: DayStat[]
  agenda: ReadingEvent[]
  popular: { id: number; title: string; author: string; category: string; times: number }[]
  reminders?: Loan[]
}

/** 七种控件类型的代码与后端 FormSchema 一一对应。 */
export type FieldType = 'text' | 'textarea' | 'integer' | 'decimal' | 'select' | 'date' | 'checkbox'

/** key 用于提交答案，label 用于页面展示，options 为下拉单选的可选项。 */
export interface Field {
  key: string
  label: string
  type: FieldType
  required: boolean
  options: string[]
}

/** 表单当前定义。flowId 为空时直接收集答案，否则提交后发起审批。 */
export interface FormDef {
  id: number
  name: string
  fields: Field[]
  flowId: number | null
  flowName: string | null
  description: string
  published: boolean
  entries: number
  updatedAt: string
  rev: number
}

/** 本次填报的字段和答案快照，formRev 记录提交时采用的版本。 */
export interface Entry {
  id: number
  formId: number
  formName: string
  formRev: number
  creator: string
  createdAt: string
  fields: Field[]
  answers: Record<string, string>
  state: string
}

/** 单个审批节点，role 是可处理的角色代码，allowSelf 表示是否允许发起人自审。 */
export interface Step {
  name: string
  role: string
  allowSelf: boolean
}

/** 可复用的流程模板。purpose 限制适用业务，nodes 的顺序决定审核顺序。 */
export interface FlowTemplate {
  id: number
  name: string
  purpose: 'FORM' | 'EVENT'
  enabled: boolean
  rev: number
  nodes: Step[]
}

/** 一次实际的审批申请。stepNo 从 1 开始，操作按钮使用后端计算的 canReview 和 canWithdraw。 */
export interface Flow {
  id: number
  title: string
  flowName: string
  purpose: 'FORM' | 'EVENT'
  state: string
  objectId: number
  stepNo: number
  roleLabel: string
  initiator: string
  createdAt: string
  templateRev: number
  nodes: Step[]
  canReview: boolean
  canWithdraw: boolean
}

/** 详情还包括历史操作和申请快照。按 purpose 选择读取活动信息或表单答案。 */
export interface FlowDetail extends Flow {
  history: { nodeName: string; actor: string; action: string; createdAt: string; commentText: string }[]
  payload: ReadingEvent & { fields: Field[]; answers: Record<string, string>; version: number }
}

/** 角色及其授权代码集合，builtIn 用于标记预置角色。 */
export interface Role {
  code: string
  label: string
  permissions: string[]
  builtIn: boolean
  rev: number
}

/** 用于账号管理列表。一个账号可选关联一张借阅证，响应中不包含密码。 */
export interface Account {
  id: number
  displayName: string
  username: string
  roleCode: string
  roleLabel: string
  memberId: number | null
  memberName: string | null
  cardNo: string | null
  active: boolean
  createdAt: string
  rev: number
}

/** 一条可检索的操作日志，对应谁在何时对什么对象做了什么操作。 */
export interface Audit {
  id: number
  actorName: string
  operation: string
  target: string
  createdAt: string
}

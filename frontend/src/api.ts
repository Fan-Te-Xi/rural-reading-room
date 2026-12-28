/** 所有页面共用的 HTTP 请求与会话工具。页面传入 /loans 等业务路径，这里统一加上 /api 前缀。 */
import { reactive, ref, shallowRef, onBeforeUnmount, onMounted } from 'vue'
import type { Session, Page } from './types'

export const session = reactive<Session>({
  user: null,
  token: '',
  roomName: '青禾村公益书屋',
  demo: false,
  today: '',
  now: '',
})
export const inbox = reactive({ tasks: 0, overdue: 0 })
export const can = (right?: string) => !right || !!session.user?.permissions.includes(right)
export const notice = ref<{ message: string; type: 'ok' | 'error' }>()
let toastTimer = 0

/** 展示本次操作的提示，并清除上一条提示的关闭计时器。 */
export function notify(message: string, type: 'ok' | 'error' = 'ok') {
  notice.value = { message, type }
  clearTimeout(toastTimer)
  toastTimer = window.setTimeout(
    () => {
      notice.value = undefined
    },
    type === 'ok' ? 2800 : 5600,
  )
}
export const confirmation = shallowRef<{
  title: string
  message: string
  resolve: (value: boolean) => void
}>()

/** 打开全局确认框，返回用户的选择。调用方应在取消时立即结束后续写入。 */
export function confirmAction(title: string, message: string): Promise<boolean> {
  return new Promise((resolve) => {
    confirmation.value = { title, message, resolve }
  })
}

/** 关闭当前确认框，并将用户的决定交回等待中的操作。 */
export function answer(value: boolean) {
  confirmation.value?.resolve(value)
  confirmation.value = undefined
}

/** 写请求携带 CSRF 令牌。会话过期时回到登录界面，其他错误使用后端返回的业务提示。 */
async function request(path: string, method: string, body?: unknown) {
  const headers: Record<string, string> = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (method !== 'GET') headers['X-CSRF-TOKEN'] = session.token
  let res: Response
  try {
    // 例如传入 /loans，浏览器请求 /api/loans。开发时由 vite.config.ts 转给 Spring Boot。
    // same-origin 让同源请求带上会话 Cookie。登录身份保存在服务端，前端无需再提交经办人。
    res = await fetch('/api' + path, {
      method,
      headers,
      credentials: 'same-origin',
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error('连接不到服务，请检查网络和后端运行状态')
  }
  if (!res.ok) {
    const info = await res.json().catch(() => ({}))
    if (res.status === 401 && path !== '/auth/login') {
      session.user = null
      void refreshSession().catch(() => {})
    }
    if (res.status === 403 && path !== '/auth/session' && !session.user)
      void refreshSession().catch(() => {})
    throw new Error(info.message || '操作未完成，请重试（' + res.status + '）')
  }
  return res
}

/** 与后端 Result 对应，业务页面只需要读取成功时的 data。 */
type Result<T> =
  | { code: 200; status: 'success'; message: string; data: T }
  | { code: number; status: 'error'; message: string; data: null }

export async function api<T = void>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const res = await request(path, method, body)
  // 后端重启前，旧版接口可能直接返回业务数据或空正文。
  const text = await res.text()
  if (!text) return undefined as T
  const payload = JSON.parse(text)
  if (payload?.status !== 'success' && payload?.status !== 'error') return payload as T
  const result: Result<T> = payload
  if (result.status !== 'success' || result.code !== 200)
    throw new Error(result.message || '操作失败，请重试')
  return result.data
}

/** 按二进制文件下载 CSV 或 ZIP，下载后释放临时地址占用的内存。 */
export async function download(path: string, filename: string, body?: unknown) {
  const res = await request(path, body === undefined ? 'GET' : 'POST', body)
  const url = URL.createObjectURL(await res.blob())
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  window.setTimeout(() => URL.revokeObjectURL(url), 3000)
}

/** 登录、退出或修改账号后重新获取身份、时间及令牌，保持菜单和会话一致。 */
export async function refreshSession() {
  const data = await api<Session>('/auth/session')
  Object.assign(session, data)
}

/** 只在已登录时更新待办和逾期提醒数量。 */
export async function refreshInbox() {
  if (session.user) Object.assign(inbox, await api('/inbox'))
}

/** 集中捕获异步请求失败并提示用户。调用者需要区分失败返回的 undefined 与正常查询结果。 */
export async function run<T>(job: () => Promise<T>): Promise<T | undefined> {
  try {
    return await job()
  } catch (e) {
    notify(e instanceof Error ? e.message : '操作未完成，请稍后重试', 'error')
  }
}

/** 同一操作正在执行时忽略连续点击。后端仍通过事务、版本号和唯一约束保证并发安全。 */
export function useAction() {
  const busy = ref(false)
  async function execute(fn: () => Promise<unknown>) {
    if (busy.value) return
    busy.value = true
    try {
      await run(fn)
    } finally {
      busy.value = false
    }
  }
  return { busy, execute }
}

/** 把有效查询条件编码到地址栏，跳过空值，保留数字 0 和布尔值 false。 */
export function params(values: Record<string, unknown>) {
  const search = new URLSearchParams()
  for (const [k, v] of Object.entries(values)) if (v !== '' && v != null) search.set(k, String(v))
  return search.size ? '?' + search.toString() : ''
}

/** 通用分页与搜索。首次加载取第一页，输入停止 250 毫秒后再查询，较早请求的迟到结果会被忽略。 */
export function usePage<T>(path: string, query: () => Record<string, unknown>, size = 10) {
  const data = shallowRef<Page<T>>({ items: [], total: 0, page: 1, size })
  const loading = ref(true)
  // 每次请求都分配新的序号。输入框快速变化时，旧请求即使更晚返回也不能覆盖新结果。
  let generation = 0,
    timer = 0
  async function load(page = 1) {
    clearTimeout(timer)
    const id = ++generation
    loading.value = true
    try {
      const result = await run(() => api<Page<T>>(path + params({ ...query(), page, size })))
      if (id !== generation || !result) return
      // 删掉最后一页的最后一项后，自动回到仍有数据的一页。
      if (page > 1 && !result.items.length) {
        await load(Math.max(1, Math.ceil(result.total / size)))
        return
      }
      data.value = result
    } finally {
      if (id === generation) loading.value = false
    }
  }
  function search() {
    clearTimeout(timer)
    timer = window.setTimeout(() => {
      void load()
    }, 250)
  }
  onMounted(() => load())
  onBeforeUnmount(() => {
    clearTimeout(timer)
    generation++
  })
  return { data, loading, load, search }
}

/** 截取接口的本地日期，列表默认省略年份，历史记录可以选择保留年份。 */
export function dateText(s?: string | null, withYear = false) {
  if (!s) return '—'
  return s.slice(withYear ? 0 : 5, 10).replaceAll('-', '/')
}

/** 从本地日期时间中提取时分，不进行浏览器时区换算。 */
export function timeText(s?: string | null) {
  return s ? s.slice(11, 16) : '—'
}

/** 在审批和审计明细中同时展示完整日期和时分。 */
export function stamp(s?: string | null) {
  return s ? dateText(s, true) + ' ' + timeText(s) : '—'
}

/** 按自然日计算目标日期与书屋今天的差，负数表示日期已过。 */
export function dayDiff(date: string, base = session.today) {
  return Math.round((Date.parse(date.slice(0, 10)) - Date.parse(base.slice(0, 10))) / 86400000)
}

/** 近期活动使用“今天”或“明天”，其余场次直接显示日期和时间。 */
export function eventDate(starts: string) {
  const diff = dayDiff(starts)
  return (diff === 0 ? '今天' : diff === 1 ? '明天' : dateText(starts)) + ' ' + timeText(starts)
}

/** 按中文数字格式为馆藏册数等统计值添加分组符。 */
export function numberText(value: number) {
  return value.toLocaleString('zh-CN')
}

/** 以日期为单位预览借书和续借的应还日。最终日期由后端根据提交时的规则计算。 */
export function addDays(days: number, date = session.today) {
  return new Date(Date.parse(date.slice(0, 10)) + days * 86400000).toISOString().slice(0, 10)
}

/** 勾选结果存储为字符串，查看历史记录时翻译为“是”或“否”。 */
export function displayAnswer(value: string, type: string) {
  return type === 'checkbox' ? (value === 'true' ? '是' : '否') : value || '—'
}

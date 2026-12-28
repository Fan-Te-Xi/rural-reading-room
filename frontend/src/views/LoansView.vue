<script setup lang="ts">
/** 馆员的借阅管理和读者的“我的借阅”共用此页。读者模式请求专用接口，只取本人记录。 */
import { ref, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { BookPlus, BookCheck, Download, X } from '@lucide/vue'
import {
  api,
  session,
  can,
  addDays,
  dateText,
  dayDiff,
  download,
  notify,
  params,
  run,
  refreshInbox,
  useAction,
  usePage,
  confirmAction,
} from '../api'
import type { Loan, Settings } from '../types'
import PageTitle from '../components/PageTitle.vue'
import SearchBox from '../components/SearchBox.vue'
import EmptyState from '../components/EmptyState.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'
import BookCover from '../components/BookCover.vue'
import CheckoutDialog from '../components/CheckoutDialog.vue'
import ReturnDialog from '../components/ReturnDialog.vue'
const route = useRoute()
// 两个入口共用展示逻辑。读者模式调用 /self/loans，后端从会话获取读者编号。
const self = route.path === '/mine'
const q = ref(String(route.query.q || ''))
const memberId = ref(route.query.memberId ? Number(route.query.memberId) : undefined)
const state = ref(String(route.query.state || 'all'))
const rules = ref<Settings>()
const dialog = ref('')
const selected = ref<Loan>()
const barcode = ref(String(route.query.barcode || ''))
const card = ref(String(route.query.card || ''))
const query = () => ({ q: self ? undefined : q.value, state: state.value, memberId: memberId.value })
// “我的借阅”和馆员台账复用这张表。读者接口由后端根据登录身份限定数据范围。
const { data, loading, load, search } = usePage<Loan>(self ? '/self/loans' : '/loans', query)
const { busy, execute } = useAction()
const tabs = [
  ['all', '全部'],
  ['active', '在借'],
  ['due', '今日到期'],
  ['overdue', '已逾期'],
  ['returned', '已归还'],
]
watch(q, search)
watch([state, memberId], () => load())

/** 关闭弹窗并清除馆藏码和证号，避免将上一次的读者带入下一笔借阅。 */
function close() {
  dialog.value = ''
  selected.value = undefined
  barcode.value = ''
  card.value = ''
}

/** 列表点击归还时带入借阅单，从快捷入口打开时由馆员扫描或选择记录。 */
function returning(loan?: Loan) {
  selected.value = loan
  dialog.value = 'return'
}

/** 借还完成后刷新列表和提醒。新借出记录在第一页，归还时保留原页码。 */
async function done() {
  // close() 会清空弹窗类型，先记下这次是在借书还是还书，再决定列表要跳到哪一页。
  const borrowed = dialog.value === 'borrow'
  close()
  if (borrowed) {
    q.value = ''
    state.value = 'all'
    memberId.value = undefined
  }
  await Promise.all([load(borrowed ? 1 : data.value.page), run(refreshInbox)])
}

/** 预览时从原应还日加上借期，提交当前已续借次数，后端据此识别重复请求。 */
async function renew(l: Loan) {
  if (!rules.value) return
  const nextDate = addDays(rules.value.loanDays, l.dueDate)
  if (
    !(await confirmAction(
      '确认续借',
      '《' + l.title + '》将续借 ' + rules.value.loanDays + ' 天，新应还日期为 ' + nextDate + '。',
    ))
  )
    return
  void execute(async () => {
    // 例如第 773 笔借单首次续借，路径为 /loans/773/renew，请求体为 { renewed: 0 }。
    await api('/loans/' + l.id + '/renew', 'POST', { renewed: l.renewed })
    notify('续借成功，新应还日 ' + nextDate)
    await load(data.value.page)
  })
}

/** 导出与当前筛选条件一致的借阅记录，数据范围不局限于当前页。 */
function exportList() {
  void execute(() => download('/loans/export' + params(query()), '借阅记录-' + session.today + '.csv'))
}
onMounted(() => {
  void run(async () => {
    rules.value = await api<Settings>('/settings')
    if (!self && can('loan.edit')) {
      if (route.query.action === 'borrow') dialog.value = 'borrow'
      if (route.query.action === 'return') returning()
    }
  })
})
</script>
<template>
  <PageTitle
    :title="self ? '我的借阅' : '借阅管理'"
    :subtitle="
      rules
        ? '借期 ' +
          rules.loanDays +
          ' 天 · 每人最多在借 ' +
          rules.loanLimit +
          ' 册 · 可续借 ' +
          rules.renewLimit +
          ' 次'
        : ''
    "
  >
    <button v-if="!self && can('report.export')" class="btn" :disabled="busy" @click="exportList">
      <Download />导出记录
    </button>
    <template v-if="!self && can('loan.edit')">
      <button class="btn" @click="returning()"><BookCheck />办理还书</button>
      <button class="btn primary" :disabled="!rules" @click="dialog = 'borrow'">
        <BookPlus />借书登记
      </button>
    </template>
  </PageTitle>
  <section class="panel">
    <div class="toolbar">
      <SearchBox v-if="!self" v-model="q" placeholder="书名、馆藏码、读者姓名或借阅证号" />
      <button v-if="memberId" class="btn small-btn tinted" @click="memberId = undefined">
        {{ route.query.reader }}<X />
      </button>
      <div class="tabs" :style="self ? { marginLeft: '0' } : {}">
        <button v-for="[k, v] in tabs" :key="k" @click="state = k" :class="{ active: state === k }">
          {{ v }}
        </button>
      </div>
    </div>
    <div class="table-scroll">
      <table class="records">
        <thead>
          <tr>
            <th>图书 / 馆藏码</th>
            <th v-if="!self">读者 / 证号</th>
            <th>借出日期</th>
            <th>应还日期</th>
            <th>续借</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="l in data.items" :key="l.id">
            <td>
              <div class="flex">
                <BookCover :title="l.title" />
                <div class="text-2">
                  <div class="title-cell">{{ l.title }}</div>
                  <small>{{ l.barcode }}</small>
                </div>
              </div>
            </td>
            <td v-if="!self" data-label="读者">
              {{ l.name }}<small>{{ l.cardNo }}</small>
            </td>
            <td data-label="借出">{{ dateText(l.borrowedAt, true) }}</td>
            <td data-label="应还">
              <span :class="{ danger: l.state === 'OVERDUE' }">{{ dateText(l.dueDate, true) }}</span>
              <small class="danger" v-if="l.state === 'OVERDUE'">逾期 {{ -dayDiff(l.dueDate) }} 天</small>
              <small v-if="l.state === 'BORROWED' && dayDiff(l.dueDate) === 0" class="warn">今天到期</small>
            </td>
            <td data-label="已续借">{{ l.renewed }} 次</td>
            <td data-label="状态"><Status :state="l.state" /></td>
            <td>
              <div class="actions" v-if="!l.returnedAt">
                <button v-if="!self && can('loan.edit')" class="link" @click="returning(l)">归还</button>
                <button
                  v-if="
                    (self || can('loan.edit')) &&
                    l.state === 'BORROWED' &&
                    rules &&
                    l.renewed < rules.renewLimit
                  "
                  class="link"
                  :disabled="busy"
                  @click="renew(l)"
                >
                  续借
                </button>
                <small v-else-if="self">{{ l.state === 'OVERDUE' ? '请到书屋归还' : '不可再续借' }}</small>
                <span v-else-if="!can('loan.edit')" class="muted">—</span>
              </div>
              <small v-else>{{ dateText(l.returnedAt, true) }} 归还</small>
            </td>
          </tr>
        </tbody>
      </table>
      <EmptyState v-if="!data.items.length" :loading="loading" message="暂无匹配的借阅记录" />
    </div>
    <Pager :data="data" @change="load" />
  </section>
  <CheckoutDialog
    v-if="dialog === 'borrow' && rules"
    :rules="rules"
    :card="card"
    :barcode="barcode"
    @close="close"
    @done="done"
  />
  <ReturnDialog v-if="dialog === 'return'" :initial="q" :loan="selected" @close="close" @done="done" />
</template>

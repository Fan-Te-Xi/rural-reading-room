<script setup lang="ts">
/** 借书登记弹窗。先选读者，再选书目和具体馆藏码，最终调用后端 LoanController.borrow 办理借出。 */
import { computed, ref, watch, onMounted } from 'vue'
import { CalendarDays, ChevronRight, ScanLine } from '@lucide/vue'
import { api, run, notify, useAction, usePage, addDays, session } from '../api'
import type { Book, Loan, Member, Settings } from '../types'
import Modal from './Modal.vue'
import MemberPicker from './MemberPicker.vue'
import BookCover from './BookCover.vue'
import SearchBox from './SearchBox.vue'
import EmptyState from './EmptyState.vue'
// 父页面把借阅规则传进来。card、barcode 是从读者页或馆藏页带过来的可选信息。
const props = defineProps<{ rules: Settings; card?: string; barcode?: string }>()
const emit = defineEmits<{ close: []; done: [loan: Loan] }>()
// ref 保存页面上会变化的值。member 是读者，selected 是书目，code 才是手里这一本书的条码。
const member = ref<Member>()
const selected = ref<Book>()
const code = ref('')
const q = ref(props.barcode || '')
const { busy, execute } = useAction()
const { data, loading, search } = usePage<Book>('/books', () => ({ q: q.value, available: true }), 4)
// 下拉框只列出在架复本。提交后，服务端会再次检查，防止别的窗口先借走它。
const free = computed(() => selected.value?.copies?.filter((c) => c.state === 'AVAILABLE') || [])
// 即时提示借阅上限或逾期限制，减少反复提交。后端负责最终校验。
const blocked = computed(
  () =>
    member.value &&
    (member.value.borrowed >= props.rules.loanLimit
      ? '借阅数量已达上限'
      : member.value.overdue && props.rules.blockOverdue
        ? '请先归还逾期图书'
        : ''),
)
// 搜索框的文字变化时，重新查书。此时还没有办理借出。
watch(q, search)

/** 读取该书目的全部复本。扫码精确命中时使用指定册，避免把同名的另一册借出去。 */
async function pick(b: Book) {
  await run(async () => {
    const result = await api<Book>('/books/' + b.id)
    const candidate = q.value.trim().toUpperCase()
    const exact = result.copies?.find((c) => c.barcode === candidate)
    if (exact && exact.state !== 'AVAILABLE') throw new Error('所选馆藏码目前不可借')
    selected.value = result
    code.value = exact?.barcode || free.value[0]?.barcode || ''
  })
}

/** 搜索结果仅有一个书目时，允许回车进入该书目的复本选择，仍需人工确认借出。 */
function selectOnly() {
  if (data.value.items.length === 1) void pick(data.value.items[0])
}
onMounted(() => {
  if (props.barcode) {
    const stop = watch(data, () => {
      stop()
      selectOnly()
    })
  }
})

/** 把读者证号 cardNo 和实物馆藏码 barcode 发往 POST /api/loans。成功后显示后端计算的应还日期，并通知父页面刷新。 */
function save() {
  if (!member.value || !code.value || blocked.value) return
  void execute(async () => {
    // api.ts 会在路径前加 /api。这里只发两个编号，经办人和应还日由后端确定。
    // await 等待 LoanController.borrow 的响应。请求失败时不会执行下面的成功提示。
    const result = await api<Loan>('/loans', 'POST', { cardNo: member.value!.cardNo, barcode: code.value })
    notify('已借出《' + result.title + '》，请于 ' + result.dueDate + ' 前归还')
    // 通知 LoansView.vue 的 @done 处理函数关闭弹窗、刷新借阅列表。
    emit('done', result)
  })
}

/** 更换书目时同时清空馆藏码与关键词，保留已经核对过的读者。 */
function resetBook() {
  selected.value = undefined
  code.value = ''
  q.value = ''
}
</script>
<template>
  <Modal title="借书登记" @close="emit('close')">
    <div class="stack">
      <div class="stack compact">
        <h3>选择读者</h3>
        <MemberPicker v-model="member" :initial="card" hide-default />
        <small v-if="blocked" class="danger">{{ blocked }}</small>
      </div>
      <div class="stack compact">
        <h3>选择图书</h3>
        <template v-if="selected">
          <div class="pick-item">
            <BookCover :title="selected.title" />
            <div class="grow">
              <b>{{ selected.title }}</b> <small>{{ selected.author }} · {{ selected.shelf }}</small>
            </div>
            <button
              class="link"
              @click="resetBook"
            >
              更换
            </button>
          </div>
          <label
            ><span class="inline"><ScanLine />馆藏码</span>
            <select v-model="code" required>
              <option v-for="copy in free" :key="copy.id">{{ copy.barcode }}</option>
            </select>
            <small>请与书上的馆藏码核对，确保借出对应的这一册。</small>
          </label>
        </template>
        <template v-else>
          <SearchBox
            v-model="q"
            placeholder="扫描馆藏码或输入书名、ISBN"
            @keydown.enter.prevent="selectOnly"
          />
          <div class="pick-list" v-if="q">
            <button v-for="book in data.items" :key="book.id" @click="pick(book)">
              <BookCover :title="book.title" />
              <div class="grow">
                <b>{{ book.title }}</b
                ><small>{{ book.author }} · {{ book.shelf }}</small>
              </div>
              <span class="tag green">可借 {{ book.available }}</span
              ><ChevronRight />
            </button>
            <EmptyState
              v-if="!data.items.length"
              :loading="loading"
              message="未找到可借图书，请核对馆藏码或书名"
            />
          </div>
        </template>
      </div>
      <div class="hint">
        <div class="inline">
          <CalendarDays />应还日期 <b>{{ addDays(rules.loanDays, session.today) }}</b>
        </div>
        <div>
          借期 {{ rules.loanDays }} 天 · 每位读者最多借 {{ rules.loanLimit }} 册 · 最多续借
          {{ rules.renewLimit }} 次
        </div>
      </div>
    </div>
    <template #footer>
      <button class="btn" @click="emit('close')">取消</button>
      <button class="btn primary" :disabled="busy || !code || !member || !!blocked" @click="save">
        确认借出
      </button>
    </template>
  </Modal>
</template>

<script setup lang="ts">
/** 服务台还书弹窗。通过馆藏码查找尚未归还的借阅单，也可从台账直接带入已选择的一笔记录。 */
import { ref, watch } from 'vue'
import { api, notify, useAction, usePage } from '../api'
import type { Loan } from '../types'
import BookCover from './BookCover.vue'
import SearchBox from './SearchBox.vue'
import Modal from './Modal.vue'
import EmptyState from './EmptyState.vue'
import Status from './Status.vue'
import Pager from './Pager.vue'
const props = defineProps<{ initial?: string; loan?: Loan }>()
const emit = defineEmits<{ close: []; done: [loan: Loan] }>()
const q = ref(props.initial || props.loan?.barcode || '')
const selected = ref(props.loan)
const { busy, execute } = useAction()
const { data, loading, search, load } = usePage<Loan>('/loans', () => ({ q: q.value, state: 'active' }), 5)
watch(q, search)
watch(data, (page) => {
  if (q.value) selected.value = page.items.find((i) => i.barcode === q.value.toUpperCase().trim())
})

/** 按借阅单 id 发起归还。后端确认归还后提示书架位置，再通知父页面更新库存与提醒。 */
function giveBack() {
  if (!selected.value) return
  void execute(async () => {
    // 归还用借单号定位这一次借阅。同一册书可以先后借给多人，不能按书名直接归还。
    const loan = await api<Loan>('/loans/' + selected.value!.id + '/return', 'POST')
    notify('已归还《' + loan.title + '》，请放回 ' + loan.shelf)
    emit('done', loan)
  })
}

/** 清空上次查询与选中项，重新定位待归还的借阅单。 */
function resetLoan() {
  q.value = ''
  selected.value = undefined
}
</script>
<template>
  <Modal title="办理还书" @close="emit('close')">
    <div class="stack">
      <template v-if="selected">
        <div class="dialog-title">
          <BookCover :title="selected.title" />
          <div class="grow">
            <h3>{{ selected.title }}</h3>
            <p>{{ selected.author }} · {{ selected.barcode }}</p>
          </div>
          <Status :state="selected.state" />
        </div>
        <dl class="detail-grid">
          <div>
            <dt>借阅读者</dt>
            <dd>{{ selected.name }}</dd>
          </div>
          <div>
            <dt>借阅证号</dt>
            <dd>{{ selected.cardNo }}</dd>
          </div>
          <div>
            <dt>借出日期</dt>
            <dd>{{ selected.borrowedAt.slice(0, 10) }}</dd>
          </div>
          <div>
            <dt>应还日期</dt>
            <dd>{{ selected.dueDate }}</dd>
          </div>
        </dl>
        <p class="hint">归还后此册将恢复可借，请将图书放回 {{ selected.shelf }}。</p>
      </template>
      <template v-else>
        <SearchBox v-model="q" placeholder="扫描馆藏码，或搜索书名、读者姓名、证号" />
        <div class="pick-list">
          <button v-for="loan in data.items" :key="loan.id" @click="selected = loan">
            <BookCover :title="loan.title" />
            <div class="grow">
              <b>{{ loan.title }}</b
              ><small>{{ loan.name }} · {{ loan.barcode }}</small>
            </div>
            <Status :state="loan.state" />
          </button>
          <EmptyState v-if="!data.items.length" :loading="loading" message="未找到未归还的借阅记录" />
        </div>
        <Pager v-if="data.total > data.size" :data="data" @change="load" />
      </template>
    </div>
    <template #footer>
      <button
        class="btn"
        v-if="selected"
        @click="resetLoan"
      >
        重新选择
      </button>
      <button class="btn" v-else @click="emit('close')">取消</button>
      <button class="btn primary" :disabled="!selected || busy" @click="giveBack">确认归还</button>
    </template>
  </Modal>
</template>

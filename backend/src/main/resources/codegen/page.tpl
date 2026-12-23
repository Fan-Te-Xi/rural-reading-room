<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { api, notify, run, confirmAction } from '../api'
import type { Field, Page } from '../types'
import Modal from '../components/Modal.vue'
import FormFields from '../components/FormFields.vue'
import Pager from '../components/Pager.vue'

interface Item { id: number; rev: number; answers: Record<string,string> }

const title = @@title@@
const fields: Field[] = @@fields@@
const path = '/generated/@@module@@'
const rows = ref<Page<Item>>({items: [], total: 0, page: 1, size: 10})
const current = ref<Item>()
const busy = ref(false)

async function load(page = 1) {
  rows.value = await api<Page<Item>>(path + '?page=' + page)
}
function open(item?: Item) {
  current.value = item ? { ...item, answers: {...item.answers} } : {id: 0, rev: 0, answers: {}}
}
async function save() {
  const row = current.value
  if (!row || busy.value) return
  busy.value = true
  try {
    await run(async () => {
      await api(path + (row.id ? '/' + row.id : ''), row.id ? 'PUT' : 'POST', {rev: row.rev, answers: row.answers})
      current.value = undefined
      notify('保存成功')
      await load(row.id ? rows.value.page : 1)
    })
  } finally { busy.value = false }
}
async function remove(row: Item) {
  if (!await confirmAction('删除记录', '确认删除第 ' + row.id + ' 条记录？删除后无法恢复。')) return
  await run(async () => {
    await api(path + '/' + row.id + '?rev=' + row.rev, 'DELETE')
    await load(rows.value.items.length === 1 ? Math.max(1,rows.value.page-1) : rows.value.page)
  })
}
onMounted(() => run(() => load()))
</script>

<template>
  <section class="panel">
    <div class="panel-head"><h2>{{ title }}</h2><button class="btn primary" @click="open()">新增记录</button></div>
    <div class="table-scroll">
      <table><thead><tr><th v-for="field in fields" :key="field.key">{{ field.label }}</th><th>操作</th></tr></thead>
        <tbody><tr v-for="row in rows.items" :key="row.id">
          <td v-for="field in fields" :key="field.key">{{ row.answers[field.key] || '—' }}</td>
          <td><button class="link" @click="open(row)">编辑</button> <button class="link danger" @click="remove(row)">删除</button></td>
        </tr></tbody>
      </table>
      <p v-if="!rows.total" class="empty">暂无记录</p>
    </div>
    <Pager :data="rows" @change="p => run(() => load(p))" />
  </section>
  <Modal v-if="current" :title="title" @close="current=undefined">
    <form class="stack" @submit.prevent="save">
      <FormFields v-model="current.answers" :fields="fields"/>
      <button class="btn primary" :disabled="busy">保存</button>
    </form>
  </Modal>
</template>

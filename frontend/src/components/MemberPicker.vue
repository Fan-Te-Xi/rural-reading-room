<script setup lang="ts">
/** 供借书、报名和账号绑定使用的读者选择框。仅查询启用中的借阅证，选定后返回整条读者档案。 */
import { onMounted, ref, watch } from 'vue'
import { ChevronRight } from '@lucide/vue'
import { usePage } from '../api'
import type { Member } from '../types'
import SearchBox from './SearchBox.vue'
import EmptyState from './EmptyState.vue'

const picked = defineModel<Member>()
const props = defineProps<{ initial?: string; hideDefault?: boolean }>()
const q = ref(props.initial || '')
const { data, loading, search } = usePage<Member>('/members', () => ({ q: q.value, state: 'active' }), 5)
watch(q, search)
let first = true
watch(data, (page) => {
  const exact = page.items.find((m) => m.cardNo === q.value.trim().toUpperCase())
  if (first && props.initial && exact) picked.value = exact
  first = false
})

/** 按完整证号识别读者，避免仅凭相似姓名误选。候选列表允许馆员人工核对。 */
function chooseExact() {
  const exact = data.value.items.find((m) => m.cardNo === q.value.trim().toUpperCase())
  if (exact) picked.value = exact
}
onMounted(() => {
  if (picked.value) first = false
})

/** 取消当前读者选择，并清空旧证号以便再次扫码。 */
function resetMember() {
  picked.value = undefined
  q.value = ''
}
</script>
<template>
  <div v-if="picked" class="pick-item">
    <span class="letters">{{ picked.name[0] }}</span>
    <div>
      <b>{{ picked.name }}</b
      ><small
        >{{ picked.cardNo }} · 在借 {{ picked.borrowed }} 册<span class="danger" v-if="picked.overdue">
          · 逾期 {{ picked.overdue }} 册</span
        ></small
      >
    </div>
    <button
      class="link"
      type="button"
      @click="resetMember"
    >
      更换
    </button>
  </div>
  <template v-else>
    <SearchBox v-model="q" placeholder="输入读者姓名或借阅证号" @keydown.enter.prevent="chooseExact" />
    <div v-if="q || !hideDefault" class="pick-list">
      <button type="button" v-for="m in data.items" :key="m.id" @click="picked = m">
        <span class="letters" :class="'c' + (m.id % 4)">{{ m.name[0] }}</span>
        <div class="grow">
          <b>{{ m.name }}</b
          ><small>{{ m.cardNo }} · {{ m.village || '未填村落' }}</small>
        </div>
        <small :class="{ danger: m.overdue }"
          >{{ m.overdue ? '逾期 ' + m.overdue : '在借 ' + m.borrowed }} 册</small
        ><ChevronRight />
      </button>
      <EmptyState v-if="!data.items.length" :loading="loading" message="未找到正常状态的借阅证" />
    </div>
  </template>
</template>

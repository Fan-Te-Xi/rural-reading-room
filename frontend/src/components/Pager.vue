<script setup lang="ts">
/** 通用分页条。从总记录数和每页条数计算页数，向父页面发送目标页码，实际请求由父页面发起。 */
import { computed } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
const props = defineProps<{ data: { total: number; page: number; size: number } }>()
defineEmits<{ change: [page: number] }>()
const total = computed(() => Math.max(1, Math.ceil(props.data.total / props.data.size)))
const numbers = computed(() => {
  const start = Math.max(1, Math.min(total.value - 4, props.data.page - 2))
  return Array.from({ length: Math.min(5, total.value) }, (_, i) => start + i)
})
</script>
<template>
  <div class="pager">
    <span>共 {{ data.total }} 条</span>
    <button
      class="page"
      aria-label="上一页"
      :disabled="data.page === 1"
      @click="$emit('change', data.page - 1)"
    >
      <ChevronLeft />
    </button>
    <button
      class="page"
      v-for="p in numbers"
      :class="{ current: data.page === p }"
      :aria-current="p === data.page ? 'page' : undefined"
      :key="p"
      @click="$emit('change', p)"
    >
      {{ p }}
    </button>
    <button
      class="page"
      aria-label="下一页"
      :disabled="data.page >= total"
      @click="$emit('change', data.page + 1)"
    >
      <ChevronRight />
    </button>
  </div>
</template>

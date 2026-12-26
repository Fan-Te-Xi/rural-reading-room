<script setup lang="ts">
/** 统一展示列表无数据或没有匹配项时的提示。调用方可通过插槽补充下一步操作。 */
import { Inbox } from '@lucide/vue'
defineProps<{ loading?: boolean; message?: string }>()
</script>
<template>
  <div class="empty">
    <span v-if="loading" class="spinner"></span>
    <template v-else
      ><Inbox /><span>{{ message || '暂无符合条件的记录' }}</span
      ><slot
    /></template>
  </div>
</template>

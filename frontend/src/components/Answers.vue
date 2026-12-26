<script setup lang="ts">
/** 按提交时保存的字段快照展示历史答案。即使以后调整表单顺序，也能用原字段代码找到对应的值。 */
import type { Field } from '../types'
import { displayAnswer } from '../api'
defineProps<{ fields: Field[]; answers: Record<string, string> }>()
</script>
<template>
  <dl class="detail-grid">
    <div v-for="f in fields" :key="f.key" :class="{ 'span-2': f.type === 'textarea' }">
      <dt>{{ f.label }}</dt>
      <dd>{{ displayAnswer(answers[f.key], f.type) }}</dd>
    </div>
  </dl>
</template>

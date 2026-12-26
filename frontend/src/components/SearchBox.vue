<script setup lang="ts">
/** 通用关键词输入框。通过双向绑定把输入交给父页面，具体搜索条件和请求频率由父页面控制。 */
import { Search, X } from '@lucide/vue'
const value = defineModel<string>({ required: true })
defineProps<{ placeholder: string }>()
</script>
<template>
  <div class="search">
    <Search /><input
      type="text"
      :placeholder="placeholder"
      :aria-label="placeholder"
      v-model="value"
      maxlength="120"
    />
    <button v-if="value" type="button" aria-label="清空搜索" @click="value = ''"><X /></button>
  </div>
</template>

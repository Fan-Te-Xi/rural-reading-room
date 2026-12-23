<script setup lang="ts">
import { Search,X } from '@lucide/vue'
const value=defineModel<string>({required:true})
defineProps<{placeholder:string}>()
</script>
<template>
  <div class="search">
    <Search/><input type="text" :placeholder="placeholder" :aria-label="placeholder" v-model="value" maxlength="120" />
    <button v-if="value" type="button" aria-label="清空搜索" @click="value=''"><X/></button>
  </div>
</template>

<script setup lang="ts">
import { Inbox } from '@lucide/vue'
defineProps<{loading?:boolean;message?:string}>()
</script>
<template>
<div class="empty">
  <span v-if="loading" class="spinner"></span>
  <template v-else><Inbox/><span>{{message||'暂无符合条件的记录'}}</span><slot/></template>
</div>
</template>

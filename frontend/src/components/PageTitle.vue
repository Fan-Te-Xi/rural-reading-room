<script setup lang="ts">
/** 页面标题与说明。右侧插槽由各业务页面放置新建、导出等操作，权限也由业务页面判断。 */
defineProps<{ title: string; subtitle?: string }>()
</script>
<template>
  <div class="page-title">
    <div>
      <h1>{{ title }}</h1>
      <p v-if="subtitle">{{ subtitle }}</p>
    </div>
    <div v-if="$slots.default" class="actions"><slot /></div>
  </div>
</template>

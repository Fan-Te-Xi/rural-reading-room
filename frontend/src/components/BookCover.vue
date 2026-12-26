<script setup lang="ts">
/** 根据书名计算稳定的配色，为没有封面图片的图书提供本地占位封面。馆藏识别仍以馆藏码为准。 */
import { computed } from 'vue'
const props = defineProps<{ title: string }>()
const palettes = [
  ['#73a390', '#175c4f', '#faf1be'],
  ['#daae62', '#a54f32', '#fff2d1'],
  ['#87aec0', '#314e6f', '#fff2c4'],
  ['#c69075', '#763d3a', '#ffe6b4'],
  ['#a9b56e', '#4c6b40', '#faf1bf'],
  ['#957a8e', '#514560', '#fdeab9'],
]
const key = computed(() => Array.from(props.title).reduce((sum, c) => sum + c.charCodeAt(0), 0))
const colors = computed(() => palettes[key.value % palettes.length])
</script>
<template>
  <span class="cover" aria-hidden="true" :style="{ background: colors[0] }">
    <svg viewBox="0 0 42 56" preserveAspectRatio="none">
      <circle :cx="key % 2 ? 28 : 13" :cy="key % 3 ? 32 : 26" r="7" :fill="colors[2]" />
      <path :fill="colors[1]" opacity=".56" d="M0 39Q10 28 21 37T42 31V56H0Z" />
      <path
        :fill="colors[1]"
        :d="key % 2 ? 'M0 34Q13 39 19 44T42 36V56H0Z' : 'M0 44l9-2 9-10 4 4 4-4 16 12v12H0Z'"
      />
      <path d="M18 48h11m-10 3h9" stroke="white" opacity=".5" stroke-width="1" />
    </svg>
    <span>{{ title.slice(0, 6) }}</span>
  </span>
</template>

<script setup lang="ts">
import type {Field} from '../types'
import {displayAnswer} from '../api'
defineProps<{fields:Field[];answers:Record<string,string>}>()
</script>
<template>
<dl class="detail-grid">
  <div v-for="f in fields" :key="f.key" :class="{'span-2':f.type==='textarea'}">
    <dt>{{f.label}}</dt><dd>{{displayAnswer(answers[f.key],f.type)}}</dd>
  </div>
</dl>
</template>

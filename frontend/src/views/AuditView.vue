<script setup lang="ts">
/** 操作日志。按关键词分页检索操作人、动作和目标，方便核对入库、借还和权限调整。此页只读。 */
import { ref, watch } from 'vue'
import { RefreshCw } from '@lucide/vue'
import { stamp, usePage } from '../api'
import type { Audit } from '../types'
import PageTitle from '../components/PageTitle.vue'
import EmptyState from '../components/EmptyState.vue'
import SearchBox from '../components/SearchBox.vue'
import Pager from '../components/Pager.vue'
const q = ref('')
const { data, loading, load, search } = usePage<Audit>('/admin/audit', () => ({ q: q.value }), 12)
watch(q, search)
</script>
<template>
  <PageTitle title="操作日志" subtitle="按时间倒序查看账号登录、业务变更、审批与导出记录">
    <button class="btn" @click="load()"><RefreshCw />刷新</button>
  </PageTitle>
  <section class="panel">
    <div class="toolbar"><SearchBox v-model="q" placeholder="搜索操作人、操作内容或对象" /></div>
    <div class="table-scroll">
      <table class="records">
        <thead>
          <tr>
            <th>操作类型</th>
            <th>操作人</th>
            <th>操作对象</th>
            <th>时间</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in data.items" :key="r.id">
            <td>
              <span class="tag green">{{ r.operation }}</span>
            </td>
            <td data-label="操作人">{{ r.actorName }}</td>
            <td data-label="操作对象">
              <div class="wrap-text">{{ r.target }}</div>
            </td>
            <td data-label="时间">{{ stamp(r.createdAt) }}:{{ r.createdAt.slice(17, 19) }}</td>
          </tr>
        </tbody>
      </table>
      <EmptyState v-if="!data.total" :loading="loading" />
    </div>
    <Pager :data="data" @change="load" />
  </section>
</template>

<script setup lang="ts">
/** 书屋设置。这里修改的是统一规则，已经生成的借阅单仍保留原应还日期。 */
import { onMounted, ref } from 'vue'
import { Save, BookOpen, Info } from '@lucide/vue'
import { api, notify, refreshSession, run, useAction } from '../api'
import type { Settings } from '../types'
import PageTitle from '../components/PageTitle.vue'
const draft = ref<Settings>()
const { busy, execute } = useAction()
onMounted(() =>
  run(async () => {
    draft.value = await api<Settings>('/settings')
  }),
)

/** 仅提交允许修改的字段与当前版本，保存后刷新会话中的书屋名称。 */
function save() {
  if (!draft.value) return
  const { roomName, loanDays, loanLimit, renewLimit, blockOverdue, rev } = draft.value
  void execute(async () => {
    draft.value = await api<Settings>('/settings', 'PUT', {
      roomName,
      loanDays,
      loanLimit,
      renewLimit,
      blockOverdue,
      rev,
    })
    await refreshSession()
    notify('书屋设置已保存')
  })
}
</script>
<template>
  <PageTitle title="书屋设置" subtitle="维护书屋名称，统一服务台与读者端的借阅规则" />
  <div class="editor-grid" v-if="draft">
    <form class="stack panel padded" @submit.prevent="save">
      <h2 class="inline"><BookOpen />基本信息与借阅规则</h2>
      <label>书屋名称<input maxlength="60" required v-model.trim="draft.roomName" /></label>
      <div class="form-grid">
        <label
          >单次借阅天数<input type="number" min="1" max="365" required v-model.number="draft.loanDays"
        /></label>
        <label
          >每人最多在借册数<input type="number" min="1" max="50" required v-model.number="draft.loanLimit"
        /></label>
        <label
          >每册最多续借次数<input
            type="number"
            min="0"
            max="10"
            required
            v-model.number="draft.renewLimit"
          /><small>设为 0 时不允许续借</small></label
        >
      </div>
      <label class="check"
        ><input type="checkbox" v-model="draft.blockOverdue" />有逾期未还图书时暂停借书与续借</label
      >
      <div class="form-actions">
        <button class="btn primary" :disabled="busy"><Save />保存设置</button>
      </div>
    </form>
    <aside class="panel padded stack">
      <h2 class="inline"><Info />规则说明</h2>
      <p>
        每位读者可同时借阅 <b>{{ draft.loanLimit }}</b> 册。借期
        <b>{{ draft.loanDays }}</b> 天，每册最多续借 <b>{{ draft.renewLimit }}</b> 次。
      </p>
      <p class="muted">
        续借从原应还日顺延一个借期。应还日当天仍可归还，次日起标记为逾期。已逾期的这册图书不能续借。
      </p>
      <div class="hint">新规则在保存后生效，已有借阅记录的应还日期不会自动改变。</div>
    </aside>
  </div>
</template>

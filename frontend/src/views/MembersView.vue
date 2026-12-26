<script setup lang="ts">
/** 读者档案与办证。读者即使没有系统账号，也可以由馆员凭证办理借阅。 */
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { UserRoundPlus } from '@lucide/vue'
import type { Member } from '../types'
import { api, can, params, notify, useAction, usePage, dateText, confirmAction } from '../api'
import PageTitle from '../components/PageTitle.vue'
import SearchBox from '../components/SearchBox.vue'
import EmptyState from '../components/EmptyState.vue'
import Pager from '../components/Pager.vue'
import Modal from '../components/Modal.vue'
import Status from '../components/Status.vue'
const route = useRoute()
const q = ref(String(route.query.q || ''))
const state = ref(String(route.query.state || 'all'))
const { data, loading, load, search } = usePage<Member>('/members', () => ({
  q: q.value,
  state: state.value,
}))
watch(q, search)
watch(state, () => load())
const { busy, execute } = useAction()
const modal = ref(false)
const current = ref<Member>()
const blank = () => ({ cardNo: '', name: '', phone: '', village: '', active: true, rev: 0 })
const form = ref(blank())

/** 为办证或资料修改准备独立表单，证号与系统内部读者编号分开管理。 */
function edit(m?: Member) {
  current.value = m
  form.value = m
    ? { cardNo: m.cardNo, name: m.name, phone: m.phone, village: m.village, active: m.active, rev: m.rev }
    : blank()
  modal.value = true
}

/** 提交资料与启用状态。编辑时携带版本号，保存后重新获取在借和逾期统计。 */
async function save() {
  if (
    current.value?.active &&
    !form.value.active &&
    !(await confirmAction(
      '停用借阅证',
      '停用后该读者将无法借书、续借、报名或登录绑定的读者账号，仍可由馆员办理归还。',
    ))
  )
    return
  void execute(async () => {
    const id = current.value?.id
    const result = await api<Member>(id ? '/members/' + id : '/members', id ? 'PUT' : 'POST', form.value)
    modal.value = false
    if (!id) {
      q.value = ''
      state.value = 'all'
    }
    notify(id ? '读者信息已更新' : '办证成功 · ' + result.cardNo)
    await load(id ? data.value.page : 1)
  })
}
</script>
<template>
  <PageTitle title="读者管理" subtitle="管理借阅证、读者档案和借阅状态">
    <button v-if="can('member.edit')" class="btn primary" @click="edit()"><UserRoundPlus />读者办证</button>
  </PageTitle>
  <section class="panel">
    <div class="toolbar">
      <SearchBox v-model="q" placeholder="读者姓名、借阅证号或联系电话" />
      <div class="tabs">
        <button
          v-for="[k, v] in [
            ['all', '全部读者'],
            ['active', '正常'],
            ['disabled', '已停用'],
          ]"
          :key="k"
          @click="state = k"
          :class="{ active: state === k }"
        >
          {{ v }}
        </button>
      </div>
    </div>
    <div class="table-scroll">
      <table class="records">
        <thead>
          <tr>
            <th>读者 / 证号</th>
            <th>所在村落</th>
            <th>办证日期</th>
            <th>在借 / 逾期</th>
            <th>证件状态</th>
            <th v-if="can('member.edit') || can('loan.read')">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="m in data.items" :key="m.id">
            <td>
              <div class="flex">
                <span class="letters" :class="'c' + (m.id % 4)">{{ m.name[0] }}</span>
                <div class="text-2">
                  <b>{{ m.name }}</b
                  ><small>{{ m.cardNo }}{{ m.phone ? ' · ' + m.phone : '' }}</small>
                </div>
              </div>
            </td>
            <td data-label="所在村落">{{ m.village || '—' }}</td>
            <td data-label="办证日期">{{ dateText(m.joinedOn, true) }}</td>
            <td data-label="在借 / 逾期">
              {{ m.borrowed }} / <span :class="{ danger: m.overdue }">{{ m.overdue }}</span>
            </td>
            <td data-label="状态"><Status :state="m.active ? 'ACTIVE' : 'DISABLED'" /></td>
            <td v-if="can('member.edit') || can('loan.read')">
              <div class="actions">
                <RouterLink
                  v-if="can('loan.edit') && m.active"
                  class="link"
                  :to="'/loans' + params({ action: 'borrow', card: m.cardNo })"
                  >借书</RouterLink
                >
                <RouterLink
                  v-if="can('loan.read')"
                  class="link"
                  :to="'/loans' + params({ memberId: m.id, reader: m.name })"
                  >借阅记录</RouterLink
                >
                <button v-if="can('member.edit')" class="link" @click="edit(m)">编辑</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <EmptyState v-if="!data.items.length" :loading="loading" message="未找到匹配的读者" />
    </div>
    <Pager :data="data" @change="load" />
  </section>
  <Modal v-if="modal" :title="current ? '编辑读者' : '读者办证'" @close="modal = false">
    <form class="stack" @submit.prevent="save">
      <div class="form-grid">
        <label
          >读者姓名<input v-model.trim="form.name" placeholder="输入姓名" required maxlength="40"
        /></label>
        <label
          >借阅证号<input
            v-model.trim="form.cardNo"
            placeholder="例如 QH0237"
            required
            pattern="[A-Za-z0-9_\-]{2,32}"
            maxlength="32"
            title="2 至 32 个英文字母、数字、短横线或下划线"
        /></label>
        <label
          >所在村落（选填）<input v-model.trim="form.village" maxlength="60" placeholder="村或社区名称"
        /></label>
        <label
          >联系电话（选填）<input
            v-model.trim="form.phone"
            type="tel"
            maxlength="24"
            placeholder="用于到期提醒"
        /></label>
      </div>
      <label class="check" v-if="current"><input type="checkbox" v-model="form.active" />启用借阅证</label>
      <div class="hint" v-else>
        借阅证可直接在服务台使用。需要读者自助登录时，请在“用户与角色”中新建读者账号并绑定此证。
      </div>
      <div class="form-actions">
        <button type="button" class="btn" @click="modal = false">取消</button
        ><button class="btn primary" :disabled="busy">{{ current ? '保存修改' : '确认办证' }}</button>
      </div>
    </form>
  </Modal>
</template>

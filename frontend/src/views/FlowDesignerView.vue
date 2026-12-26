<script setup lang="ts">
/** 流程设计。模板由按顺序排列的审核角色组成，修改模板只影响之后发起的申请。 */
import { onMounted, ref } from 'vue'
import { ArrowDown, ArrowUp, ChevronRight, Plus, Workflow, Trash2 } from '@lucide/vue'
import { api, notify, run, useAction } from '../api'
import type { FlowTemplate, Role } from '../types'
import PageTitle from '../components/PageTitle.vue'
import EmptyState from '../components/EmptyState.vue'
import Modal from '../components/Modal.vue'
import Status from '../components/Status.vue'
const list = ref<FlowTemplate[]>([])
const roles = ref<Role[]>([])
const draft = ref<FlowTemplate>()
const { busy, execute } = useAction()

/** 同时加载模板和具备审核权限的角色，供节点编辑使用。 */
async function load() {
  const [ts, rs] = await Promise.all([api<FlowTemplate[]>('/flow-templates'), api<Role[]>('/review-roles')])
  list.value = ts
  roles.value = rs
}
onMounted(() => run(load))

/** 编辑现有模板时深复制节点，避免未保存的调整影响列表中的原始顺序。 */
function edit(t?: FlowTemplate) {
  draft.value = t
    ? JSON.parse(JSON.stringify(t))
    : {
        id: 0,
        rev: 1,
        name: '',
        purpose: 'EVENT',
        enabled: true,
        nodes: [{ name: '馆长审核', role: 'ADMIN', allowSelf: false }],
      }
}

/** 将第 i 个节点前移或后移一位。保存后引擎按数组顺序分配任务。 */
function move(i: number, delta: number) {
  const n = draft.value!.nodes
  n.splice(i + delta, 0, n.splice(i, 1)[0])
}

/** 提交用途、节点、启用状态和模板版本。失败时保留草稿方便调整。 */
function save() {
  void execute(async () => {
    const { id, ...body } = draft.value!
    await api('/flow-templates' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', body)
    notify('审批模板已保存')
    draft.value = undefined
    await load()
  })
}
</script>
<template>
  <PageTitle title="流程设计" subtitle="按角色设置顺序审批，修改只影响新发起的申请">
    <button class="btn primary" @click="edit()"><Plus />新建流程</button>
  </PageTitle>
  <div class="panel-stack">
    <article v-for="t in list" :key="t.id" class="panel padded stack compact">
      <div class="row-between">
        <div class="inline">
          <span class="module-icon"><Workflow /></span>
          <div class="break">
            <h3>{{ t.name }}</h3>
            <small>{{ t.purpose === 'EVENT' ? '活动发布' : '表单审批' }} · v{{ t.rev }}</small>
          </div>
        </div>
        <div class="actions">
          <Status :state="t.enabled ? 'ACTIVE' : 'DISABLED'" /><button
            class="btn small-btn"
            @click="edit(t)"
          >
            编辑流程
          </button>
        </div>
      </div>
      <div class="flow-path">
        <span>发起申请</span>
        <template v-for="(n, i) in t.nodes" :key="i"
          ><ChevronRight />
          <div>
            <b>{{ n.name }}</b
            ><small
              >{{ roles.find((r) => r.code === n.role)?.label || n.role }} ·
              {{ n.allowSelf ? '允许自审' : '禁止自审' }}</small
            >
          </div></template
        >
        <ChevronRight /><span>{{ t.purpose === 'EVENT' ? '发布活动' : '审批通过' }}</span>
      </div>
    </article>
    <EmptyState v-if="!list.length" class="panel" message="暂无流程模板" />
  </div>
  <Modal v-if="draft" :title="draft.id ? '编辑流程' : '新建流程'" @close="draft = undefined">
    <form class="stack" @submit.prevent="save">
      <div class="form-grid">
        <label>流程名称<input v-model.trim="draft.name" required maxlength="60" /></label>
        <label
          >适用业务<select v-model="draft.purpose" :disabled="!!draft.id">
            <option value="EVENT">活动发布</option>
            <option value="FORM">表单审批</option>
          </select></label
        >
      </div>
      <label class="check"><input type="checkbox" v-model="draft.enabled" />启用流程</label>
      <div class="field-card" v-for="(n, i) in draft.nodes" :key="i">
        <div class="row-between">
          <b>第 {{ i + 1 }} 级审批</b>
          <div class="actions">
            <button type="button" class="icon-btn" aria-label="上移" :disabled="!i" @click="move(i, -1)">
              <ArrowUp />
            </button>
            <button
              type="button"
              class="icon-btn"
              aria-label="下移"
              :disabled="i === draft.nodes.length - 1"
              @click="move(i, 1)"
            >
              <ArrowDown />
            </button>
            <button
              type="button"
              class="icon-btn danger"
              aria-label="删除节点"
              :disabled="draft.nodes.length === 1"
              @click="draft.nodes.splice(i, 1)"
            >
              <Trash2 />
            </button>
          </div>
        </div>
        <div class="form-grid">
          <label>节点名称<input v-model="n.name" maxlength="40" required /></label>
          <label
            >审批角色<select v-model="n.role">
              <option v-for="r in roles" :key="r.code" :value="r.code">{{ r.label }}</option>
            </select></label
          >
        </div>
        <label class="check"><input type="checkbox" v-model="n.allowSelf" />允许发起人审批本人申请</label>
      </div>
      <button
        type="button"
        class="btn tinted"
        :disabled="draft.nodes.length >= 10"
        @click="draft.nodes.push({ name: '复核', role: 'ADMIN', allowSelf: false })"
      >
        <Plus />添加审批节点
      </button>
      <div class="form-actions">
        <button type="button" class="btn" @click="draft = undefined">取消</button
        ><button class="btn primary" :disabled="busy">保存流程</button>
      </div>
    </form>
  </Modal>
</template>

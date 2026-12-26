<script setup lang="ts">
/** 在线表单。设计、预览、实际填报和历史查询分别保存状态，避免预览数据进入正式记录。 */
import { ref, onMounted } from 'vue'
import { Plus, ClipboardList, ArrowLeft, FilePenLine, PenLine, Eye, GitBranch } from '@lucide/vue'
import { api, can, notify, refreshInbox, run, stamp, useAction, params } from '../api'
import type { FormDef, Entry, FlowTemplate, Page, Field } from '../types'
import PageTitle from '../components/PageTitle.vue'
import FieldDesigner from '../components/FieldDesigner.vue'
import FormFields from '../components/FormFields.vue'
import Answers from '../components/Answers.vue'
import Modal from '../components/Modal.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'
import EmptyState from '../components/EmptyState.vue'
const forms = ref<FormDef[]>([])
const templates = ref<FlowTemplate[]>([])
// list 是表单列表，edit 是设计器，entries 是已提交记录。实际填写通过弹窗完成。
const mode = ref<'list' | 'edit' | 'entries'>('list')
const active = ref<FormDef>()
const fill = ref<FormDef>()
const answers = ref<Record<string, string>>({})
const preview = ref<Record<string, string>>({})
const detail = ref<Entry>()
const entries = ref<Page<Entry>>({ items: [], page: 1, total: 0, size: 10 })
const loading = ref(true)
const empty = () => ({
  name: '',
  description: '',
  flowId: null as number | null,
  fields: [{ key: 'name', type: 'text', label: '姓名', required: true, options: [] }] as Field[],
  published: true,
  rev: 1,
})
const draft = ref(empty())
const { busy, execute } = useAction()

/** 按当前用户权限获取可见表单和填报数量。 */
async function load() {
  forms.value = await api<FormDef[]>('/forms')
  loading.value = false
}
onMounted(() => run(load))

/** 加载适用的表单流程，深复制字段和选项供编辑，单独清空预览答案。 */
function edit(f?: FormDef) {
  void run(async () => {
    const ts = await api<FlowTemplate[]>('/flow-templates')
    templates.value = ts.filter((t) => t.purpose === 'FORM' && (t.enabled || t.id === f?.flowId))
    active.value = f
    draft.value = f
      ? {
          name: f.name,
          description: f.description,
          flowId: f.flowId,
          fields: JSON.parse(JSON.stringify(f.fields)),
          published: f.published,
          rev: f.rev,
        }
      : empty()
    mode.value = 'edit'
    preview.value = Object.create(null)
    window.scrollTo(0, 0)
  })
}

/** 保存表单定义及发布状态。修改时带上 rev，服务端检测版本冲突。 */
function save() {
  void execute(async () => {
    const id = active.value?.id
    await api(id ? '/forms/' + id : '/forms', id ? 'PUT' : 'POST', draft.value)
    notify(draft.value.published ? '表单已发布' : '草稿已保存')
    mode.value = 'list'
    await load()
    window.scrollTo(0, 0)
  })
}

/** 提交打开页面时的版本号与答案，按返回状态提示直接留档或等待审批。 */
function submit() {
  void execute(async () => {
    const result = await api<{ state: string }>('/forms/' + fill.value!.id + '/entries', 'POST', {
      rev: fill.value!.rev,
      answers: answers.value,
    })
    fill.value = undefined
    notify(result.state === 'PENDING' ? '已提交，等待审批' : '填报成功')
    await Promise.all([load(), refreshInbox()])
  })
}

/** 可按表单筛选历史记录，普通用户的可见范围由后端限制到本人。 */
function showEntries(f?: FormDef, page = 1) {
  void run(async () => {
    entries.value = await api('/entries' + params({ formId: f?.id, page }))
    active.value = f
    mode.value = 'entries'
    window.scrollTo(0, 0)
  })
}

/** 根据字段代码准备空答案，勾选项用字符串 false 表示未勾选。 */
function start(f: FormDef) {
  answers.value = Object.fromEntries(f.fields.map((i) => [i.key, i.type === 'checkbox' ? 'false' : '']))
  fill.value = f
}
</script>
<template>
  <template v-if="mode === 'list'">
    <PageTitle
      title="在线表单"
      :subtitle="
        can('form.edit')
          ? '设计表单、关联审批流程，查看每一版的填报记录'
          : '选择表单在线填写，跟踪已提交的申请'
      "
    >
      <button class="btn" @click="showEntries()">
        <ClipboardList />{{ can('form.edit') ? '全部填报' : '我的填报' }}
      </button>
      <button v-if="can('form.edit')" class="btn primary" @click="edit()"><Plus />新建表单</button>
    </PageTitle>
    <div class="cards">
      <article v-for="f in forms" :key="f.id" class="module-card panel">
        <div class="card-inside">
          <div class="row-between">
            <span class="module-icon"><FilePenLine /></span
            ><Status :state="f.published ? 'LIVE' : 'DRAFT'" />
          </div>
          <div class="grow break">
            <h2>{{ f.name }}</h2>
            <p class="muted">{{ f.description || '暂无说明' }}</p>
          </div>
          <div class="small inline">
            <GitBranch />{{ f.flowName || '直接收集' }} · {{ f.fields.length }} 个字段 · v{{ f.rev }}
          </div>
        </div>
        <footer class="row-between">
          <button class="link" @click="showEntries(f)">填报记录 ({{ f.entries }})</button>
          <div class="actions">
            <button v-if="can('form.edit')" class="link" @click="edit(f)">设计</button>
            <button v-if="f.published" class="btn tinted small-btn" @click="start(f)">
              <PenLine />填写
            </button>
          </div>
        </footer>
      </article>
    </div>
    <EmptyState v-if="!forms.length" class="panel" :loading="loading" message="暂无可用表单" />
  </template>
  <template v-else>
    <button class="link back" @click="mode = 'list'"><ArrowLeft />返回表单列表</button>
    <form v-if="mode === 'edit'" @submit.prevent="save">
      <PageTitle
        :title="active ? '设计表单' : '新建表单'"
        subtitle="保存后生成新版本，历史填报保留原有字段"
      >
        <button class="btn primary" :disabled="busy || !draft.fields.length">
          {{ draft.published ? '保存并发布' : '保存草稿' }}
        </button>
      </PageTitle>
      <div class="editor-grid">
        <div class="panel padded stack">
          <label
            >表单名称<input
              v-model.trim="draft.name"
              required
              maxlength="60"
              placeholder="例如 图书捐赠登记"
          /></label>
          <label
            >表单说明<textarea
              v-model.trim="draft.description"
              maxlength="400"
              rows="2"
              placeholder="填写目的与注意事项"
            ></textarea>
          </label>
          <label
            >审批流程<select v-model="draft.flowId">
              <option :value="null">直接收集，无需审批</option>
              <option v-for="t of templates" :key="t.id" :value="t.id">
                {{ t.name }}{{ t.enabled ? '' : '（已停用）' }}
              </option>
            </select></label
          >
          <label class="check"><input type="checkbox" v-model="draft.published" />发布并允许在线填写</label>
          <hr class="section-rule" />
          <FieldDesigner v-model="draft.fields" />
          <div class="form-actions">
            <button class="btn primary" :disabled="busy || !draft.fields.length">
              {{ draft.published ? '保存并发布' : '保存草稿' }}
            </button>
          </div>
        </div>
        <aside class="panel padded stack preview-pane">
          <div class="inline muted"><Eye />实时预览</div>
          <div class="break">
            <h2>{{ draft.name || '未命名表单' }}</h2>
            <p class="muted">{{ draft.description }}</p>
          </div>
          <fieldset inert class="preview-fields" disabled>
            <FormFields :fields="draft.fields" v-model="preview" />
          </fieldset>
        </aside>
      </div>
    </form>
    <template v-else>
      <PageTitle
        :title="active?.name || '填报记录'"
        :subtitle="can('form.edit') ? '查看全部填报与审批状态' : '仅展示本人提交的记录'"
      />
      <div class="panel table-scroll">
        <table class="records">
          <thead>
            <tr>
              <th>表单名称</th>
              <th>版本</th>
              <th>填报人</th>
              <th>提交时间</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in entries.items" :key="r.id">
              <td>
                <b>{{ r.formName }}</b>
              </td>
              <td data-label="版本">v{{ r.formRev }}</td>
              <td data-label="填报人">{{ r.creator }}</td>
              <td data-label="提交时间">{{ stamp(r.createdAt) }}</td>
              <td><Status :state="r.state" /></td>
              <td><button class="link" @click="detail = r">查看填报</button></td>
            </tr>
          </tbody>
        </table>
        <EmptyState v-if="!entries.total" message="还没有填报记录" /><Pager
          :data="entries"
          @change="(p) => showEntries(active, p)"
        />
      </div>
    </template>
  </template>
  <Modal v-if="fill" :title="fill.name" @close="fill = undefined">
    <form class="stack" @submit.prevent="submit">
      <p class="muted break" v-if="fill.description">{{ fill.description }}</p>
      <FormFields v-model="answers" :fields="fill.fields" />
      <p class="hint" v-if="fill.flowName">提交后进入「{{ fill.flowName }}」，可在审批中心查看进度。</p>
      <div class="form-actions">
        <button type="button" class="btn" @click="fill = undefined">取消</button
        ><button class="btn primary" :disabled="busy">提交表单</button>
      </div>
    </form>
  </Modal>
  <Modal v-if="detail" :title="detail.formName" @close="detail = undefined">
    <div class="stack">
      <p class="muted">{{ detail.creator }} · {{ stamp(detail.createdAt) }} · v{{ detail.formRev }}</p>
      <Answers :fields="detail.fields" :answers="detail.answers" />
    </div>
  </Modal>
</template>

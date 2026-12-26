<script setup lang="ts">
/** 审批中心。按待办、已办和本人发起等范围浏览，详情展示发起时的业务内容和完整处理历史。 */
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Check, X, Undo2, CircleCheck, CircleDot } from '@lucide/vue'
import {
  api,
  can,
  confirmAction,
  inbox,
  notify,
  refreshInbox,
  run,
  stamp,
  useAction,
  usePage,
} from '../api'
import type { Flow, FlowDetail } from '../types'
import PageTitle from '../components/PageTitle.vue'
import EmptyState from '../components/EmptyState.vue'
import Pager from '../components/Pager.vue'
import Modal from '../components/Modal.vue'
import Answers from '../components/Answers.vue'
import Status from '../components/Status.vue'
const route = useRoute()
const tabs = can('flow.review')
  ? [
      ['todo', '待我审批'],
      ['mine', '我发起的'],
      ['done', '我已处理'],
      ['all', '全部记录'],
    ]
  : [
      ['mine', '我发起的'],
      ['all', '全部记录'],
    ]
const tab = ref(tabs.find((t) => t[0] === route.query.tab)?.[0] || tabs[0][0])
const { data, load, loading } = usePage<Flow>('/flows', () => ({ tab: tab.value }))
const { busy, execute } = useAction()
watch(tab, () => load())
const detail = ref<FlowDetail>()
const comment = ref('')
const actions: Record<string, string> = {
  START: '已发起',
  APPROVE: '已同意',
  REJECT: '已驳回',
  WITHDRAW: '已撤回',
}

/** 打开某个实例，读取业务快照和操作权限，清空上一笔审批的意见。 */
function show(id: number) {
  void run(async () => {
    detail.value = await api<FlowDetail>('/flows/' + id)
    comment.value = ''
  })
}

/** 发送动作、意见及页面上的节点号。若任务已经推进，后端拒绝旧页面再次提交。 */
async function decide(action: string) {
  const row = detail.value!
  if (action === 'REJECT' && !comment.value.trim()) {
    notify('请填写驳回原因', 'error')
    return
  }
  if (action === 'WITHDRAW' && !(await confirmAction('撤回申请', '撤回后当前审批将结束，确认继续？')))
    return
  void execute(async () => {
    await api('/flows/' + row.id + '/decision', 'POST', {
      action,
      stepNo: row.stepNo,
      comment: comment.value,
    })
    detail.value = undefined
    notify(actions[action] + ' · ' + row.title)
    await Promise.all([load(data.value.page), refreshInbox()])
  })
}
</script>
<template>
  <PageTitle
    title="审批中心"
    :subtitle="can('flow.review') ? '查看待办与审批进度，按节点处理申请' : '跟踪申请进度，查看审批意见'"
  />
  <section class="panel">
    <div class="nav-tabs">
      <button v-for="[k, v] of tabs" :key="k" :class="{ active: k === tab }" @click="tab = k">
        {{ v }}<span class="tag orange" v-if="k === 'todo' && inbox.tasks">{{ inbox.tasks }}</span>
      </button>
    </div>
    <div class="table-scroll">
      <table class="records">
        <thead>
          <tr>
            <th>申请事项</th>
            <th>发起人</th>
            <th>当前节点</th>
            <th>发起时间</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="f in data.items" :key="f.id">
            <td>
              <button class="title-cell" @click="show(f.id)">{{ f.title }}</button
              ><small>{{ f.flowName }}</small>
            </td>
            <td data-label="发起人">{{ f.initiator }}</td>
            <td data-label="节点">
              {{ f.state === 'PENDING' ? f.nodes[f.stepNo - 1].name : '流程结束'
              }}<small>{{ f.roleLabel }}</small>
            </td>
            <td data-label="发起时间">{{ stamp(f.createdAt) }}</td>
            <td><Status :state="f.state" /></td>
            <td>
              <button class="link" @click="show(f.id)">{{ f.canReview ? '办理审批' : '查看详情' }}</button>
            </td>
          </tr>
        </tbody>
      </table>
      <EmptyState
        v-if="!data.items.length"
        :loading="loading"
        :message="tab === 'todo' ? '暂无待处理的审批' : '暂无申请记录'"
      />
    </div>
    <Pager :data="data" @change="load" />
  </section>
  <Modal v-if="detail" :title="detail.canReview ? '办理审批' : '审批详情'" wide @close="detail = undefined">
    <div class="stack">
      <div class="row-between">
        <h2 class="break">{{ detail.title }}</h2>
        <Status :state="detail.state" />
      </div>
      <p class="muted">
        {{ detail.initiator }} · {{ stamp(detail.createdAt) }} · {{ detail.flowName }} v{{
          detail.templateRev
        }}
      </p>
      <div class="flow-info">
        <div class="stack">
          <h3>申请内容</h3>
          <Answers
            v-if="detail.purpose === 'FORM'"
            :fields="detail.payload.fields"
            :answers="detail.payload.answers"
          />
          <dl class="detail-grid" v-else>
            <div>
              <dt>活动类型</dt>
              <dd>{{ detail.payload.kind }}</dd>
            </div>
            <div>
              <dt>活动地点</dt>
              <dd>{{ detail.payload.location }}</dd>
            </div>
            <div>
              <dt>开始时间</dt>
              <dd>{{ stamp(detail.payload.startsAt) }}</dd>
            </div>
            <div>
              <dt>结束时间</dt>
              <dd>{{ stamp(detail.payload.endsAt) }}</dd>
            </div>
            <div>
              <dt>负责人</dt>
              <dd>{{ detail.payload.host }}</dd>
            </div>
            <div>
              <dt>人数上限</dt>
              <dd>{{ detail.payload.capacity }} 人</dd>
            </div>
            <div class="span-2">
              <dt>活动介绍</dt>
              <dd>{{ detail.payload.description || '—' }}</dd>
            </div>
          </dl>
          <label v-if="detail.canReview || detail.canWithdraw"
            >处理意见
            <textarea
              v-model.trim="comment"
              maxlength="500"
              :placeholder="detail.canReview ? '可填写审批意见，驳回时必填' : '选填撤回原因'"
              rows="3"
            ></textarea>
          </label>
        </div>
        <div class="flow-timeline">
          <h3>流程进度</h3>
          <div v-for="(h, i) in detail.history" class="step" :key="i">
            <CircleCheck :class="{ danger: h.action === 'REJECT' }" />
            <div class="grow">
              <b>{{ h.nodeName }} · {{ actions[h.action] }}</b>
              <small>{{ h.actor }} · {{ stamp(h.createdAt) }}</small>
              <p v-if="h.commentText" class="break">{{ h.commentText }}</p>
            </div>
          </div>
          <template v-if="detail.state === 'PENDING'">
            <div class="step" v-for="(n, i) in detail.nodes.slice(detail.stepNo - 1)" :key="i">
              <CircleDot :class="i ? 'muted' : 'warn'" />
              <div>
                <b>{{ n.name }}</b
                ><small>{{ i ? '待流转' : detail.roleLabel + ' · 待处理' }}</small>
              </div>
            </div>
          </template>
        </div>
      </div>
    </div>
    <template #footer>
      <button class="btn" v-if="detail.canWithdraw" :disabled="busy" @click="decide('WITHDRAW')">
        <Undo2 />撤回申请
      </button>
      <button v-if="detail.canReview" class="btn danger" :disabled="busy" @click="decide('REJECT')">
        <X />驳回
      </button>
      <button v-if="detail.canReview" class="btn primary" :disabled="busy" @click="decide('APPROVE')">
        <Check />同意
      </button>
      <button v-if="!detail.canReview && !detail.canWithdraw" class="btn" @click="detail = undefined">
        关闭
      </button>
    </template>
  </Modal>
</template>

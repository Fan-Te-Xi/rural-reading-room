<script setup lang="ts">
/** 阅读活动管理。活动创建后先提交审批，发布后才能报名。工作人员与读者使用不同的操作入口。 */
import { ref, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { Plus, Clock3, MapPin, UsersRound, ChevronRight, UserRound } from '@lucide/vue'
import {
  api,
  can,
  confirmAction,
  eventDate,
  notify,
  refreshInbox,
  run,
  session,
  stamp,
  timeText,
  useAction,
  usePage,
} from '../api'
import type { ReadingEvent, FlowTemplate } from '../types'
import PageTitle from '../components/PageTitle.vue'
import SearchBox from '../components/SearchBox.vue'
import EmptyState from '../components/EmptyState.vue'
import Modal from '../components/Modal.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'
import EventArt from '../components/EventArt.vue'
import EventEditor from '../components/EventEditor.vue'
import AttendanceDialog from '../components/AttendanceDialog.vue'
const route = useRoute()
const q = ref('')
const state = ref(String(route.query.state || (route.query.event ? 'upcoming' : 'all')))
const { data, loading, load, search } = usePage<ReadingEvent>(
  '/events',
  () => ({ q: q.value, state: state.value === 'mine' ? 'all' : state.value, mine: state.value === 'mine' }),
  9,
)
const { busy, execute } = useAction()
const dialog = ref('')
const selected = ref<ReadingEvent>()
const templates = ref<FlowTemplate[]>([])
const flowId = ref(0)
const states = [
  ['all', '全部活动'],
  ['upcoming', '近期活动'],
  ['PUBLISHED', '已发布'],
  ['FINISHED', '已结束'],
  ['CANCELLED', '已取消'],
]
if (can('event.edit')) states.push(['DRAFT', '草稿'], ['PENDING', '审批中'], ['REJECTED', '已驳回'])
if (can('self')) states.push(['mine', '我的报名'])
watch(state, () => load())
watch(q, search)
let first = true
// 工作台可通过路由传入活动编号。只在首次加载时定位详情，防止刷新后反复弹出。
watch(data, (d) => {
  if (first && route.query.event) {
    const match = d.items.find((e) => e.id === Number(route.query.event))
    if (match) open('detail', match)
  }
  first = false
})
onMounted(() => {
  if (can('event.edit') && route.query.action === 'create') open('edit')
})

/** 只有已发布且尚未到结束时间的活动允许报名，最终判断由服务端执行。 */
function live(e: ReadingEvent) {
  return e.state === 'PUBLISHED' && e.endsAt > session.now
}

/** 活动策划人员只可编辑草稿或被驳回的场次。 */
function editable(e: ReadingEvent) {
  return can('event.edit') && ['DRAFT', 'REJECTED'].includes(e.state)
}

/** 有签到管理权限的工作人员可以查看已发布、已取消或已结束活动的名单。 */
function listable(e: ReadingEvent) {
  return can('event.attend') && ['PUBLISHED', 'CANCELLED', 'FINISHED'].includes(e.state)
}

/** 根据时间和人数计算卡片上的“进行中”“已满”等提示，数据库中的发布状态保持不变。 */
function label(e: ReadingEvent) {
  if (e.state !== 'PUBLISHED') return e.state
  if (!live(e)) return 'ENDED'
  if (e.startsAt <= session.now) return 'ONGOING'
  return e.registered >= e.capacity ? 'FULL' : 'OPEN'
}

/** 按操作类型显示弹窗。提审时仅加载已启用的活动审批模板。 */
function open(mode: string, e?: ReadingEvent) {
  selected.value = e
  dialog.value = mode
  if (mode === 'submit')
    void run(async () => {
      const all = await api<FlowTemplate[]>('/flow-templates')
      templates.value = all.filter((t) => t.enabled && t.purpose === 'EVENT')
      flowId.value = templates.value[0]?.id || 0
    })
}

/** 保存后清空筛选条件，显示新详情并刷新列表，避免新草稿被旧筛选条件隐藏。 */
async function saved(e: ReadingEvent) {
  q.value = ''
  state.value = 'all'
  open('detail', e)
  await load()
}

/** 提交活动编号、活动版本与目标审批模板，提交后同步刷新审批角标。 */
function submit() {
  void execute(async () => {
    const e = selected.value!
    await api('/events/' + e.id + '/submit', 'POST', { flowId: flowId.value, rev: e.rev })
    dialog.value = ''
    notify('已提交审批，可在审批中心查看进度')
    await Promise.all([load(data.value.page), refreshInbox()])
  })
}

/** 结束和取消都会关闭报名。先确认操作，再根据目标动作调用对应接口。 */
async function transition(e: ReadingEvent, action: 'cancel' | 'finish') {
  const name = action === 'cancel' ? '取消活动' : '结束活动'
  if (
    !(await confirmAction(
      name,
      '确认' + (action === 'cancel' ? '取消' : '结束') + '“' + e.title + '”？报名和签到将关闭。',
    ))
  )
    return
  void execute(async () => {
    await api('/events/' + e.id + '/' + action, 'POST')
    dialog.value = ''
    notify(action === 'cancel' ? '活动已取消' : '活动已结束')
    await load(data.value.page)
  })
}

/** 读者为自己报名或取消，后端按会话核对身份并锁定场次检查人数上限。 */
async function register(e: ReadingEvent) {
  const title = e.signed ? '取消报名' : '报名参加'
  if (
    !(await confirmAction(
      title,
      e.signed
        ? '确认取消本场活动的报名？'
        : '确认报名“' + e.title + '”？活动时间为 ' + stamp(e.startsAt) + '。',
    ))
  )
    return
  void execute(async () => {
    const path = '/events/' + e.id + '/signups'
    if (e.signed) await api(path + '/' + session.user!.memberId, 'DELETE')
    else await api(path, 'POST', {})
    dialog.value = ''
    notify(e.signed ? '已取消报名' : '报名成功')
    await load(data.value.page)
  })
}
</script>
<template>
  <PageTitle
    title="阅读活动"
    :subtitle="
      can('self')
        ? '发现书屋的阅读活动，查看自己的报名和签到情况'
        : '策划阅读活动，跟进发布审批、报名与现场签到'
    "
  >
    <button v-if="can('event.edit')" class="btn primary" @click="open('edit')"><Plus />新建活动</button>
  </PageTitle>
  <div class="module-filters">
    <SearchBox v-model="q" placeholder="搜索活动、地点或类型" />
    <select v-model="state" aria-label="活动筛选">
      <option v-for="[k, v] in states" :value="k" :key="k">{{ v }}</option>
    </select>
    <button
      v-if="can('self')"
      class="btn"
      :class="{ tinted: state === 'mine' }"
      @click="state = state === 'mine' ? 'all' : 'mine'"
    >
      我的报名
    </button>
  </div>
  <div class="cards">
    <article v-for="e in data.items" :key="e.id" class="panel event-card">
      <button class="event-main" @click="open('detail', e)">
        <div class="event-lead">
          <EventArt :kind="e.kind" />
          <div class="grow">
            <div class="inline">
              <Status :state="label(e)" /><small>{{ e.kind }}</small>
            </div>
            <h2>{{ e.title }}</h2>
          </div>
        </div>
        <div class="event-facts">
          <span
            ><Clock3 />{{ stamp(e.startsAt) }} –
            {{
              e.endsAt.slice(0, 10) === e.startsAt.slice(0, 10) ? timeText(e.endsAt) : stamp(e.endsAt)
            }}</span
          >
          <span><MapPin />{{ e.location }} <i></i> {{ e.host }}</span>
        </div>
        <div class="row-between event-count">
          <span class="inline"><UsersRound />报名 {{ e.registered }} / {{ e.capacity }} 人</span>
          <span v-if="e.signed" class="accent">{{ e.checked ? '已签到' : '已报名' }}</span>
          <span v-else>{{
            e.state === 'FINISHED'
              ? '签到 ' + e.attended + ' 人'
              : Math.round((e.registered / e.capacity) * 100) + '%'
          }}</span>
        </div>
        <div class="progress">
          <div :style="{ width: Math.min(100, (e.registered / e.capacity) * 100) + '%' }"></div>
        </div>
      </button>
      <footer class="row-between">
        <button class="link" @click="open('detail', e)">活动详情<ChevronRight /></button>
        <div class="actions" v-if="editable(e)">
          <button class="link" @click="open('edit', e)">编辑</button>
          <button class="btn small-btn tinted" @click="open('submit', e)">提交审批</button>
        </div>
        <button v-else-if="listable(e)" class="btn small-btn tinted" @click="open('attend', e)">
          {{ live(e) ? '报名与签到' : '查看名单' }}
        </button>
        <button
          v-else-if="can('self') && live(e) && !e.checked"
          class="btn small-btn"
          :class="{ primary: !e.signed }"
          :disabled="busy || (!e.signed && e.registered >= e.capacity)"
          @click="register(e)"
        >
          {{ e.signed ? '取消报名' : e.registered >= e.capacity ? '已满员' : '报名参加' }}
        </button>
      </footer>
    </article>
  </div>
  <EmptyState v-if="!data.items.length" class="panel" :loading="loading" message="暂无匹配的阅读活动" />
  <Pager v-if="data.total > data.size" class="panel page-spaced" :data="data" @change="load" />
  <EventEditor v-if="dialog === 'edit'" :event="selected" @close="dialog = ''" @done="saved" />
  <AttendanceDialog
    v-if="dialog === 'attend' && selected"
    :event="selected"
    @close="dialog = ''"
    @changed="load(data.page)"
  />
  <Modal v-if="dialog === 'detail' && selected" title="活动详情" @close="dialog = ''">
    <div class="stack">
      <div class="event-lead">
        <EventArt :kind="selected.kind" />
        <div class="grow">
          <Status :state="label(selected)" />
          <h2>{{ selected.title }}</h2>
        </div>
      </div>
      <div class="event-facts">
        <span><Clock3 />{{ stamp(selected.startsAt) }} 至 {{ stamp(selected.endsAt) }}</span
        ><span><MapPin />{{ selected.location }}</span> <span><UserRound />{{ selected.host }}</span
        ><span
          ><UsersRound />报名 {{ selected.registered }} / {{ selected.capacity }} 人 · 签到
          {{ selected.attended }} 人</span
        >
      </div>
      <p v-if="selected.description" class="break">{{ selected.description }}</p>
      <div class="hint" v-if="selected.state === 'PENDING'">活动正在审批中，可在审批中心查看申请情况。</div>
      <div class="hint" v-if="selected.signed">
        已报名 · {{ selected.checked ? '已签到' : '开始前 30 分钟可到场签到' }}
      </div>
    </div>
    <template #footer v-if="editable(selected) || listable(selected) || can('event.edit') || can('self')">
      <button
        v-if="
          can('event.edit') &&
          ['DRAFT', 'PUBLISHED', 'REJECTED'].includes(selected.state) &&
          !selected.attended
        "
        :disabled="busy"
        class="link danger"
        @click="transition(selected, 'cancel')"
      >
        取消活动
      </button>
      <button
        v-if="can('event.edit') && selected.state === 'PUBLISHED' && selected.startsAt <= session.now"
        :disabled="busy"
        class="btn"
        @click="transition(selected, 'finish')"
      >
        结束活动
      </button>
      <template v-if="editable(selected)">
        <button class="btn" @click="open('edit', selected)">编辑活动</button
        ><button class="btn primary" @click="open('submit', selected)">提交审批</button>
      </template>
      <button v-if="listable(selected)" class="btn primary" @click="open('attend', selected)">
        报名与签到
      </button>
      <button
        v-if="can('self') && live(selected) && !selected.checked"
        class="btn primary"
        @click="register(selected)"
        :disabled="busy || (!selected.signed && selected.registered >= selected.capacity)"
      >
        {{ selected.signed ? '取消报名' : '报名参加' }}
      </button>
      <RouterLink v-if="selected.state === 'PENDING'" class="btn" to="/flows">审批中心</RouterLink>
      <button
        v-if="!editable(selected) && !listable(selected) && selected.state !== 'PENDING'"
        class="btn"
        @click="dialog = ''"
      >
        关闭
      </button>
    </template>
  </Modal>
  <Modal v-if="dialog === 'submit' && selected" title="提交发布审批" small @close="dialog = ''">
    <div class="stack">
      <div>
        <h3>{{ selected.title }}</h3>
        <p class="muted">{{ eventDate(selected.startsAt) }} · {{ selected.location }}</p>
      </div>
      <label
        >审批流程<select v-model="flowId">
          <option v-for="t in templates" :key="t.id" :value="t.id">{{ t.name }}</option>
        </select></label
      >
      <p class="hint" v-if="flowId">
        {{
          templates
            .find((t) => t.id === flowId)
            ?.nodes.map((n) => n.name)
            .join(' → ')
        }}
        → 发布活动
      </p>
      <p v-else class="hint warn">暂无可用流程，请先启用活动审批模板。</p>
    </div>
    <template #footer
      ><button class="btn" @click="dialog = ''">取消</button
      ><button class="btn primary" @click="submit" :disabled="busy || !flowId">确认提交</button></template
    >
  </Modal>
</template>

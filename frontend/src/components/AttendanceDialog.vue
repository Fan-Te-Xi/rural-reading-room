<script setup lang="ts">
/** 活动名单弹窗。工作人员可凭读者档案代报名、取消报名、签到，具备导出权限时还能下载 CSV。 */
import { computed, ref, onMounted } from 'vue'
import { Download, UserPlus, CheckCheck } from '@lucide/vue'
import { api, can, session, useAction, notify, run, stamp, download, confirmAction } from '../api'
import type { Member, Signup, ReadingEvent } from '../types'
import Modal from './Modal.vue'
import MemberPicker from './MemberPicker.vue'
import EmptyState from './EmptyState.vue'
import Status from './Status.vue'
import SearchBox from './SearchBox.vue'
const props = defineProps<{ event: ReadingEvent }>()
const emit = defineEmits<{ close: []; changed: [] }>()
const { busy, execute } = useAction()
const signups = ref<Signup[]>([])
const q = ref('')
const list = computed(() =>
  signups.value.filter((s) =>
    (s.name + ' ' + s.cardNo).toLowerCase().includes(q.value.trim().toLowerCase()),
  ),
)
const path = '/events/' + props.event.id
const open = computed(() => props.event.state === 'PUBLISHED' && props.event.endsAt > session.now)
// 提前 30 分钟开放签到。界面按书屋时间提示，后端在提交时再次检查。
const checkable = computed(
  () => open.value && Date.parse(props.event.startsAt + 'Z') - Date.parse(session.now + 'Z') <= 1800000,
)
// 名单里每一行都是一次报名。只有 checkedAt 有时间才算到场，签到不占用新的名额。
const count = computed(() => signups.value.filter((s) => s.checkedAt).length)
const adding = ref(false)
const selected = ref<Member>()

/** 按活动编号读取最新报名记录。签到人数由 checkedAt 有值的记录汇总。 */
async function load() {
  signups.value = await api<Signup[]>(path + '/signups')
}
onMounted(() => run(load))

/** 为所选读者报名。成功后清空选择并通知活动列表重新查询人数。 */
async function signup() {
  if (!selected.value) return
  void execute(async () => {
    // event.id 在 URL 中标识场次，memberId 在请求体中标识代报名的读者。
    await api(path + '/signups', 'POST', { memberId: selected.value!.id })
    adding.value = false
    selected.value = undefined
    notify('已报名')
    q.value = ''
    await load()
    emit('changed')
  })
}

/** 签到使用 POST，取消使用 DELETE。路径中的 memberId 是读者编号，和报名记录自身的 id 不同。 */
async function change(s: Signup, check: boolean) {
  if (!check && !(await confirmAction('取消报名', '确定取消 ' + s.name + ' 的报名并释放名额？'))) return
  void execute(async () => {
    await api(path + '/signups/' + s.memberId + (check ? '/check-in' : ''), check ? 'POST' : 'DELETE')
    notify(check ? '签到成功' : '已取消报名')
    await load()
    emit('changed')
  })
}

/** 每次新增报名都重新选择读者，避免沿用上一笔报名的人选。 */
function startSignup() {
  adding.value = true
  selected.value = undefined
}
</script>
<template>
  <Modal title="报名与签到" wide @close="emit('close')">
    <div class="stack">
      <div class="row-between wrap">
        <div>
          <h3>{{ event.title }}</h3>
          <p class="muted">已报名 {{ signups.length }} / {{ event.capacity }} 人 · 已签到 {{ count }} 人</p>
        </div>
        <div class="actions">
          <button
            v-if="can('report.export')"
            class="btn small-btn"
            @click="run(() => download(path + '/export', '活动名单-' + event.id + '.csv'))"
          >
            <Download />导出名单
          </button>
          <button
            v-if="open"
            class="btn primary small-btn"
            :disabled="signups.length >= event.capacity"
            @click="startSignup"
          >
            <UserPlus />添加报名
          </button>
        </div>
      </div>
      <div v-if="open && !checkable" class="hint">活动开始前 30 分钟开放签到，结束后关闭。</div>
      <SearchBox v-model="q" placeholder="查找已报名的姓名或借阅证号" />
      <div class="table-scroll">
        <table class="records compact-table">
          <thead>
            <tr>
              <th>读者</th>
              <th>借阅证号</th>
              <th>报名时间</th>
              <th>签到情况</th>
              <th v-if="open">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="s in list" :key="s.id">
              <td>
                <b>{{ s.name }}</b>
              </td>
              <td data-label="借阅证">{{ s.cardNo }}</td>
              <td data-label="报名时间">{{ stamp(s.registeredAt) }}</td>
              <td data-label="签到">
                <Status :state="s.checkedAt ? 'CHECKED' : 'WAITING'" /><small v-if="s.checkedAt">{{
                  stamp(s.checkedAt)
                }}</small>
              </td>
              <td v-if="open">
                <div class="actions" v-if="!s.checkedAt">
                  <button v-if="checkable" class="link" @click="change(s, true)" :disabled="busy">
                    <CheckCheck />签到
                  </button>
                  <button class="link danger" @click="change(s, false)" :disabled="busy">取消报名</button>
                </div>
                <span class="muted" v-else>—</span>
              </td>
            </tr>
          </tbody>
        </table>
        <EmptyState v-if="!list.length" message="暂无匹配的报名记录" />
      </div>
    </div>
  </Modal>
  <Modal v-if="adding" title="添加报名" @close="adding = false">
    <div class="stack compact"><MemberPicker v-model="selected" /></div>
    <template #footer
      ><button class="btn" @click="adding = false">取消</button
      ><button :disabled="!selected || busy" class="btn primary" @click="signup">确认报名</button></template
    >
  </Modal>
</template>

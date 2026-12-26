<script setup lang="ts">
/** 新建与修改活动共用的编辑弹窗。保存活动资料和提交发布审批是两个独立动作。 */
import { ref, watch } from 'vue'
import { api, addDays, notify, useAction } from '../api'
import type { ReadingEvent } from '../types'
import Modal from './Modal.vue'
const props = defineProps<{ event?: ReadingEvent }>()
const emit = defineEmits<{ close: []; done: [value: ReadingEvent] }>()
const e = props.event
const { busy, execute } = useAction()
const form = ref({
  title: e?.title || '',
  kind: e?.kind || '读书会',
  location: e?.location || '',
  host: e?.host || '',
  capacity: e?.capacity || 30,
  description: e?.description || '',
  rev: e?.rev ?? 0,
  startsAt: e?.startsAt.slice(0, 16) || addDays(1) + 'T14:00',
  endsAt: e?.endsAt.slice(0, 16) || addDays(1) + 'T15:30',
})
// 调整开始时间导致原结束时间无效时，默认保留 90 分钟的活动时长。
watch(
  () => form.value.startsAt,
  (start) => {
    if (start && start.length >= 16 && start >= form.value.endsAt) {
      const time = new Date(start + 'Z').getTime()
      if (Number.isFinite(time)) form.value.endsAt = new Date(time + 5400000).toISOString().slice(0, 16)
    }
  },
)

/** 根据有无活动编号选择新增或修改，服务端校验时间范围，保存成功后将活动交回父页面。 */
function save() {
  void execute(async () => {
    const result = await api<ReadingEvent>(
      e ? '/events/' + e.id : '/events',
      e ? 'PUT' : 'POST',
      form.value,
    )
    notify('活动已保存，可提交发布审批')
    emit('done', result)
  })
}
</script>
<template>
  <Modal :title="event ? '编辑活动' : '新建活动'" @close="emit('close')">
    <form class="stack" @submit.prevent="save">
      <div class="form-grid">
        <label class="span-2"
          >活动名称<input
            v-model.trim="form.title"
            required
            maxlength="100"
            placeholder="为这场阅读活动起个名字"
        /></label>
        <label
          >活动类型<input v-model.trim="form.kind" list="kinds" maxlength="30" required />
          <datalist id="kinds">
            <option
              v-for="k of ['读书会', '亲子阅读', '诗歌朗诵', '自然课堂', '乡土文化', '公益讲座']"
              :key="k"
              :value="k"
            />
          </datalist>
        </label>
        <label
          >活动地点<input
            v-model.trim="form.location"
            required
            maxlength="80"
            placeholder="例如 儿童阅读区"
        /></label>
        <label>开始时间<input type="datetime-local" v-model="form.startsAt" required /></label>
        <label>结束时间<input type="datetime-local" v-model="form.endsAt" required /></label>
        <label
          >活动负责人<input v-model.trim="form.host" required maxlength="40" placeholder="负责人姓名"
        /></label>
        <label
          >人数上限<input v-model.number="form.capacity" type="number" required min="1" max="10000"
        /></label>
        <label class="span-2"
          >活动介绍<textarea
            v-model="form.description"
            maxlength="3000"
            rows="4"
            placeholder="介绍活动主题、适合人群和注意事项"
          ></textarea>
        </label>
      </div>
      <div class="form-actions">
        <button class="btn" type="button" @click="emit('close')">取消</button
        ><button class="btn primary" :disabled="busy">保存草稿</button>
      </div>
    </form>
  </Modal>
</template>

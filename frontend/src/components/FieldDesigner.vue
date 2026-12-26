<script setup lang="ts">
/** 在线表单与代码生成器共用的字段设计面板。字段顺序决定表单展示顺序，也决定生成模块的列顺序。 */
import {
  ArrowUp,
  ArrowDown,
  Trash2,
  Plus,
  Type,
  AlignLeft,
  Hash,
  CalendarDays,
  ListChecks,
  SquareCheck,
} from '@lucide/vue'
import type { Field, FieldType } from '../types'
const fields = defineModel<Field[]>({ required: true })
const types = [
  { key: 'text', label: '单行文本', icon: Type },
  { key: 'textarea', label: '多行文本', icon: AlignLeft },
  { key: 'integer', label: '整数', icon: Hash },
  { key: 'decimal', label: '小数', icon: Hash },
  { key: 'date', label: '日期', icon: CalendarDays },
  { key: 'select', label: '下拉单选', icon: ListChecks },
  { key: 'checkbox', label: '勾选框', icon: SquareCheck },
] as const

/** 生成一个未占用的字段代码。下拉单选默认提供两个可编辑的候选项。 */
function add(type: FieldType) {
  let id = fields.value.length + 1
  while (fields.value.some((f) => f.key === 'field' + id)) id++
  fields.value.push({
    key: 'field' + id,
    label: types.find((t) => t.key === type)!.label,
    type,
    required: false,
    options: type === 'select' ? ['选项一', '选项二'] : [],
  })
}

/** 只调整显示顺序，保留字段对象及其 key，避免原来输入的值对应到错误字段。 */
function move(i: number, offset: number) {
  const item = fields.value.splice(i, 1)[0]
  fields.value.splice(i + offset, 0, item)
}

/** 兼容中文和英文逗号，保存时由后端统一检查空值与重复选项。 */
function options(e: Event, f: Field) {
  f.options = (e.target as HTMLInputElement).value.split(/[，,]/)
}
</script>
<template>
  <div class="stack compact">
    <div class="row-between">
      <h3>字段设计</h3>
      <small>{{ fields.length }} / 30 个字段</small>
    </div>
    <div class="field-palette">
      <button
        type="button"
        v-for="t in types"
        :key="t.key"
        :disabled="fields.length >= 30"
        @click="add(t.key)"
      >
        <component :is="t.icon" />{{ t.label }}<Plus />
      </button>
    </div>
    <article v-for="(f, i) of fields" :key="i" class="field-card">
      <div class="row-between">
        <b>字段 {{ i + 1 }}</b>
        <div class="actions">
          <label class="check"><input type="checkbox" v-model="f.required" />必填</label>
          <button type="button" class="icon-btn" aria-label="上移" :disabled="!i" @click="move(i, -1)">
            <ArrowUp />
          </button>
          <button
            type="button"
            class="icon-btn"
            aria-label="下移"
            :disabled="i === fields.length - 1"
            @click="move(i, 1)"
          >
            <ArrowDown />
          </button>
          <button type="button" class="icon-btn danger" aria-label="删除字段" @click="fields.splice(i, 1)">
            <Trash2 />
          </button>
        </div>
      </div>
      <div class="field-inputs">
        <label>标题<input v-model="f.label" required maxlength="40" placeholder="字段标题" /></label>
        <label
          >字段名<input
            v-model="f.key"
            required
            pattern="[a-z][A-Za-z0-9]{0,29}"
            maxlength="30"
            title="小写字母开头，限英文和数字"
            placeholder="小写字母开头"
        /></label>
        <label
          >类型<select
            v-model="f.type"
            @change="f.type === 'select' && !f.options.length && (f.options = ['选项一', '选项二'])"
          >
            <option v-for="t of types" :value="t.key" :key="t.key">{{ t.label }}</option>
          </select></label
        >
      </div>
      <label v-if="f.type === 'select'"
        >选项内容（使用逗号分隔）<input :value="f.options.join(',')" @input="options($event, f)" required
      /></label>
    </article>
  </div>
</template>

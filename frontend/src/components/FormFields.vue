<script setup lang="ts">
/** 把七种字段定义渲染为可填写控件。按 field.key 保存答案，勾选框也以字符串提交，与 FormSchema.answers 一致。 */
import type { Field } from '../types'
defineProps<{ fields: Field[] }>()
const answers = defineModel<Record<string, string>>({ required: true })
</script>
<template>
  <div class="stack" v-if="fields.length">
    <template v-for="(field, i) in fields" :key="i">
      <label class="check" v-if="field.type === 'checkbox'">
        <input
          type="checkbox"
          v-model="answers[field.key]"
          true-value="true"
          false-value="false"
          :required="field.required"
        />
        {{ field.label }}<span class="required" v-if="field.required">*</span>
      </label>
      <label v-else>
        <span class="break">{{ field.label }}<span class="required" v-if="field.required">*</span></span>
        <textarea
          v-if="field.type === 'textarea'"
          v-model="answers[field.key]"
          :required="field.required"
          maxlength="3000"
          rows="3"
          placeholder="请输入内容"
        ></textarea>
        <select v-else-if="field.type === 'select'" :required="field.required" v-model="answers[field.key]">
          <option value="">请选择</option>
          <option v-for="(s, j) in field.options" :key="j" :value="s">{{ s }}</option>
        </select>
        <input
          v-else-if="field.type === 'integer' || field.type === 'decimal'"
          type="text"
          inputmode="decimal"
          :pattern="field.type === 'integer' ? '-?[0-9]{1,12}' : '-?[0-9]{1,12}([.][0-9]{1,4})?'"
          :placeholder="field.type === 'integer' ? '请输入整数' : '最多保留四位小数'"
          v-model="answers[field.key]"
          :required="field.required"
        />
        <input
          v-else
          v-model="answers[field.key]"
          :type="field.type === 'date' ? 'date' : 'text'"
          maxlength="200"
          placeholder="请输入内容"
          :required="field.required"
        />
      </label>
    </template>
  </div>
  <p class="muted" v-else>添加字段后可查看表单效果</p>
</template>

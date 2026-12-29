<script setup lang="ts">
/** 代码生成器。可手填字段或从在线表单导入，先预览文件，确认后再下载 ZIP 供开发者接入。 */
import { ref, watch, onMounted } from 'vue'
import { FileCode2, Download, Copy, Eye } from '@lucide/vue'
import { api, can, download, notify, run, useAction } from '../api'
import type { Field, FormDef } from '../types'
import FieldDesigner from '../components/FieldDesigner.vue'
import PageTitle from '../components/PageTitle.vue'
const fields = ref<Field[]>([
  { key: 'donorName', label: '捐赠人', type: 'text', required: true, options: [] },
  { key: 'bookCount', label: '捐赠册数', type: 'integer', required: true, options: [] },
  { key: 'donatedOn', label: '捐赠日期', type: 'date', required: true, options: [] },
])
const title = ref('图书捐赠台账')
const moduleName = ref('book_donation')
const forms = ref<FormDef[]>([])
const imported = ref(0)
const files = ref<Record<string, string>>({})
const file = ref('')
const { busy, execute } = useAction()
onMounted(() => {
  if (can('form.edit'))
    void run(async () => {
      forms.value = await api('/forms')
    })
})

/** 复制表单字段并生成候选模块名，修改生成器的字段不会改动原表单。 */
function useForm() {
  const f = forms.value.find((item) => item.id === imported.value)
  if (f) {
    fields.value = JSON.parse(JSON.stringify(f.fields))
    title.value = f.name.slice(0, 40)
    moduleName.value = 'form_' + String.fromCharCode(97 + (f.id % 26)) + f.id
  }
}
// 字段、模块名或标题有改动后，预览文件需要重新生成。
watch(
  [fields, title, moduleName],
  () => {
    files.value = {}
    file.value = ''
  },
  { deep: true },
)

/** 预览和下载使用同一份请求内容，保证字段顺序一致。 */
function body() {
  return { title: title.value, module: moduleName.value, fields: fields.value }
}

/** 向后端请求文件路径与内容，字段发生变化时旧预览会自动清空。 */
function preview() {
  void execute(async () => {
    files.value = await api('/generator/preview', 'POST', body())
    file.value = Object.keys(files.value)[0]
    notify('已生成 ' + Object.keys(files.value).length + ' 个文件')
  })
}

/** 下载包含 Java、Vue、SQL 和接入说明的压缩包，不会直接执行 SQL。 */
function zip() {
  void execute(() => download('/generator/download', moduleName.value + '.zip', body()))
}

/** 将当前选中文件的内容写入剪贴板，便于在 IDE 中查看和对比。 */
async function copy() {
  await run(async () => {
    await navigator.clipboard.writeText(files.value[file.value])
    notify('已复制代码')
  })
}
</script>
<template>
  <PageTitle title="代码生成器" subtitle="配置字段后可预览与下载源代码，生成过程不会执行 SQL 或修改项目">
    <button class="btn" :disabled="busy || !fields.length" form="generator-form" type="submit">
      <Eye />生成预览
    </button>
    <button class="btn primary" :disabled="busy || !file" @click="zip"><Download />下载 ZIP</button>
  </PageTitle>
  <div class="editor-grid generator">
    <form id="generator-form" class="panel padded stack" @submit.prevent="preview">
      <label v-if="forms.length"
        >从在线表单导入字段
        <select v-model="imported" @change="useForm">
          <option :value="0">手动设计</option>
          <option v-for="f in forms" :key="f.id" :value="f.id">{{ f.name }} · v{{ f.rev }}</option>
        </select>
      </label>
      <div class="form-grid">
        <label>业务名称<input required maxlength="40" v-model.trim="title" /></label>
        <label
          >模块名<input
            required
            pattern="[a-z][a-z0-9_]{1,31}"
            title="小写字母开头，使用英文、数字和下划线"
            v-model.trim="moduleName"
            maxlength="32"
        /></label>
      </div>
      <FieldDesigner v-model="fields" />
      <button :disabled="busy || !fields.length" class="btn primary"><Eye />生成预览</button>
    </form>
    <aside class="panel preview-pane code-panel">
      <div class="panel-head">
        <h2><FileCode2 />源码预览</h2>
        <button v-if="file" class="link" @click="copy"><Copy />复制</button>
      </div>
      <template v-if="file">
        <div class="code-tabs">
          <button
            :class="{ active: file === name }"
            v-for="(_, name) of files"
            :key="name"
            @click="file = String(name)"
          >
            {{ String(name).split('/').pop() }}
          </button>
        </div>
        <p class="code-path">{{ file }}</p>
        <pre tabindex="0"><code>{{files[file]}}</code></pre>
      </template>
      <div v-else class="generator-guide">
        <p>点击「生成预览」查看以下文件，修改字段后请重新生成。</p>
        <div
          v-for="(item, i) in [
            'Controller 控制器',
            'Service 业务接口',
            'ServiceImpl 业务实现类',
            'Entity 数据库实体',
            '每个模块生成一个 Mapper 类，使用 MyBatis-Plus 读写数据',
            'Vue 3 列表与编辑页面',
            '数据库建表脚本',
            '模块接入说明',
          ]"
          :key="item"
        >
          <span>{{ i + 1 }}</span
          >{{ item }}
        </div>
      </div>
    </aside>
  </div>
</template>

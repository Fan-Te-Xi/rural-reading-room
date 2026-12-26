<script setup lang="ts">
/** 图书馆藏。列表以书目为单位，打开详情才逐册显示馆藏码。增加册数应走增补入口。 */
import { onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Plus, BookPlus, Pencil, Layers3, Printer } from '@lucide/vue'
import { api, can, params, run, notify, useAction, usePage, dateText, confirmAction } from '../api'
import type { Book, Copy } from '../types'
import PageTitle from '../components/PageTitle.vue'
import BookCover from '../components/BookCover.vue'
import SearchBox from '../components/SearchBox.vue'
import EmptyState from '../components/EmptyState.vue'
import Pager from '../components/Pager.vue'
import Modal from '../components/Modal.vue'
import Status from '../components/Status.vue'

const route = useRoute()
const q = ref(String(route.query.q || ''))
const category = ref('')
const available = ref(false)
const categories = ref<string[]>([])
const query = () => ({ q: q.value, category: category.value, available: available.value })
const { data, loading, load, search } = usePage<Book>('/books', query)
watch(q, search)
watch([category, available], () => load())
const detail = ref<Book>()
const modal = ref<'edit' | 'inventory' | 'more' | ''>('')
const { busy, execute } = useAction()
const blank = () => ({
  title: '',
  author: '',
  isbn: '',
  publisher: '',
  category: '',
  shelf: '',
  quantity: 1,
  rev: 0,
})
const form = ref(blank())
const current = ref(0)
const quantity = ref(1)
const barcode = ref('')
const options = ['文学', '儿童文学', '农业科技', '自然科学', '乡土文化', '历史传记', '生活健康']

/** 读取已有类别，入库或编辑后同步更新筛选项。 */
async function categoriesList() {
  categories.value = await api('/books/categories')
}

/** 新增和编辑共用弹窗，复制当前版本以便后端检查并发修改。 */
function edit(b?: Book) {
  current.value = b?.id || 0
  form.value = b
    ? {
        title: b.title,
        author: b.author,
        isbn: b.isbn || '',
        publisher: b.publisher,
        category: b.category,
        shelf: b.shelf,
        quantity: 1,
        rev: b.rev,
      }
    : blank()
  modal.value = 'edit'
}

/** 按书目 id 查询复本列表，在此选择具体一册办理借阅、维修或注销。 */
function showBook(id: number) {
  void run(async () => {
    detail.value = await api<Book>('/books/' + id)
    modal.value = 'inventory'
  })
}

/** 新建书目时同时入库并显示新馆藏码。修改书目时只提交书目字段。 */
function save() {
  void execute(async () => {
    detail.value = await api<Book>(
      current.value ? '/books/' + current.value : '/books',
      current.value ? 'PUT' : 'POST',
      form.value,
    )
    modal.value = current.value ? '' : 'inventory'
    notify(current.value ? '书目信息已更新' : '入库成功，已生成馆藏码')
    if (!current.value) {
      q.value = ''
      category.value = ''
      available.value = false
    }
    await Promise.all([load(current.value ? data.value.page : 1), categoriesList()])
  })
}

/** 重置增补表单，避免误用上次输入的自定义馆藏码。 */
function more() {
  quantity.value = 1
  barcode.value = ''
  modal.value = 'more'
}

/** 将新增实物关联到已有书目，刷新详情和列表中的可借数量。 */
function add() {
  void execute(async () => {
    detail.value = await api<Book>('/books/' + detail.value!.id + '/copies', 'POST', {
      quantity: quantity.value,
      barcode: barcode.value,
    })
    modal.value = 'inventory'
    notify('馆藏增加成功')
    await load(data.value.page)
  })
}

/** 注销前再次确认。状态改变后重新读取详情，保留以往流通记录。 */
async function change(copy: Copy, state: string) {
  if (
    state === 'RETIRED' &&
    !(await confirmAction(
      '注销馆藏',
      '确认注销 ' + copy.barcode + '？注销后此册将不计入馆藏总量，历史记录仍保留。',
    ))
  )
    return
  void execute(async () => {
    await api('/copies/' + copy.id + '/state', 'PUT', { state })
    detail.value = await api<Book>('/books/' + detail.value!.id)
    notify('馆藏状态已更新')
    await load(data.value.page)
  })
}

/** 调用系统打印窗口，打印版式和馆藏码标签由 modules.css 的打印规则控制。 */
function print() {
  window.print()
}
onMounted(() => {
  void run(categoriesList)
})
</script>
<template>
  <PageTitle title="图书馆藏" :subtitle="'共 ' + data.total + ' 种图书，按馆藏码管理每一册'">
    <button v-if="can('book.edit')" class="btn primary" @click="edit()"><BookPlus />图书入库</button>
  </PageTitle>
  <section class="panel">
    <div class="toolbar">
      <SearchBox v-model="q" placeholder="书名、作者、ISBN 或馆藏码" />
      <select v-model="category" aria-label="图书分类">
        <option value="">全部分类</option>
        <option v-for="c in categories" :key="c">{{ c }}</option>
      </select>
      <label class="check"><input type="checkbox" v-model="available" />只看可借</label>
    </div>
    <div class="table-scroll">
      <table class="records">
        <thead>
          <tr>
            <th>图书名称 / 作者</th>
            <th>已借出</th>
            <th>分类</th>
            <th>馆藏位置</th>
            <th>可借 / 总册数</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="b in data.items" :key="b.id">
            <td>
              <div class="flex">
                <BookCover :title="b.title" />
                <div class="text-2">
                  <button class="title-cell" @click="showBook(b.id)">{{ b.title }}</button
                  ><small>{{ b.author }}{{ b.isbn ? ' · ISBN ' + b.isbn : '' }}</small>
                </div>
              </div>
            </td>
            <td data-label="已借出">{{ b.onLoan }} 册</td>
            <td data-label="分类">
              <span class="tag green">{{ b.category }}</span>
            </td>
            <td data-label="位置">{{ b.shelf }}</td>
            <td data-label="可借 / 总册数">
              <b :class="b.available ? 'accent' : 'danger'">{{ b.available }}</b> / {{ b.total }}
            </td>
            <td>
              <div class="actions">
                <button class="link" @click="showBook(b.id)">查看馆藏</button>
                <button v-if="can('book.edit')" class="link" @click="edit(b)">编辑</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <EmptyState v-if="!data.items.length" :loading="loading" message="未找到匹配的图书" />
    </div>
    <Pager :data="data" @change="load" />
  </section>
  <Modal v-if="modal === 'edit'" :title="current ? '编辑书目' : '图书入库'" @close="modal = ''">
    <form class="stack" @submit.prevent="save">
      <div class="form-grid">
        <label class="span-2"
          >图书名称<input v-model.trim="form.title" required maxlength="120" placeholder="请输入书名"
        /></label>
        <label
          >作者<input v-model.trim="form.author" required maxlength="80" placeholder="作者或编写单位"
        /></label>
        <label
          >分类<input
            v-model.trim="form.category"
            required
            maxlength="30"
            list="categories"
            placeholder="输入或选择分类"
        /></label>
        <datalist id="categories">
          <option v-for="c in [...new Set([...categories, ...options])]" :key="c" :value="c" />
        </datalist>
        <label
          >ISBN（选填）<input v-model.trim="form.isbn" maxlength="25" placeholder="10 或 13 位"
        /></label>
        <label
          >出版社（选填）<input v-model.trim="form.publisher" maxlength="100" placeholder="出版单位"
        /></label>
        <label
          >馆藏位置<input v-model.trim="form.shelf" required maxlength="50" placeholder="例如 A 区 · 01 架"
        /></label>
        <label v-if="!current"
          >入库册数<input type="number" required v-model.number="form.quantity" min="1" max="100"
        /></label>
      </div>
      <div v-if="!current" class="hint">每册自动分配独立馆藏码。已有书目可在“查看馆藏”中增加复本。</div>
      <div class="form-actions">
        <button class="btn" type="button" @click="modal = ''">取消</button
        ><button class="btn primary" :disabled="busy">{{ current ? '保存修改' : '确认入库' }}</button>
      </div>
    </form>
  </Modal>
  <Modal v-if="modal === 'inventory' && detail" title="馆藏详情" wide @close="modal = ''">
    <div class="stack inventory">
      <div class="dialog-title">
        <BookCover :title="detail.title" />
        <div class="grow">
          <h3>{{ detail.title }}</h3>
          <p>{{ detail.author }} · {{ detail.category }} · {{ detail.shelf }}</p>
          <p>{{ detail.publisher || '未填写出版社' }} · ISBN {{ detail.isbn || '未填写' }}</p>
        </div>
        <button v-if="can('book.edit')" class="btn small-btn" @click="edit(detail)"><Pencil />编辑</button>
      </div>
      <div class="row-between wrap">
        <h3 class="inline"><Layers3 />可借 {{ detail.available }} / {{ detail.total }} 册</h3>
        <div class="actions" v-if="can('book.edit')">
          <button class="btn small-btn" @click="print"><Printer />打印标签</button>
          <button class="btn primary small-btn" @click="more"><Plus />增加复本</button>
        </div>
      </div>
      <div class="table-scroll">
        <table class="compact-table records">
          <thead>
            <tr>
              <th>馆藏码</th>
              <th>入库日期</th>
              <th>状态</th>
              <th v-if="can('book.edit') || can('loan.edit')">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="c in detail.copies" :key="c.id">
              <td class="cell-code">{{ c.barcode }}</td>
              <td data-label="入库日期">{{ dateText(c.createdAt, true) }}</td>
              <td data-label="状态"><Status :state="c.state" /></td>
              <td v-if="can('book.edit') || can('loan.edit')">
                <div class="actions">
                  <RouterLink
                    v-if="c.state === 'AVAILABLE' && can('loan.edit')"
                    class="link"
                    :to="'/loans' + params({ action: 'borrow', barcode: c.barcode })"
                    >借出</RouterLink
                  >
                  <RouterLink
                    v-if="c.state === 'ON_LOAN' && can('loan.edit')"
                    class="link"
                    :to="'/loans' + params({ action: 'return', q: c.barcode })"
                    >还书</RouterLink
                  >
                  <template v-if="can('book.edit') && c.state !== 'ON_LOAN'">
                    <button
                      v-if="c.state === 'AVAILABLE'"
                      class="link"
                      :disabled="busy"
                      @click="change(c, 'REPAIR')"
                    >
                      送修
                    </button>
                    <button v-else class="link" :disabled="busy" @click="change(c, 'AVAILABLE')">
                      重新上架
                    </button>
                    <button
                      v-if="c.state !== 'RETIRED'"
                      class="link danger"
                      :disabled="busy"
                      @click="change(c, 'RETIRED')"
                    >
                      注销
                    </button>
                  </template>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="print-labels">
        <div v-for="c in detail.copies?.filter((i) => i.state !== 'RETIRED')" :key="c.id">
          <b>{{ detail.title }}</b
          ><span>{{ detail.shelf }}</span
          ><strong>{{ c.barcode }}</strong>
        </div>
      </div>
    </div>
  </Modal>
  <Modal v-if="modal === 'more' && detail" title="增加复本" small @close="modal = 'inventory'">
    <form class="stack" @submit.prevent="add">
      <b>《{{ detail.title }}》</b>
      <label
        >新增册数<input
          type="number"
          required
          v-model.number="quantity"
          min="1"
          max="100"
          @change="quantity !== 1 && (barcode = '')"
      /></label>
      <label v-if="quantity === 1"
        >自定义馆藏码（选填）<input v-model.trim="barcode" maxlength="40" placeholder="留空自动生成"
      /></label>
      <button class="btn primary" :disabled="busy">确认增加</button>
    </form>
  </Modal>
</template>

<script setup lang="ts">
import { computed,ref,watch,onMounted } from 'vue'
import { CalendarDays,ChevronRight,ScanLine } from '@lucide/vue'
import { api,run,notify,useAction,usePage,addDays,session } from '../api'
import type { Book,Loan,Member,Settings } from '../types'
import Modal from './Modal.vue'
import MemberPicker from './MemberPicker.vue'
import BookCover from './BookCover.vue'
import SearchBox from './SearchBox.vue'
import EmptyState from './EmptyState.vue'
const props=defineProps<{rules:Settings;card?:string;barcode?:string}>()
const emit=defineEmits<{close:[];done:[loan:Loan]}>()
const member=ref<Member>()
const selected=ref<Book>()
const code=ref('')
const q=ref(props.barcode||'')
const {busy,execute}=useAction()
const {data,loading,search}=usePage<Book>('/books',()=>({q:q.value,available:true}),4)
const free=computed(()=>selected.value?.copies?.filter(c=>c.state==='AVAILABLE')||[])
const blocked=computed(()=>member.value && (member.value.borrowed>=props.rules.loanLimit?'借阅数量已达上限':member.value.overdue&&props.rules.blockOverdue?'请先归还逾期图书':''))
watch(q,search)
async function pick(b:Book) {
  await run(async()=>{
    const result=await api<Book>('/books/'+b.id)
    const candidate=q.value.trim().toUpperCase()
    const exact=result.copies?.find(c=>c.barcode===candidate)
    if(exact && exact.state!=='AVAILABLE')throw new Error('所选馆藏码目前不可借')
    selected.value=result
    code.value=exact?.barcode||free.value[0]?.barcode||''
  })
}
function selectOnly(){if(data.value.items.length===1)void pick(data.value.items[0])}
onMounted(()=>{if(props.barcode){
  const stop=watch(data,()=>{stop();selectOnly()})
}})
function save(){
  if(!member.value||!code.value||blocked.value)return
  void execute(async()=>{
    const result=await api<Loan>('/loans','POST',{cardNo:member.value!.cardNo,barcode:code.value})
    notify('已借出《'+result.title+'》，请于 '+result.dueDate+' 前归还')
    emit('done',result)
  })
}
</script>
<template>
<Modal title="借书登记" @close="emit('close')">
  <div class="stack">
    <div class="stack compact">
      <h3>选择读者</h3>
      <MemberPicker v-model="member" :initial="card" hide-default/>
      <small v-if="blocked" class="danger">{{blocked}}</small>
    </div>
    <div class="stack compact">
      <h3>选择图书</h3>
      <template v-if="selected">
        <div class="pick-item"><BookCover :title="selected.title"/><div class="grow"><b>{{selected.title}}</b>
        <small>{{selected.author}} · {{selected.shelf}}</small></div><button class="link" @click="selected=undefined;code='';q=''">更换</button></div>
        <label><span class="inline"><ScanLine/>馆藏码</span>
          <select v-model="code" required><option v-for="copy in free" :key="copy.id">{{copy.barcode}}</option></select>
          <small>请与书上的馆藏码核对，确保借出对应的这一册。</small>
        </label>
      </template>
      <template v-else>
        <SearchBox v-model="q" placeholder="扫描馆藏码或输入书名、ISBN" @keydown.enter.prevent="selectOnly"/>
        <div class="pick-list" v-if="q">
          <button v-for="book in data.items" :key="book.id" @click="pick(book)">
            <BookCover :title="book.title"/><div class="grow"><b>{{book.title}}</b><small>{{book.author}} · {{book.shelf}}</small></div>
            <span class="tag green">可借 {{book.available}}</span><ChevronRight/>
          </button>
          <EmptyState v-if="!data.items.length" :loading="loading" message="未找到可借图书，请核对馆藏码或书名"/>
        </div>
      </template>
    </div>
    <div class="hint"><div class="inline"><CalendarDays/>应还日期 <b>{{addDays(rules.loanDays,session.today)}}</b></div>
      <div>借期 {{rules.loanDays}} 天 · 每位读者最多借 {{rules.loanLimit}} 册 · 最多续借 {{rules.renewLimit}} 次</div>
    </div>
  </div>
  <template #footer>
    <button class="btn" @click="emit('close')">取消</button>
    <button class="btn primary" :disabled="busy||!code||!member||!!blocked" @click="save">确认借出</button>
  </template>
</Modal>
</template>

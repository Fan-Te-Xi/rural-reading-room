<script setup lang="ts">
import { ref,computed,onMounted,onBeforeUnmount,watch } from 'vue'
import { useRoute } from 'vue-router'
import { PanelLeft,Search,Bell,ChevronDown,LogOut,KeyRound,Menu,X,MapPin,BookOpen,UserRound,
  ArrowRight,ClipboardCheck,Clock3,ChevronRight,LibraryBig } from '@lucide/vue'
import { api,can,session,inbox,run,refreshInbox,refreshSession,notify,useAction,params } from '../api'
import type { Book,Member,Page } from '../types'
import { pages,router,home } from '../router'
import Modal from './Modal.vue'
import SearchBox from './SearchBox.vue'

const route=useRoute()
const visiblePages=computed(()=>pages.filter(p=>can(p.permission)))
const groups=computed(()=>{
  const categories=new Map<string,typeof pages>()
  visiblePages.value.forEach(p=>{
    const group=can('self')?'读者服务':p.group
    if(!categories.has(group)) categories.set(group,[])
    categories.get(group)!.push(p)
  })
  return [...categories]
})
const small=ref(false)
const drawer=ref(false)
const menu=ref('')
const password=ref(false)
const current=ref('')
const next=ref('')
const repeat=ref('')
const searchOpen=ref(false)
const search=ref('')
const matches=computed(()=>visiblePages.value.filter(p=>p.title.includes(search.value.trim())))
const results=ref<{books:Book[];members:Member[]}>({books:[],members:[]})
const {busy,execute}=useAction()
const searching=ref(false)
let timer=0,update=0,searchId=0
const unread=computed(()=>inbox.tasks+inbox.overdue)
function close(){menu.value='';drawer.value=false}
function openMenu(name:string){menu.value=menu.value===name?'':name}
function find(){menu.value='';search.value='';searchOpen.value=true}
function go(path:string,q?:string){
  close();searchOpen.value=false
  void router.push(q?{path,query:{q}}:path)
}
function key(e:KeyboardEvent){
  if((e.ctrlKey||e.metaKey) && e.key.toLowerCase()==='k' && !document.querySelector('[role=dialog]')){
    e.preventDefault();find()
  }
  if(e.key==='Escape')close()
}
function clickOutside(e:MouseEvent){
  if(!(e.target as Element).closest('.pop-wrap'))menu.value=''
}
function signOut(isChange=false){
  void execute(async()=>{
    if(isChange){
      if(next.value!==repeat.value) throw new Error('两次输入的密码不一致')
      await api('/auth/password','POST',{current:current.value,next:next.value})
      notify('密码已修改，请重新登录')
    } else await api('/auth/logout','POST')
    password.value=false
    session.user=null
    await refreshSession()
  })
}
async function sync(){
  await run(async()=>{
    await refreshSession()
    if(session.user){
      if(!can(route.meta.permission as string)) await router.replace(home())
      await refreshInbox()
    }
  })
}
watch(search,()=>{
  const id=++searchId
  clearTimeout(timer)
  const q=search.value.trim()
  results.value={books:[],members:[]}
  searching.value=!!q
  if(!q)return
  timer=window.setTimeout(async()=>{
    const data=await run(async()=>{
      const query=params({q,size:4})
      const [books,members]=await Promise.all([
        can('book.read')?api<Page<Book>>('/books'+query):null,
        can('member.read')?api<Page<Member>>('/members'+query):null
      ])
      return {books:books?.items||[],members:members?.items||[]}
    })
    if(id===searchId) {if(data)results.value=data;searching.value=false}
  },220)
})
watch(()=>route.fullPath,()=>{close();void run(refreshInbox)})
onMounted(()=>{
  document.addEventListener('keydown',key)
  document.addEventListener('click',clickOutside)
  void run(refreshInbox)
  update=window.setInterval(()=>{if(!document.hidden) void sync()},60000)
})
onBeforeUnmount(()=>{
  document.removeEventListener('keydown',key);document.removeEventListener('click',clickOutside)
  clearTimeout(timer);clearInterval(update)
})
</script>
<template>
<div class="shell" :class="{collapsed:small,drawer}">
  <div v-if="drawer" class="drawer-bg" @click="close"></div>
  <aside class="side">
    <div class="sidebar-logo">
      <RouterLink class="brand" :to="home()" @click="close"><img src="/logo.svg" alt=""/><b>青禾书屋</b></RouterLink>
      <button class="icon-btn mobile-only" aria-label="关闭菜单" @click="close"><X/></button>
    </div>
    <nav>
      <section v-for="[group,items] of groups" :key="group" class="nav-group">
        <p>{{group}}</p>
        <RouterLink v-for="item in items" :key="item.path" :to="item.path" @click="close" class="nav-item" :title="item.title">
          <component :is="item.icon"/><span>{{item.title}}</span>
          <b v-if="item.path==='/flows' && inbox.tasks">{{inbox.tasks}}</b>
        </RouterLink>
      </section>
    </nav>
    <div class="side-base">
      <div class="tiny-land"></div><span><LibraryBig/>乡村公益书屋</span>
    </div>
  </aside>
  <div class="page-wrap">
    <header class="top">
      <div class="top-left">
        <button aria-label="折叠菜单" class="icon-btn desktop-only" @click="small=!small"><PanelLeft/></button>
        <button aria-label="展开菜单" class="icon-btn mobile-only" @click="drawer=true"><Menu/></button>
        <i></i>
        <span class="room-name"><MapPin/>{{session.roomName}}</span>
      </div>
      <div class="top-actions">
        <button class="omni" aria-label="全局搜索" @click="find"><Search/><span>搜索图书、读者或菜单</span><kbd>Ctrl K</kbd></button>
        <div class="pop-wrap">
          <button class="icon-btn bell" aria-label="待办提醒" @click="openMenu('inbox')"><Bell/><b v-if="unread"></b></button>
          <div v-if="menu==='inbox'" class="popover notifications">
            <h3>待办提醒</h3>
            <button v-if="inbox.tasks" @click="go('/flows?tab=todo')"><ClipboardCheck/>待审批申请 <b>{{inbox.tasks}}</b><ChevronRight/></button>
            <button v-if="inbox.overdue" @click="go((can('self')?'/mine':'/loans')+'?state=overdue')"><Clock3/>逾期未还 <b>{{inbox.overdue}}</b><ChevronRight/></button>
            <p v-if="!unread">已处理所有待办</p>
          </div>
        </div>
        <i></i>
        <div class="pop-wrap">
          <button aria-label="个人菜单" class="profile" @click="openMenu('user')">
            <span class="avatar">{{session.user?.displayName.slice(0,1)}}</span>
            <span class="profile-info">{{session.user?.displayName}}<small>{{session.user?.roleLabel}}</small></span><ChevronDown/>
          </button>
          <div class="popover" v-if="menu==='user'">
            <h3>{{session.user?.username}}</h3>
            <button @click="menu='';password=true;current='';next='';repeat=''"><KeyRound/>修改密码</button>
            <button @click="signOut()" :disabled="busy"><LogOut/>退出登录</button>
          </div>
        </div>
      </div>
    </header>
    <main class="content">
      <RouterView :key="route.fullPath" />
    </main>
  </div>
</div>
<Modal v-if="password" title="修改密码" small @close="password=false">
  <form class="stack" @submit.prevent="signOut(true)">
    <label>当前密码<input autocomplete="current-password" v-model="current" required type="password"></label>
    <label>新密码<input autocomplete="new-password" v-model="next" required minlength="10" maxlength="72" type="password" placeholder="至少 10 个字符"></label>
    <label>确认新密码<input autocomplete="new-password" v-model="repeat" required minlength="10" maxlength="72" type="password"></label>
    <button class="btn primary" :disabled="busy">修改并重新登录</button>
  </form>
</Modal>
<Modal v-if="searchOpen" title="全局搜索" @close="searchOpen=false">
  <div class="global-search">
    <SearchBox v-model="search" placeholder="输入书名、馆藏码、读者姓名、证号或菜单"/>
    <template v-if="results.books.length"><h4>图书</h4>
      <button v-for="b in results.books" :key="b.id" @click="go('/books',b.title)"><BookOpen/>{{b.title}}<small>{{b.author}} · 可借 {{b.available}} 册</small></button>
    </template>
    <template v-if="results.members.length"><h4>读者</h4>
      <button v-for="m in results.members" :key="m.id" @click="go('/members',m.cardNo)"><UserRound/>{{m.name}}<small>{{m.cardNo}}</small></button>
    </template>
    <template v-if="matches.length"><h4>菜单</h4>
      <button v-for="item of matches" :key="item.path" @click="go(item.path)"><component :is="item.icon"/>{{item.title}}<ArrowRight/></button>
    </template>
    <p v-if="!matches.length&&!results.books.length&&!results.members.length">{{searching?'正在搜索…':'没有匹配的记录'}}</p>
  </div>
</Modal>
</template>

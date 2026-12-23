import { reactive, ref, shallowRef, onBeforeUnmount, onMounted } from 'vue'
import type { Session, Page } from './types'

export const session = reactive<Session>({user:null,token:'',roomName:'青禾村公益书屋',demo:false,today:'',now:''})
export const inbox = reactive({ tasks:0, overdue:0 })
export const can = (right?: string) => !right || !!session.user?.permissions.includes(right)
export const notice = ref<{message:string; type:'ok'|'error'}>()
let toastTimer = 0
export function notify(message:string, type:'ok'|'error'='ok') {
  notice.value = {message,type}
  clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { notice.value = undefined },type==='ok'?2800:5600)
}
export const confirmation = shallowRef<{title:string;message:string;resolve:(value:boolean)=>void}>()
export function confirmAction(title:string,message:string):Promise<boolean> {
  return new Promise(resolve => { confirmation.value = {title,message,resolve} })
}
export function answer(value:boolean) {
  confirmation.value?.resolve(value)
  confirmation.value=undefined
}
async function request(path:string,method:string,body?:unknown) {
  const headers:Record<string,string>={}
  if(body!==undefined) headers['Content-Type']='application/json'
  if(method!=='GET') headers['X-CSRF-TOKEN']=session.token
  let res: Response
  try {
    res=await fetch('/api'+path,{method,headers,credentials:'same-origin',body:body===undefined?undefined:JSON.stringify(body)})
  } catch { throw new Error('连接不到服务，请检查网络和后端运行状态') }
  if(!res.ok) {
    const info=await res.json().catch(()=>({}))
    if(res.status===401 && path!=='/auth/login') { session.user=null; void refreshSession().catch(()=>{}) }
    if(res.status===403 && path!=='/auth/session' && !session.user) void refreshSession().catch(()=>{})
    throw new Error(info.message || '操作未完成，请重试（'+res.status+'）')
  }
  return res
}
export async function api<T=void>(path:string,method='GET',body?:unknown):Promise<T> {
  const res=await request(path,method,body)
  const data=await res.text()
  return (data ? JSON.parse(data) : undefined) as T
}
export async function download(path:string,filename:string,body?:unknown) {
  const res=await request(path,body===undefined?'GET':'POST',body)
  const url=URL.createObjectURL(await res.blob())
  const link=document.createElement('a')
  link.href=url
  link.download=filename
  link.click()
  window.setTimeout(()=>URL.revokeObjectURL(url),3000)
}
export async function refreshSession() {
  const data=await api<Session>('/auth/session')
  Object.assign(session,data)
}
export async function refreshInbox() {
  if(session.user) Object.assign(inbox,await api('/inbox'))
}
export async function run<T>(job:()=>Promise<T>):Promise<T|undefined> {
  try { return await job() }
  catch (e) { notify(e instanceof Error?e.message:'操作未完成，请稍后重试','error') }
}
export function useAction(){
  const busy=ref(false)
  async function execute(fn:()=>Promise<unknown>) {
    if(busy.value) return
    busy.value=true
    try { await run(fn) } finally { busy.value=false }
  }
  return {busy,execute}
}
export function params(values:Record<string,unknown>){
  const search=new URLSearchParams()
  for(const [k,v] of Object.entries(values)) if(v!=='' && v!=null) search.set(k,String(v))
  return search.size?'?'+search.toString():''
}
export function usePage<T>(path:string,query:()=>Record<string,unknown>,size=10){
  const data=shallowRef<Page<T>>({items:[],total:0,page:1,size})
  const loading=ref(true)
  let generation=0,timer=0
  async function load(page=1){
    clearTimeout(timer)
    const id=++generation
    loading.value=true
    try {
      const result=await run(()=>api<Page<T>>(path+params({...query(),page,size})))
      if(id!==generation || !result) return
      if(page>1 && !result.items.length) { await load(Math.max(1,Math.ceil(result.total/size))); return }
      data.value=result
    } finally { if(id===generation) loading.value=false }
  }
  function search() { clearTimeout(timer); timer=window.setTimeout(()=>{void load()},250) }
  onMounted(()=>load())
  onBeforeUnmount(()=>{clearTimeout(timer);generation++})
  return {data,loading,load,search}
}

export function dateText(s?:string|null,withYear=false){
  if(!s) return '—'
  return s.slice(withYear?0:5,10).replaceAll('-','/')
}
export function timeText(s?:string|null){ return s?s.slice(11,16):'—' }
export function stamp(s?:string|null){ return s?dateText(s,true)+' '+timeText(s):'—' }
export function dayDiff(date:string,base=session.today) {
  return Math.round((Date.parse(date.slice(0,10))-Date.parse(base.slice(0,10)))/86400000)
}
export function eventDate(starts:string){
  const diff=dayDiff(starts)
  return (diff===0?'今天':diff===1?'明天':dateText(starts))+' '+timeText(starts)
}
export function numberText(value:number){return value.toLocaleString('zh-CN')}
export function addDays(days:number,date=session.today){
  return new Date(Date.parse(date.slice(0,10))+days*86400000).toISOString().slice(0,10)
}
export function displayAnswer(value:string,type:string) {
  return type==='checkbox'?(value==='true'?'是':'否'):(value||'—')
}

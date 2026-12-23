export interface Actor { id:number; username:string; displayName:string; roleCode:string; roleLabel:string; memberId:number|null; permissions:string[] }
export interface Session { user:Actor|null; token:string; roomName:string; demo:boolean; today:string; now:string }
export interface Page<T> { items:T[]; total:number; page:number; size:number }
export interface Settings { roomName:string; loanDays:number; loanLimit:number; renewLimit:number; blockOverdue:boolean; rev:number }
export interface Copy { id:number; barcode:string; state:string; createdAt:string }
export interface Book { id:number; title:string; author:string; category:string; shelf:string; total:number; available:number; onLoan:number; isbn:string|null; publisher:string; createdAt:string; rev:number; copies?:Copy[] }
export interface Member { id:number; cardNo:string; name:string; village:string; phone:string; joinedOn:string; active:boolean; borrowed:number; overdue:number; rev:number }
export interface Loan { id:number; title:string; author:string; category:string; name:string; memberId:number; cardNo:string; barcode:string; borrowedAt:string; dueDate:string; returnedAt:string|null; renewed:number; state:string; shelf:string }
export interface ReadingEvent { id:number; title:string; kind:string; location:string; host:string; description:string; startsAt:string; endsAt:string; capacity:number; registered:number; attended:number; state:string; rev:number; signed?:boolean; checked?:boolean }
export interface Signup { id:number; memberId:number; name:string; cardNo:string; registeredAt:string; checkedAt:string|null }
export interface DayStat { date:string; borrowed:number; returned:number }
export interface Board {
  today:string; copies:number; titles:number; available:number; loans:number; members:number; events:number
  borrowedToday:number; returnedToday:number; dueToday:number; overdue:number; joinedMonth:number; upcoming:number
  trend:DayStat[]; agenda:ReadingEvent[]; popular:{id:number;title:string;author:string;category:string;times:number}[]
  reminders?:Loan[]
}
export type FieldType='text'|'textarea'|'integer'|'decimal'|'select'|'date'|'checkbox'
export interface Field { key:string; label:string; type:FieldType; required:boolean; options:string[] }
export interface FormDef { id:number; name:string; fields:Field[]; flowId:number|null; flowName:string|null; description:string; published:boolean; entries:number; updatedAt:string; rev:number }
export interface Entry { id:number; formId:number; formName:string; formRev:number; creator:string; createdAt:string; fields:Field[]; answers:Record<string,string>; state:string }
export interface Step { name:string; role:string; allowSelf:boolean }
export interface FlowTemplate { id:number; name:string; purpose:'FORM'|'EVENT'; enabled:boolean; rev:number; nodes:Step[] }
export interface Flow {
  id:number; title:string; flowName:string; purpose:'FORM'|'EVENT'; state:string; objectId:number; stepNo:number
  roleLabel:string; initiator:string; createdAt:string; templateRev:number; nodes:Step[]; canReview:boolean; canWithdraw:boolean
}
export interface FlowDetail extends Flow {
  history:{nodeName:string;actor:string;action:string;createdAt:string;commentText:string}[]
  payload:ReadingEvent & {fields:Field[];answers:Record<string,string>;version:number}
}
export interface Role { code:string; label:string; permissions:string[]; builtIn:boolean; rev:number }
export interface Account { id:number; displayName:string; username:string; roleCode:string; roleLabel:string; memberId:number|null; memberName:string|null; cardNo:string|null; active:boolean; createdAt:string; rev:number }
export interface Audit { id:number; actorName:string; operation:string; target:string; createdAt:string }

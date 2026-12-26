/** 这里是左侧菜单和页面地址的对照表。permission 控制页面入口，接口是否允许访问仍由 Spring Security 判断。 */
import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import {
  LayoutDashboard,
  LibraryBig,
  ArrowRightLeft,
  UsersRound,
  CalendarDays,
  ClipboardCheck,
  FilePenLine,
  Workflow,
  CodeXml,
  ShieldCheck,
  ScrollText,
  Settings,
  BookOpenCheck,
} from '@lucide/vue'
import { can, session } from './api'

const view = (file: string) => () => import(`./views/${file}View.vue`)
export const pages = [
  {
    path: '/dashboard',
    title: '工作台',
    group: '书屋运营',
    icon: LayoutDashboard,
    permission: 'board',
    component: view('Dashboard'),
  },
  {
    path: '/mine',
    title: '我的借阅',
    group: '读者服务',
    icon: BookOpenCheck,
    permission: 'self',
    component: view('Loans'),
  },
  {
    path: '/books',
    title: '图书馆藏',
    group: '书屋运营',
    icon: LibraryBig,
    permission: 'book.read',
    component: view('Books'),
  },
  {
    path: '/loans',
    title: '借阅管理',
    group: '书屋运营',
    icon: ArrowRightLeft,
    permission: 'loan.read',
    component: view('Loans'),
  },
  {
    path: '/members',
    title: '读者管理',
    group: '书屋运营',
    icon: UsersRound,
    permission: 'member.read',
    component: view('Members'),
  },
  {
    path: '/events',
    title: '阅读活动',
    group: '书屋运营',
    icon: CalendarDays,
    permission: 'event.read',
    component: view('Events'),
  },
  {
    path: '/forms',
    title: '在线表单',
    group: '协作中心',
    icon: FilePenLine,
    permission: 'form.read',
    component: view('Forms'),
  },
  {
    path: '/flows',
    title: '审批中心',
    group: '协作中心',
    icon: ClipboardCheck,
    permission: '',
    component: view('Flows'),
  },
  {
    path: '/designer',
    title: '流程设计',
    group: '协作中心',
    icon: Workflow,
    permission: 'flow.edit',
    component: view('FlowDesigner'),
  },
  {
    path: '/accounts',
    title: '用户与角色',
    group: '系统管理',
    icon: ShieldCheck,
    permission: 'admin.users',
    component: view('Accounts'),
  },
  {
    path: '/generator',
    title: '代码生成器',
    group: '系统管理',
    icon: CodeXml,
    permission: 'code.generate',
    component: view('Generator'),
  },
  {
    path: '/audit',
    title: '操作日志',
    group: '系统管理',
    icon: ScrollText,
    permission: 'audit.read',
    component: view('Audit'),
  },
  {
    path: '/settings',
    title: '书屋设置',
    group: '系统管理',
    icon: Settings,
    permission: 'admin.settings',
    component: view('Settings'),
  },
]

/** 从用户有权访问的页面中选择首页，读者通常先进入“我的借阅”。 */
export function home() {
  if (!session.user) return '/dashboard'
  return pages.find((p) => can(p.permission))?.path || '/flows'
}
const routes: RouteRecordRaw[] = pages.map((p) => ({
  path: p.path,
  name: p.title,
  component: p.component,
  meta: { permission: p.permission, title: p.title, group: p.group },
}))
routes.push({ path: '/:pathMatch(.*)*', redirect: () => home() })
export const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})
// 页面跳转时复核菜单权限，避免直接输入地址后显示无权访问的页面。
router.beforeEach((to) => {
  if (session.user && !can(to.meta.permission as string)) return home()
  document.title = String(to.meta.title || '管理系统') + ' · 青禾书屋'
})

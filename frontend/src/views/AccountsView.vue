<script setup lang="ts">
/** 用户与角色。账号决定谁能登录，角色决定登录后能做什么，借阅证用于识别读者身份。 */
import { ref, onMounted, watch } from 'vue'
import { UserRoundPlus, ShieldPlus, ShieldCheck } from '@lucide/vue'
import { api, can, notify, run, session, usePage, useAction, refreshSession, dateText } from '../api'
import type { Account, Role, Member } from '../types'
import PageTitle from '../components/PageTitle.vue'
import Pager from '../components/Pager.vue'
import Status from '../components/Status.vue'
import SearchBox from '../components/SearchBox.vue'
import Modal from '../components/Modal.vue'
import EmptyState from '../components/EmptyState.vue'
import MemberPicker from '../components/MemberPicker.vue'

/** 角色列表、权限中文名称及权限依赖由后端一起返回，避免前后端各维护一份规则。 */
type RoleData = { roles: Role[]; catalog: Record<string, string>; requires: Record<string, string[]> }
const q = ref('')
const tab = ref('users')
const { data, loading, search, load } = usePage<Account>('/admin/users', () => ({ q: q.value }))
const { busy, execute } = useAction()
watch(q, search)
const roleData = ref<RoleData>({ roles: [], catalog: {}, requires: {} })
const role = ref<Role>()
const user = ref<{
  id: number
  username: string
  displayName: string
  password: string
  roleCode: string
  active: boolean
  rev: number
}>()
const member = ref<Member>()
const creating = ref(false)
const locked = ref(false)

/** 获取角色及可配置权限，供账号与角色两个页签共同使用。 */
async function loadRoles() {
  roleData.value = await api<RoleData>('/admin/roles')
}
onMounted(() => run(loadRoles))

/** 把账号复制到编辑弹窗。密码始终留空，由管理员决定是否重设。 */
function editUser(a?: Account) {
  member.value = a?.memberId
    ? {
        id: a.memberId,
        name: a.memberName!,
        cardNo: a.cardNo!,
        borrowed: 0,
        overdue: 0,
        active: true,
        phone: '',
        village: '',
        joinedOn: '',
        rev: 0,
      }
    : undefined
  user.value = {
    id: a?.id || 0,
    username: a?.username || '',
    displayName: a?.displayName || '',
    password: '',
    roleCode: a?.roleCode || 'VOLUNTEER',
    active: a?.active ?? true,
    rev: a?.rev || 0,
  }
}

/** 只为读者提交 memberId。创建成功后跳到新增账号所在页，修改时保留当前页。 */
function saveUser() {
  void execute(async () => {
    const { id, ...body } = user.value!
    // 更改为非读者角色时主动清除原绑定，避免把读者档案留给其他身份。
    const memberId = body.roleCode === 'READER' ? member.value?.id : null
    if (body.roleCode === 'READER' && !memberId) throw new Error('读者账号需要绑定借阅证')
    await api('/admin/users' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', { ...body, memberId })
    notify(id ? '账号信息已更新' : '账号创建成功')
    user.value = undefined
    if (!id) q.value = ''
    await load(id ? data.value.page : Math.ceil((data.value.total + 1) / data.value.size))
  })
}

/** 单独复制权限数组，取消编辑不影响列表。管理员和读者角色有内置约束。 */
function editRole(r?: Role) {
  creating.value = !r
  locked.value = !!r && ['ADMIN', 'READER'].includes(r.code)
  role.value = r
    ? { ...r, permissions: [...r.permissions] }
    : { code: '', label: '', permissions: [], rev: 0, builtIn: false }
}

/** 选择操作权限时补上必要的查询权限，取消查询权限时一并取消依赖它的操作权限。 */
function checkPermission(key: string, checked: boolean) {
  const values = new Set(role.value!.permissions)
  const deps = roleData.value.requires
  if (checked) {
    values.add(key)
    deps[key]?.forEach((item) => values.add(item))
  } else {
    values.delete(key)
    Object.entries(deps).forEach(([k, v]) => {
      if (v.includes(key)) values.delete(k)
    })
  }
  role.value!.permissions = Array.from(values)
}

/** 提交角色代码、权限与版本号。后端还会确认变更后未完成流程仍有人可以审核。 */
function saveRole() {
  void execute(async () => {
    const { code, label, permissions, rev } = role.value!
    await api('/admin/roles' + (creating.value ? '' : '/' + code), creating.value ? 'POST' : 'PUT', {
      code,
      label,
      permissions,
      rev,
    })
    notify('角色与权限已保存')
    role.value = undefined
    await Promise.all([loadRoles(), refreshSession(), load(data.value.page)])
  })
}
</script>
<template>
  <PageTitle title="用户与角色" subtitle="管理登录账号、读者证绑定和角色权限">
    <button v-if="tab === 'users'" class="btn primary" @click="editUser()">
      <UserRoundPlus />新建账号
    </button>
    <button v-else class="btn primary" @click="editRole()"><ShieldPlus />新建角色</button>
  </PageTitle>
  <section class="panel">
    <div class="nav-tabs">
      <button :class="{ active: tab === 'users' }" @click="tab = 'users'">登录账号</button>
      <button :class="{ active: tab === 'roles' }" @click="tab = 'roles'">角色权限</button>
    </div>
    <template v-if="tab === 'users'">
      <div class="toolbar"><SearchBox v-model="q" placeholder="搜索账号或显示名称" /></div>
      <div class="table-scroll">
        <table class="records">
          <thead>
            <tr>
              <th>名称 / 账号</th>
              <th>角色</th>
              <th>绑定借阅证</th>
              <th>创建日期</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="u in data.items" :key="u.id">
              <td>
                <div class="flex">
                  <span class="letters" :class="'c' + (u.id % 4)">{{ u.displayName.slice(0, 1) }}</span>
                  <div class="text-2">
                    <b>{{ u.displayName }}</b
                    ><small>{{ u.username }}</small>
                  </div>
                </div>
              </td>
              <td data-label="角色">{{ u.roleLabel }}</td>
              <td data-label="借阅证">{{ u.cardNo || '—' }}</td>
              <td data-label="创建日期">{{ dateText(u.createdAt, true) }}</td>
              <td><Status :state="u.active ? 'ACTIVE' : 'DISABLED'" /></td>
              <td>
                <button v-if="u.id !== session.user?.id" class="link" @click="editUser(u)">编辑账号</button
                ><small v-else>当前账号</small>
              </td>
            </tr>
          </tbody>
        </table>
        <EmptyState v-if="!data.total" :loading="loading" />
      </div>
      <Pager :data="data" @change="load" />
    </template>
    <div class="table-scroll" v-else>
      <table class="records">
        <thead>
          <tr>
            <th>角色名称</th>
            <th>角色代码</th>
            <th>权限项</th>
            <th>来源</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in roleData.roles" :key="r.code">
            <td>
              <b class="inline"><ShieldCheck />{{ r.label }}</b>
            </td>
            <td data-label="角色代码" class="cell-code">{{ r.code }}</td>
            <td data-label="权限">{{ r.permissions.length }} 项</td>
            <td>{{ r.builtIn ? '内置角色' : '自定义角色' }}</td>
            <td>
              <button class="link" @click="editRole(r)">
                {{ ['READER', 'ADMIN'].includes(r.code) ? '查看权限' : '配置权限' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
  <Modal v-if="user" :title="user.id ? '编辑账号' : '新建账号'" @close="user = undefined">
    <form class="stack" @submit.prevent="saveUser">
      <div class="form-grid">
        <label
          >登录账号<input
            v-model.trim="user.username"
            required
            :disabled="!!user.id"
            pattern="[a-zA-Z0-9_.\-]{3,40}"
            maxlength="40"
            autocomplete="off"
            placeholder="至少 3 位英文字母或数字"
        /></label>
        <label>显示名称<input v-model.trim="user.displayName" maxlength="40" required /></label>
        <label
          >角色<select v-model="user.roleCode" required>
            <option v-for="r in roleData.roles" :value="r.code" :key="r.code">{{ r.label }}</option>
          </select></label
        >
        <label
          >{{ user.id ? '重置密码（选填）' : '初始密码'
          }}<input
            type="password"
            v-model="user.password"
            :required="!user.id"
            minlength="10"
            maxlength="72"
            :placeholder="user.id ? '留空保留原密码' : '至少 10 个字符'"
            autocomplete="new-password"
        /></label>
      </div>
      <label class="check"><input v-model="user.active" type="checkbox" />启用此账号</label>
      <div v-if="user.roleCode === 'READER'" class="stack compact">
        <h3>绑定读者</h3>
        <MemberPicker v-if="can('member.read')" v-model="member" hide-default />
        <p v-else class="hint">绑定借阅证需要查询读者档案权限。</p>
      </div>
      <div v-if="user.id" class="hint">保存后原登录会话失效，用户需重新登录。</div>
      <div class="form-actions">
        <button type="button" class="btn" @click="user = undefined">取消</button
        ><button class="btn primary" :disabled="busy">保存账号</button>
      </div>
    </form>
  </Modal>
  <Modal
    v-if="role"
    :title="creating ? '新建角色' : locked ? '查看角色权限' : '配置角色权限'"
    wide
    @close="role = undefined"
  >
    <form class="stack" @submit.prevent="saveRole">
      <div class="form-grid">
        <label
          >角色名称<input v-model.trim="role.label" required maxlength="40" :disabled="locked"
        /></label>
        <label
          >角色代码<input
            :disabled="!creating"
            required
            pattern="[A-Z][A-Z0-9_]{1,31}"
            v-model="role.code"
            maxlength="32"
            placeholder="大写字母开头，例如 HELPER"
        /></label>
      </div>
      <div class="hint" v-if="locked">
        此角色的权限由系统固定。{{
          role.code === 'READER' ? '读者仅能访问本人的借阅、报名、填表及审批数据。' : ''
        }}
      </div>
      <div class="perm-grid">
        <label
          class="check"
          v-for="(label, key) in {
            ...roleData.catalog,
            ...(role.code === 'READER' ? { self: '读者自助服务' } : {}),
          }"
          :key="key"
        >
          <input
            type="checkbox"
            :disabled="locked"
            :checked="role.permissions.includes(String(key))"
            @change="checkPermission(String(key), ($event.target as HTMLInputElement).checked)"
          />{{ label }}
        </label>
      </div>
      <div class="hint warn" v-if="role.permissions.includes('admin.users')">
        账号管理权限可以创建管理员、重置其他账号密码。仅授予可信的系统管理人员。
      </div>
      <div class="form-actions">
        <button type="button" class="btn" @click="role = undefined">关闭</button
        ><button class="btn primary" v-if="!locked" :disabled="busy || !role.permissions.length">
          保存权限
        </button>
      </div>
    </form>
  </Modal>
</template>

<script setup lang="ts">
/** 登录入口。仅演示模式展示快捷身份，正式环境由用户输入自己的账号和密码。 */
import { ref } from 'vue'
import {
  UserRound,
  LockKeyhole,
  Eye,
  EyeOff,
  ArrowRight,
  BookOpen,
  Sprout,
  ShieldCheck,
  HandHeart,
} from '@lucide/vue'
import { api, refreshSession, session, useAction } from '../api'
import { router, home } from '../router'
const username = ref('')
const password = ref('')
const visible = ref(false)
const { busy, execute } = useAction()
const demo = [
  { user: 'admin', name: '管理员', icon: ShieldCheck },
  { user: 'librarian', name: '馆员', icon: BookOpen },
  { user: 'volunteer', name: '志愿者', icon: HandHeart },
  { user: 'reader', name: '读者', icon: Sprout },
]

/** 提交登录信息后重新加载会话和令牌，按当前角色的可见菜单进入首页。 */
function login(user?: string) {
  void execute(async () => {
    if (user) {
      username.value = user
      password.value = 'Read@2026!'
    }
    await api('/auth/login', 'POST', { username: username.value.trim(), password: password.value })
    await refreshSession()
    await router.replace(home())
  })
}
</script>
<template>
  <main class="login">
    <div class="login-inner">
      <div class="login-scene">
        <div class="brand"><img src="/logo.svg" alt="" />青禾书屋</div>
        <h1>书香入乡野<br />共读好时光</h1>
        <p>乡村公益书屋 · 借阅与阅读活动管理系统</p>
      </div>
      <section class="login-box">
        <div class="brand mobile-brand"><img src="/logo.svg" alt="" />青禾书屋</div>
        <div class="login-heading">
          <h2>欢迎回来</h2>
          <p>登录{{ session.roomName }}，开启今天的阅读时光</p>
        </div>
        <form class="stack" @submit.prevent="login()">
          <label
            >账号
            <div class="input-icon">
              <UserRound /><input
                v-model="username"
                required
                autocomplete="username"
                placeholder="请输入登录账号"
                maxlength="40"
              />
            </div>
          </label>
          <label
            >密码
            <div class="input-icon">
              <LockKeyhole /><input
                v-model="password"
                :type="visible ? 'text' : 'password'"
                required
                maxlength="100"
                autocomplete="current-password"
                placeholder="请输入密码"
              />
              <button
                type="button"
                class="icon-btn"
                :aria-label="visible ? '隐藏密码' : '显示密码'"
                @click="visible = !visible"
              >
                <EyeOff v-if="visible" /><Eye v-else />
              </button>
            </div>
          </label>
          <button class="btn primary login-btn" :disabled="busy">
            {{ busy ? '正在登录…' : '登录书屋' }} <ArrowRight />
          </button>
        </form>
        <div v-if="session.demo" class="demo">
          <p>本地演示 · 选择身份快速体验</p>
          <div>
            <button v-for="d in demo" :key="d.user" :disabled="busy" @click="login(d.user)">
              <component :is="d.icon" />{{ d.name }}
            </button>
          </div>
        </div>
      </section>
    </div>
  </main>
</template>

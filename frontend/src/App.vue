<script setup lang="ts">
/** 应用根组件。先恢复登录状态，再决定显示登录页还是带菜单的业务页面。全局提示和二次确认在这里统一挂载。 */
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { CircleCheck, CircleAlert, X, RefreshCw } from '@lucide/vue'
import { answer, confirmation, notice, refreshSession, session, can } from './api'
import { router, home } from './router'
import Shell from './components/Shell.vue'
import Modal from './components/Modal.vue'
import LoginView from './views/LoginView.vue'
const ready = ref(false)
const error = ref('')
const route = useRoute()
const initial = location.hash

/** 首次进入网站时读取书屋名称、账号及权限，避免页面刷新后直接把用户当作未登录。 */
async function boot() {
  error.value = ''
  try {
    await Promise.all([refreshSession(), router.isReady()])
    if (session.user && (!initial || initial === '#/' || !can(route.meta.permission as string)))
      await router.replace(home())
    ready.value = true
  } catch (e) {
    error.value = e instanceof Error ? e.message : '无法连接书屋服务'
  }
}
onMounted(boot)
watch(
  () => session.user?.id,
  (user) => {
    if (!user) answer(false)
  },
)
</script>
<template>
  <div v-if="!ready" class="boot">
    <img src="/logo.svg" width="52" height="52" alt="青禾书屋" />
    <template v-if="error"
      ><p>{{ error }}</p>
      <button class="btn" @click="boot"><RefreshCw />重新连接</button></template
    >
    <span v-else class="spinner"></span>
  </div>
  <LoginView v-else-if="!session.user" />
  <Shell v-else />
  <Modal v-if="confirmation" :title="confirmation.title" small @close="answer(false)">
    <p class="question">{{ confirmation.message }}</p>
    <template #footer
      ><button class="btn" @click="answer(false)">取消</button
      ><button class="btn primary" @click="answer(true)">确认</button></template
    >
  </Modal>
  <Teleport to="body">
    <Transition name="fade"
      ><div v-if="notice" class="toast" :class="notice.type" role="status">
        <CircleCheck v-if="notice.type === 'ok'" /><CircleAlert v-else /> {{ notice.message }}
        <button type="button" aria-label="关闭提示" @click="notice = undefined"><X /></button></div
    ></Transition>
  </Teleport>
</template>

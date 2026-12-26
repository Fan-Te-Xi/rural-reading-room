<script setup lang="ts">
/** 公共弹窗。打开时保存原焦点，关闭时清理监听器并将焦点还给触发按钮，支持多层弹窗。 */
import { nextTick, onMounted, onBeforeUnmount, ref } from 'vue'
import { X } from '@lucide/vue'
defineProps<{ title: string; wide?: boolean; small?: boolean }>()
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLElement>()
const oldFocus = document.activeElement as HTMLElement | null

/** 只有最上层弹窗处理键盘事件。Esc 用于关闭，Tab 与 Shift+Tab 使焦点在弹窗内循环。 */
function onKey(e: KeyboardEvent) {
  const open = document.querySelectorAll<HTMLElement>('[role=dialog]')
  if (open[open.length - 1] !== dialog.value) return
  if (e.key === 'Escape') {
    e.preventDefault()
    emit('close')
  }
  if (e.key === 'Tab') {
    const found = dialog.value?.querySelectorAll<HTMLElement>(
      'button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),a[href],[tabindex="0"]',
    )
    if (!found?.length) return
    if (e.shiftKey && document.activeElement === found[0]) {
      e.preventDefault()
      found[found.length - 1].focus()
    } else if (!e.shiftKey && document.activeElement === found[found.length - 1]) {
      e.preventDefault()
      found[0].focus()
    }
  }
}
onMounted(async () => {
  document.body.classList.add('modal-open')
  document.addEventListener('keydown', onKey)
  await nextTick()
  const target =
    dialog.value?.querySelector<HTMLElement>('[autofocus],input:not([disabled]),textarea') || dialog.value
  target?.focus()
})
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKey)
  if (document.querySelectorAll('[role=dialog]').length <= 1) document.body.classList.remove('modal-open')
  oldFocus?.focus({ preventScroll: true })
})
</script>
<template>
  <Teleport to="body">
    <div class="shade" @mousedown.self="emit('close')">
      <section
        ref="dialog"
        class="modal"
        :class="{ wide, small }"
        role="dialog"
        :aria-label="title"
        aria-modal="true"
        tabindex="-1"
      >
        <div class="modal-head">
          <h2>{{ title }}</h2>
          <button class="icon-btn" aria-label="关闭" type="button" @click="emit('close')"><X /></button>
        </div>
        <div class="modal-body"><slot /></div>
        <footer class="modal-foot" v-if="$slots.footer"><slot name="footer" /></footer>
      </section>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
/** 借还趋势图。将每天的借出和归还数映射到同一套坐标，按可用宽度调整日期标签密度。 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { dateText } from '../api'
import type { DayStat } from '../types'
const props = defineProps<{ items: DayStat[] }>()
const box = ref<HTMLDivElement>()
const w = ref(540)
const h = 216,
  pad = 31,
  top = 13,
  bottom = 30,
  end = 15
const selected = ref(-1)
const series = ['borrowed', 'returned'] as const
const colors = { borrowed: '#248061', returned: '#e7a34e' }
// 把纵轴分成四段，两条曲线使用相同刻度。无记录时也保留非零高度。
const step = computed(() =>
  Math.max(1, Math.ceil(Math.max(0, ...props.items.flatMap((i) => [i.borrowed, i.returned])) / 4 / 5) * 5),
)
const max = computed(() => step.value * 4)
const spacing = computed(() => (w.value - pad - end) / Math.max(1, props.items.length - 1))
const x = (i: number) => pad + i * spacing.value
const y = (v: number) => top + (h - top - bottom) * (1 - v / max.value)
const lines = computed(() =>
  series.map((key) => {
    const path = props.items
      .map((d, i) => {
        if (!i) return 'M' + x(i) + ' ' + y(d[key])
        const prev = props.items[i - 1][key],
          v = d[key],
          next = props.items[i + 1]?.[key] ?? v,
          before = props.items[i - 2]?.[key] ?? prev
        // 遇到局部峰谷时斜率归零，避免平滑曲线在相邻两天间画出不存在的峰值。
        const slope = (a: number, b: number) =>
          a * b > 0 ? Math.sign(a) * Math.min(Math.abs(a), Math.abs(b)) : 0
        return (
          'C' +
          (x(i - 1) + spacing.value / 3) +
          ' ' +
          y(prev + slope(prev - before, v - prev) / 3) +
          ' ' +
          (x(i) - spacing.value / 3) +
          ' ' +
          y(v - slope(v - prev, next - v) / 3) +
          ' ' +
          x(i) +
          ' ' +
          y(v)
        )
      })
      .join(' ')
    return {
      key,
      color: colors[key],
      path,
      area: path + ' L' + x(props.items.length - 1) + ' ' + y(0) + ' L' + pad + ' ' + y(0) + ' Z',
    }
  }),
)

/** 将鼠标或触摸位置换算成最接近的日期索引，显示该日的两组数值。 */
function choose(e: PointerEvent) {
  if (!box.value) return
  const pos = e.clientX - box.value.getBoundingClientRect().left
  selected.value = Math.max(0, Math.min(props.items.length - 1, Math.round((pos - pad) / spacing.value)))
}

/** 键盘左右移动选中日期，限制在已有数据范围内。 */
function move(direction: number) {
  selected.value = Math.min(props.items.length - 1, Math.max(0, selected.value + direction))
}
let observe: ResizeObserver | undefined
onMounted(() => {
  observe = new ResizeObserver(([entry]) => (w.value = Math.max(220, Math.round(entry.contentRect.width))))
  if (box.value) observe.observe(box.value)
})
onBeforeUnmount(() => observe?.disconnect())
watch(
  () => props.items,
  () => (selected.value = -1),
)
const labelEvery = computed(() =>
  Math.ceil(props.items.length / Math.max(3, Math.floor((w.value - 20) / 50))),
)
</script>
<template>
  <div class="legend">
    <span><i></i>借出</span><span><i></i>归还</span><small>单位 · 册</small>
  </div>
  <div
    class="chart"
    ref="box"
    @pointermove="choose"
    @pointerdown="choose"
    @pointerleave="selected = -1"
    @keydown.right.prevent="move(1)"
    @keydown.left.prevent="move(-1)"
    @blur="selected = -1"
    tabindex="0"
    role="group"
    aria-label="每日借还趋势，使用左右箭头键浏览具体日期"
  >
    <svg :viewBox="'0 0 ' + w + ' ' + h" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <linearGradient v-for="line of lines" :key="line.key" :id="line.key" x2="0" y2="1">
          <stop :stop-color="line.color" :stop-opacity="line.key === 'borrowed' ? 0.17 : 0.105" />
          <stop offset="1" :stop-color="line.color" stop-opacity=".006" />
        </linearGradient>
      </defs>
      <g v-for="n in [0, 1, 2, 3, 4]" :key="n">
        <path
          :d="'M' + pad + ' ' + y(n * step) + 'H' + (w - end)"
          fill="none"
          stroke="#e6ebe7"
          :stroke-dasharray="n ? '4 5' : ''"
        />
        <text :x="pad - 12" :y="y(n * step) + 4" text-anchor="end">{{ n * step }}</text>
      </g>
      <g v-for="(d, i) of items" :key="d.date">
        <text v-if="(items.length - 1 - i) % labelEvery === 0" :x="x(i)" :y="h - 6" text-anchor="middle">
          {{ dateText(d.date) }}
        </text>
      </g>
      <path v-for="line of lines" :key="line.key" :d="line.area" :fill="'url(#' + line.key + ')'" />
      <path
        v-if="selected >= 0"
        :d="'M' + x(selected) + ' ' + top + ' V' + y(0)"
        stroke="#88aa96"
        stroke-dasharray="4 3"
      />
      <g v-for="line of lines" :key="line.key">
        <path :d="line.path" fill="none" :stroke="line.color" stroke-width="2.6" stroke-linecap="round" />
        <template v-for="(d, i) of items" :key="d.date">
          <circle
            v-if="items.length <= 7 || selected === i"
            :cx="x(i)"
            :cy="y(d[line.key])"
            :r="i === selected ? 4.7 : 3.15"
            fill="white"
            :stroke="line.color"
            stroke-width="2"
          />
        </template>
      </g>
    </svg>
    <aside
      v-if="items[selected]"
      :style="{
        left: Math.max(3, Math.min(w - 116, x(selected) + (x(selected) > w / 2 ? -124 : 12))) + 'px',
      }"
      aria-live="polite"
    >
      <b>{{ dateText(items[selected].date, true) }}</b>
      <span
        >借出 <strong>{{ items[selected].borrowed }} 册</strong></span
      >
      <span
        >归还 <strong>{{ items[selected].returned }} 册</strong></span
      >
    </aside>
  </div>
</template>

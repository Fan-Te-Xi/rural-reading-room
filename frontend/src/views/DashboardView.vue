<script setup lang="ts">
/** 工作台。集中展示借阅、读者、库存和活动指标，点击对应入口可带筛选条件进入业务页面。 */
import { computed, onMounted, ref } from 'vue'
import {
  ArrowRight,
  ArrowUpRight,
  BookOpen,
  BookPlus,
  BookCheck,
  LibraryBig,
  UsersRound,
  CalendarDays,
  ChevronRight,
  Clock3,
  MapPin,
  Sun,
  Sunrise,
  Moon,
} from '@lucide/vue'
import { api, can, dateText, dayDiff, eventDate, numberText, run, session } from '../api'
import { router } from '../router'
import type { Board } from '../types'
import EmptyState from '../components/EmptyState.vue'
import TrendChart from '../components/TrendChart.vue'
import BookCover from '../components/BookCover.vue'
import EventArt from '../components/EventArt.vue'

const board = ref<Board>()
const days = ref(7)
const loading = ref(true)
let generation = 0

/** 按选定天数请求趋势与当天概览。以服务端统计为准，避免只统计当前页数据。 */
async function load() {
  const key = ++generation
  const result = await run(() => api<Board>('/dashboard?days=' + days.value))
  if (key === generation && result) board.value = result
  loading.value = false
}
onMounted(load)
const greeting = computed(() => {
  const h = Number(session.now.slice(11, 13))
  if (h < 6) return ['夜深了', Moon] as const
  if (h < 9) return ['早上好', Sunrise] as const
  if (h < 12) return ['上午好', Sun] as const
  if (h < 14) return ['中午好', Sun] as const
  if (h < 18) return ['下午好', Sun] as const
  return ['晚上好', Moon] as const
})
const today = computed(() =>
  new Date(session.today + 'T12:00:00')
    .toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', year: 'numeric', weekday: 'long' })
    .replace('星期', '  星期'),
)
const cards = computed(() => {
  const d = board.value!
  return [
    {
      title: '馆藏总量',
      value: d.copies,
      unit: '册',
      label: '在架可借',
      sub: d.available,
      tail: '册',
      to: '/books',
      icon: LibraryBig,
      color: 'mint',
      right: 'book.read',
    },
    {
      title: '在借图书',
      value: d.loans,
      unit: '册',
      label: '今日到期',
      sub: d.dueToday,
      tail: '册',
      to: '/loans?state=active',
      icon: BookOpen,
      color: 'apricot',
      right: 'loan.read',
    },
    {
      title: '注册读者',
      value: d.members,
      unit: '人',
      label: '本月新增',
      sub: d.joinedMonth,
      tail: '人',
      to: '/members?state=active',
      icon: UsersRound,
      color: 'sky',
      right: 'member.read',
    },
    {
      title: '本月活动',
      value: d.events,
      unit: '场',
      label: '近期可参与',
      sub: d.upcoming,
      tail: '场',
      to: '/events?state=upcoming',
      icon: CalendarDays,
      color: 'lilac',
      right: 'event.read',
    },
  ]
})

/** 比较应还日期和书屋当前日期，生成到期或逾期提示。 */
function due(date: string) {
  const days = dayDiff(date)
  return days < 0 ? '逾期 ' + -days + ' 天' : days === 0 ? '今天到期' : days + ' 天后到期'
}
</script>
<template>
  <div v-if="board" class="board">
    <section class="hero">
      <div class="hero-date"><component :is="greeting[1]" />{{ today }}</div>
      <h1>{{ greeting[0] }}，{{ session.user?.displayName }}</h1>
      <p>
        今日已借出 <b>{{ board.borrowedToday }}</b> 册，归还 <b>{{ board.returnedToday }}</b> 册<span
          v-if="can('loan.read') && board.overdue"
          >，还有
          <button @click="router.push('/loans?state=overdue')">{{ board.overdue }} 册逾期</button></span
        >。
      </p>
      <div class="actions">
        <template v-if="can('loan.edit')">
          <RouterLink class="btn primary" to="/loans?action=borrow"><BookPlus />借书登记</RouterLink>
          <RouterLink class="btn" to="/loans?action=return"><BookCheck />办理还书</RouterLink>
        </template>
        <template v-else>
          <RouterLink v-if="can('event.read')" class="btn primary" to="/events?state=upcoming"
            ><CalendarDays />查看活动</RouterLink
          >
          <RouterLink v-if="can('book.read')" class="btn" to="/books"><BookOpen />查询馆藏</RouterLink>
        </template>
      </div>
    </section>
    <section class="stats" aria-label="运营概览">
      <component
        :is="can(k.right) ? 'a' : 'div'"
        :href="can(k.right) ? '#' + k.to : undefined"
        v-for="k of cards"
        :key="k.title"
        class="stat panel"
        :class="k.color"
      >
        <span class="stat-symbol"><component :is="k.icon" /></span>
        <span>{{ k.title }}</span>
        <div class="value">
          {{ numberText(k.value) }}<small>{{ k.unit }}</small>
        </div>
        <div class="stat-note">
          {{ k.label }}<b>{{ numberText(k.sub) }}</b
          >{{ k.tail }}
        </div>
      </component>
    </section>
    <div class="board-grid">
      <section class="panel trend-panel">
        <div class="panel-head">
          <h2>借阅趋势</h2>
          <select v-model="days" aria-label="趋势统计周期" @change="load">
            <option :value="7">近 7 天</option>
            <option :value="14">近 14 天</option>
            <option :value="30">近 30 天</option>
          </select>
        </div>
        <TrendChart :items="board.trend" />
      </section>
      <section class="panel agenda">
        <div class="panel-head">
          <h2>近期活动</h2>
          <RouterLink class="link" v-if="can('event.read')" to="/events?state=upcoming"
            >查看全部<ChevronRight
          /></RouterLink>
        </div>
        <div v-if="board.agenda.length" class="agenda-body">
          <component
            :is="can('event.read') ? 'a' : 'div'"
            v-for="e of board.agenda"
            class="agenda-row"
            :key="e.id"
            :href="can('event.read') ? '#/events?event=' + e.id : undefined"
          >
            <EventArt :kind="e.kind" />
            <div class="agenda-text">
              <b class="truncate">{{ e.title }}</b>
              <div>
                <span><Clock3 />{{ eventDate(e.startsAt) }}</span
                ><span class="truncate"><MapPin />{{ e.location }}</span>
              </div>
            </div>
            <ChevronRight v-if="can('event.read')" />
          </component>
        </div>
        <EmptyState v-else message="暂无计划中的活动">
          <RouterLink v-if="can('event.edit')" class="link" to="/events?action=create"
            >新建活动<ArrowRight
          /></RouterLink>
        </EmptyState>
      </section>
      <section v-if="board.reminders" class="panel reminders">
        <div class="panel-head">
          <h2>
            还书提醒<span v-if="board.overdue" class="tag red">{{ board.overdue }} 册逾期</span>
          </h2>
          <RouterLink class="link" :to="board.overdue ? '/loans?state=overdue' : '/loans?state=active'"
            >查看全部<ChevronRight
          /></RouterLink>
        </div>
        <div v-if="board.reminders.length" class="table-scroll">
          <table>
            <thead>
              <tr>
                <th>图书名称</th>
                <th>读者</th>
                <th>应还日期</th>
                <th>状态</th>
                <th v-if="can('loan.edit')">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in board.reminders" :key="r.id">
                <td>
                  <div class="flex">
                    <BookCover :title="r.title" /><span class="title-cell truncate">{{ r.title }}</span>
                  </div>
                </td>
                <td>{{ r.name }}</td>
                <td>{{ dateText(r.dueDate, true) }}</td>
                <td>
                  <span class="tag" :class="r.state === 'OVERDUE' ? 'red' : 'orange'">{{
                    due(r.dueDate)
                  }}</span>
                </td>
                <td v-if="can('loan.edit')">
                  <RouterLink
                    class="link"
                    :to="{ path: '/loans', query: { action: 'return', q: r.barcode } }"
                    >归还</RouterLink
                  >
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <EmptyState v-else message="近三天没有需要提醒的图书" />
      </section>
      <section class="panel ranking">
        <div class="panel-head">
          <h2>热门借阅</h2>
          <span class="muted small">近 30 天</span>
        </div>
        <div v-if="board.popular.length" class="ranking-body">
          <div class="rank-row" v-for="(b, i) of board.popular" :key="b.id">
            <span class="rank-num">{{ i + 1 }}</span
            ><BookCover :title="b.title" />
            <div class="grow">
              <RouterLink
                v-if="can('book.read')"
                class="rank-title truncate"
                :to="{ path: '/books', query: { q: b.title } }"
                >{{ b.title }} <ArrowUpRight
              /></RouterLink>
              <b v-else>{{ b.title }}</b>
              <small class="truncate">{{ b.author }}</small>
            </div>
            <span class="rank-times"
              ><b>{{ b.times }}</b> 次</span
            >
          </div>
        </div>
        <EmptyState v-else message="近 30 天暂无借阅记录" />
      </section>
    </div>
  </div>
  <EmptyState v-else :loading="loading" message="工作台数据暂时不可用"
    ><button class="btn" @click="load">重新加载</button></EmptyState
  >
</template>

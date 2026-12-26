<script setup lang="ts">
/** 将后端状态代码映射成中文标签和颜色。活动、借阅、审批和账号页面共用。 */
defineProps<{ state: string }>()
const states: Record<string, [string, string]> = {
  AVAILABLE: ['在架', 'green'],
  ON_LOAN: ['借出', 'blue'],
  REPAIR: ['维修中', 'orange'],
  RETIRED: ['已注销', 'gray'],
  BORROWED: ['借阅中', 'blue'],
  RETURNED: ['已归还', 'green'],
  OVERDUE: ['已逾期', 'red'],
  DRAFT: ['草稿', 'gray'],
  PUBLISHED: ['已发布', 'green'],
  ONGOING: ['进行中', 'green'],
  ENDED: ['已到期', 'gray'],
  PENDING: ['审批中', 'orange'],
  REJECTED: ['已驳回', 'red'],
  WITHDRAWN: ['已撤回', 'gray'],
  SUBMITTED: ['已提交', 'blue'],
  FINISHED: ['已结束', 'gray'],
  CANCELLED: ['已取消', 'gray'],
  APPROVED: ['已通过', 'green'],
  ACTIVE: ['正常', 'green'],
  DISABLED: ['已停用', 'gray'],
  CHECKED: ['已签到', 'green'],
  WAITING: ['待签到', 'orange'],
  OPEN: ['报名中', 'blue'],
  FULL: ['已满员', 'orange'],
  LIVE: ['已发布', 'green'],
}
</script>
<template>
  <span class="tag dot" :class="states[state]?.[1] || 'gray'">{{ states[state]?.[0] || state }}</span>
</template>

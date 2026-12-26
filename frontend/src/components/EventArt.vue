<script setup lang="ts">
/** 按活动主题绘制本地插画，作为活动卡片的视觉标识，和活动的审批状态无关。 */
import { computed } from 'vue'
const props = defineProps<{ kind: string }>()
const theme = computed(() =>
  /亲子|儿童|绘本/.test(props.kind)
    ? 0
    : /诗|星|夜/.test(props.kind)
      ? 2
      : /自然|户外|田/.test(props.kind)
        ? 3
        : 1,
)
</script>
<template>
  <svg class="art" viewBox="0 0 180 120" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <g v-if="theme === 0">
      <rect width="180" height="120" fill="#fbe4ad" />
      <circle cx="133" cy="35" r="18" fill="#f9ae58" />
      <path d="M0 84Q38 51 79 74T180 51V120H0Z" fill="#d9be69" />
      <path d="M0 70q30-9 84 16t96-9v44H0Z" fill="#91a65d" />
      <path d="M30 73Q43 38 73 54q8-26 22-12 14-12 20 7t-2 30Z" fill="#c47b4f" />
      <g fill="#fcf4d4">
        <ellipse cx="77" cy="55" rx="29" ry="24" />
        <ellipse cx="59" cy="28" rx="8" ry="22" transform="rotate(-18 59 28)" />
        <ellipse cx="83" cy="26" rx="8" ry="21" transform="rotate(12 83 26)" />
      </g>
      <path
        d="M66 51v3m21-3v3m-12 1 2 2 2-2"
        stroke="#674333"
        stroke-width="3"
        stroke-linecap="round"
        fill="none"
      />
      <path d="M27 56q33-4 59 14 17-17 52-16l-3 41Q102 96 86 106 67 94 33 94Z" fill="#c15c3f" />
      <path d="M86 70v36M34 56q22-3 52 14 25-17 49-16" fill="none" stroke="#fff6dd" stroke-width="4" />
      <path d="M53 69l3 6 8 1-6 4 2 7-7-4-6 4 1-7-5-4 7-1Z" fill="#f6b859" />
      <ellipse cx="33" cy="78" rx="8" ry="11" fill="#fff6d9" />
      <ellipse cx="133" cy="75" rx="8" ry="10" fill="#fff6d9" />
      <path
        d="M164 120Q136 100 158 69q15 4 10 25l12-17v43M0 120V83q20 8 15 22l12-11 11 26"
        fill="#5f8654"
      />
    </g>
    <g v-else-if="theme === 1">
      <rect width="180" height="120" fill="#d8e8d6" />
      <circle cx="50" cy="32" r="20" fill="#f7c660" />
      <path d="M0 43q41 1 70 15l61-42 49 24v80H0Z" fill="#9dc3a8" />
      <path d="M0 70 64 40l55 35 61-36v81H0Z" fill="#649a79" />
      <path d="M0 86Q96 50 180 94v26H0Z" fill="#a4c05f" />
      <path d="M65 120q70-17 44-23T80 79H67q-7 12 21 19t-56 22Z" fill="#fbefa4" />
      <path d="M75 61h44v28H75Z" fill="#efd6a5" />
      <path d="M55 64 74 44 94 63V89H55Z" fill="#fff4d1" />
      <path d="M49 65 72 40h32l21 25H91L74 48 56 65Z" fill="#34625a" />
      <path d="M69 89V69h10v20m19-20h7v9h-7zm11 0h7v9h-7" fill="#a96b37" />
      <path d="M145 117V40" stroke="#6d573d" stroke-width="6" />
      <path d="M145 10q-33 35-22 59t41 5q12-19-19-64Z" fill="#397d59" />
      <path d="M0 69q30-8 39 32 22-7 34 19H0Zm100 51q25-28 46-16 9-21 34-20v36" fill="#32674d" />
    </g>
    <g v-else-if="theme === 2">
      <rect width="180" height="120" fill="#395b7d" />
      <path d="M127 13q-6 28 23 26c-20 28-55-12-23-26" fill="#f6dfa0" />
      <path d="M0 81 34 59l38 15 31-17 42 14 35-23v72H0Z" fill="#547f92" />
      <path d="M0 101 69 73l45 13 66-17v51H0Z" fill="#294760" />
      <path
        d="M28 37v16m-8-8h16m37-21v15m-7-8h14m10 13v11m-5-5h10m58 9v9m-5-5h10"
        stroke="#f4d993"
        stroke-width="3"
        stroke-linecap="round"
      />
      <path d="M43 72Q68 68 91 85q28-19 53-12l-7 24q-28-1-46 10-16-11-42-9Z" fill="#f1c57d" />
      <path d="M48 67Q71 64 91 80q22-16 46-13l-4 24q-20-2-42 12-17-13-39-11Z" fill="#fff0ca" />
      <path d="M91 79v24" stroke="#d4b66f" stroke-width="3" />
    </g>
    <g v-else>
      <rect width="180" height="120" fill="#bdded2" />
      <circle cx="100" cy="30" r="16" fill="#fff1ac" />
      <path d="M0 42q30-21 69 1t111-12v89H0Z" fill="#80ae74" />
      <path d="M0 47q63 37 180 18v55H0Z" fill="#e3cf69" />
      <path
        d="M117 63q-68 10-92 57M137 64q-21 19-15 56m31-56q4 25 27 45M92 60Q17 65 0 76"
        fill="none"
        stroke="#f2e491"
        stroke-width="6"
      />
      <path
        d="M24 120Q1 101 0 64q24 1 29 28 4-53 31-61 9 54-27 89Zm126 0q-23-42-2-64 15 14 12 38 5-17 20-22v48"
        fill="#397950"
      />
      <circle cx="85" cy="58" r="29" stroke="#365c43" stroke-width="8" fill="#fcffec" fill-opacity=".65" />
      <path d="M104 79l25 27" fill="none" stroke="#395543" stroke-width="12" stroke-linecap="round" />
      <path d="M83 74Q65 42 97 40 107 54 83 74" fill="#669556" />
    </g>
  </svg>
</template>

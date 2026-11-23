<template>
  <el-tag :type="type" :effect="effect" :size="size" round>{{ text }}</el-tag>
</template>

<script setup>
import { computed } from 'vue'
import { ACTIVITY_STATUS, SIGNUP_STATUS, CHECKIN_STATUS, NOTICE_STATUS, USER_STATUS } from '@/utils/dict'

const props = defineProps({
  value: { type: [Number, String], default: null },
  // activity | signup | checkin | notice | user
  kind: { type: String, default: 'activity' },
  effect: { type: String, default: 'light' },
  size: { type: String, default: 'default' },
})

const MAPS = {
  activity: ACTIVITY_STATUS,
  signup: SIGNUP_STATUS,
  checkin: CHECKIN_STATUS,
  notice: NOTICE_STATUS,
  user: USER_STATUS,
}

const item = computed(() => {
  const map = MAPS[props.kind] || ACTIVITY_STATUS
  const v = props.value === null || props.value === undefined ? '' : Number(props.value)
  return map[v] || { text: '未知', type: 'info' }
})

const text = computed(() => item.value.text)
const type = computed(() => item.value.type || 'info')
</script>

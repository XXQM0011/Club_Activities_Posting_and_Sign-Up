<template>
  <div ref="chartRef" :style="{ height, width: '100%' }"></div>
</template>

<script setup>
import { ref, shallowRef, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  option: { type: Object, default: () => ({}) },
  height: { type: String, default: '320px' },
})

const chartRef = ref(null)
const chart = shallowRef(null)
let resizeObserver = null

function init() {
  if (!chartRef.value) return
  if (chart.value) chart.value.dispose()
  chart.value = echarts.init(chartRef.value)
  chart.value.setOption(props.option || {}, true)
}

function resize() {
  chart.value?.resize()
}

watch(
  () => props.option,
  (opt) => {
    if (!chart.value) {
      nextTick(init)
      return
    }
    chart.value.setOption(opt || {}, true)
  },
  { deep: true }
)

onMounted(() => {
  nextTick(init)
  window.addEventListener('resize', resize)
  if (window.ResizeObserver && chartRef.value) {
    resizeObserver = new ResizeObserver(() => resize())
    resizeObserver.observe(chartRef.value)
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  resizeObserver?.disconnect()
  chart.value?.dispose()
  chart.value = null
})
</script>

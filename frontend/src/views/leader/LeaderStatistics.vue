<template>
  <div v-loading="loading" class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">统计分析</h2>
        <p class="page-sub">我负责社团的活动与报名数据</p>
      </div>
      <el-radio-group v-model="days" @change="loadTrend">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="14">近 14 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
      </el-radio-group>
    </div>

    <el-row :gutter="16" class="stat-cards">
      <el-col :xs="12" :sm="8" :md="4" v-for="c in cards" :key="c.key">
        <div class="page-card stat-card">
          <div class="stat-icon" :style="{ background: c.bg, color: c.color }">
            <el-icon :size="22"><component :is="c.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <b>{{ c.value }}</b>
            <span>{{ c.label }}</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动创建趋势</h3>
          <ChartBox :option="activityTrendOption" height="300px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">报名增长趋势</h3>
          <ChartBox :option="signupTrendOption" height="300px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动分类分布</h3>
          <ChartBox :option="categoryOption" height="320px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动状态分布</h3>
          <ChartBox :option="statusOption" height="320px" />
        </div>
      </el-col>
    </el-row>

    <div class="page-card chart-card">
      <h3 class="card-title">签到率排行（已结束活动 Top 10）</h3>
      <el-table v-loading="loading" :data="checkinRates" stripe style="width: 100%">
        <el-table-column type="index" label="排名" width="80" align="center" />
        <el-table-column prop="title" label="活动名称" min-width="240" show-overflow-tooltip />
        <el-table-column prop="enrolledCount" label="报名人数" width="120" align="center" />
        <el-table-column prop="checkinCount" label="签到人数" width="120" align="center" />
        <el-table-column label="签到率" width="220" align="center">
          <template #default="{ row }">
            <el-progress
              :percentage="calcRate(row)"
              :color="calcRate(row) >= 80 ? '#67c23a' : calcRate(row) >= 50 ? '#e6a23c' : '#f56c6c'"
            />
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && checkinRates.length === 0" description="暂无已结束的活动" :image-size="70" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  User, OfficeBuilding, Calendar, Tickets, CircleCheck, Star,
} from '@element-plus/icons-vue'
import {
  statOverview, statActivityTrend, statSignupTrend, statCategory, statStatus, statCheckinRate,
} from '@/api/stat'
import ChartBox from '@/components/ChartBox.vue'

const loading = ref(false)
const days = ref(7)
const overview = ref({})
const activityTrend = ref([])
const signupTrend = ref([])
const categoryData = ref([])
const statusData = ref([])
const checkinRates = ref([])

const cards = computed(() => [
  { key: 'user', label: '平台用户', value: overview.value.userCount ?? 0, icon: User, color: '#409eff', bg: '#ecf5ff' },
  { key: 'club', label: '在册社团', value: overview.value.clubCount ?? 0, icon: OfficeBuilding, color: '#67c23a', bg: '#f0f9eb' },
  { key: 'activity', label: '活动总数', value: overview.value.activityCount ?? 0, icon: Calendar, color: '#e6a23c', bg: '#fdf6ec' },
  { key: 'signup', label: '报名人次', value: overview.value.signupCount ?? 0, icon: Tickets, color: '#f56c6c', bg: '#fef0f0' },
  { key: 'checkin', label: '签到人次', value: overview.value.checkinCount ?? 0, icon: CircleCheck, color: '#909399', bg: '#f4f4f5' },
  { key: 'score', label: '平均评分', value: overview.value.avgScore ?? 0, icon: Star, color: '#b8860b', bg: '#fdf6ec' },
])

const activityTrendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 20, top: 24, bottom: 30 },
  xAxis: {
    type: 'category',
    data: activityTrend.value.map((i) => String(i.date).slice(5)),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#909399' },
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: { color: '#909399' },
    splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  series: [
    {
      name: '新增活动',
      type: 'line',
      smooth: true,
      data: activityTrend.value.map((i) => i.count),
      itemStyle: { color: '#409eff' },
      areaStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(64,158,255,0.35)' },
            { offset: 1, color: 'rgba(64,158,255,0.02)' },
          ],
        },
      },
    },
  ],
}))

const signupTrendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 40, right: 20, top: 24, bottom: 30 },
  xAxis: {
    type: 'category',
    data: signupTrend.value.map((i) => String(i.date).slice(5)),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#909399' },
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: { color: '#909399' },
    splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  series: [
    {
      name: '报名人次',
      type: 'bar',
      data: signupTrend.value.map((i) => i.count),
      itemStyle: { color: '#67c23a', borderRadius: [4, 4, 0, 0] },
      barMaxWidth: 22,
    },
  ],
}))

const categoryOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}: {c} 个 ({d}%)' },
  legend: { bottom: 0, textStyle: { color: '#606266' } },
  series: [
    {
      name: '活动分类',
      type: 'pie',
      radius: ['42%', '66%'],
      center: ['50%', '44%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: true, formatter: '{b}\n{c}' },
      data: categoryData.value.map((i) => ({ name: i.name, value: i.value })),
    },
  ],
}))

const statusOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}: {c} 个 ({d}%)' },
  legend: { bottom: 0, textStyle: { color: '#606266' } },
  series: [
    {
      name: '活动状态',
      type: 'pie',
      radius: '62%',
      center: ['50%', '44%'],
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: true, formatter: '{b}\n{c}' },
      data: statusData.value.map((i) => ({ name: i.name, value: i.value })),
    },
  ],
}))

function calcRate(row) {
  const enrolled = Number(row.enrolledCount) || 0
  const checked = Number(row.checkinCount) || 0
  if (enrolled <= 0) return 0
  return Math.min(100, Math.round((checked / enrolled) * 100))
}

async function loadAll() {
  loading.value = true
  try {
    const [ov, cat, st, cr] = await Promise.all([
      statOverview(),
      statCategory(),
      statStatus(),
      statCheckinRate(10),
    ])
    overview.value = ov.data || {}
    categoryData.value = cat.data || []
    statusData.value = st.data || []
    checkinRates.value = cr.data || []
  } finally {
    loading.value = false
  }
}

async function loadTrend() {
  const [at, sg] = await Promise.all([statActivityTrend(days.value), statSignupTrend(days.value)])
  activityTrend.value = at.data || []
  signupTrend.value = sg.data || []
}

onMounted(() => {
  loadAll()
  loadTrend()
})
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.stat-cards {
  margin-bottom: 16px;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px !important;
  margin-bottom: 16px;
}

.stat-icon {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.stat-body b {
  font-size: 20px;
  font-weight: 700;
  color: #1f2d3d;
  line-height: 1.2;
}

.stat-body span {
  font-size: 12px;
  color: #909399;
  white-space: nowrap;
}

.chart-card {
  margin-bottom: 16px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 12px;
}
</style>

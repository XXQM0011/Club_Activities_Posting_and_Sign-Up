<template>
  <div v-loading="loading" class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">统计分析</h2>
        <p class="page-sub">平台全量数据统计与可视化分析</p>
      </div>
      <div class="head-actions">
        <el-radio-group v-model="days" @change="loadTrend">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="14">近 14 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
          <el-radio-button :value="90">近 90 天</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
      </div>
    </div>

    <!-- 指标卡 -->
    <el-row :gutter="16">
      <el-col :xs="12" :sm="8" :md="6" v-for="c in cards" :key="c.key">
        <div class="page-card metric-card">
          <div class="metric-icon" :style="{ background: c.bg, color: c.color }">
            <el-icon :size="22"><component :is="c.icon" /></el-icon>
          </div>
          <div class="metric-body">
            <div class="metric-value">{{ c.value }}<small v-if="c.unit">{{ c.unit }}</small></div>
            <div class="metric-label">{{ c.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 趋势 -->
    <div class="page-card chart-card">
      <div class="card-head">
        <h3 class="card-title">活动与报名趋势</h3>
        <span class="card-sub">统计区间：近 {{ days }} 天</span>
      </div>
      <ChartBox :option="trendOption" height="340px" />
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动状态分布</h3>
          <ChartBox :option="statusOption" height="320px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动分类分布</h3>
          <ChartBox :option="categoryOption" height="320px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">社团活跃度排行（活动数 / 报名数）</h3>
          <ChartBox :option="clubOption" height="360px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <h3 class="card-title">活动签到率排行</h3>
          <ChartBox :option="checkinOption" height="360px" />
        </div>
      </el-col>
    </el-row>

    <!-- 明细表 -->
    <div class="page-card">
      <div class="card-head">
        <h3 class="card-title">热门活动明细（Top 10）</h3>
      </div>
      <el-table :data="hotList" stripe size="small">
        <el-table-column type="index" label="排名" width="70" align="center" />
        <el-table-column prop="title" label="活动名称" min-width="240" show-overflow-tooltip />
        <el-table-column label="报名情况" width="200" align="center">
          <template #default="{ row }">
            <div class="progress-cell">
              <el-progress
                :percentage="percent(row.enrolledCount, row.capacity)"
                :stroke-width="8"
                :show-text="false"
              />
              <span class="progress-text">{{ row.enrolledCount }}/{{ row.capacity }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="170" align="center">
          <template #default="{ row }">
            <el-rate :model-value="Number(row.scoreAvg) || 0" disabled size="small" show-score score-template="{value}" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="$router.push(`/activities/${row.id}`)">
              查看
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  User, OfficeBuilding, Calendar, Tickets, Checked, Document, Star, Refresh, DataAnalysis,
} from '@element-plus/icons-vue'
import {
  statOverview, statActivityTrend, statSignupTrend, statCategory,
  statClubRanking, statHotActivities, statStatus, statCheckinRate,
} from '@/api/stat'
import ChartBox from '@/components/ChartBox.vue'

const loading = ref(false)
const days = ref(7)
const overview = ref({})
const activityTrend = ref([])
const signupTrend = ref([])
const categoryDist = ref([])
const clubRanking = ref([])
const hotList = ref([])
const statusDist = ref([])
const checkinRate = ref([])

const cards = computed(() => {
  const o = overview.value
  return [
    { key: 'user', label: '平台用户', value: o.userCount ?? 0, icon: User, bg: '#ecf5ff', color: '#409eff' },
    { key: 'club', label: '在册社团', value: o.clubCount ?? 0, icon: OfficeBuilding, bg: '#f0f9eb', color: '#67c23a' },
    { key: 'activity', label: '活动总数', value: o.activityCount ?? 0, icon: Calendar, bg: '#fdf6ec', color: '#e6a23c' },
    { key: 'ongoing', label: '进行中活动', value: o.ongoingActivityCount ?? 0, icon: DataAnalysis, bg: '#fef0f0', color: '#f56c6c' },
    { key: 'signup', label: '报名人次', value: o.signupCount ?? 0, icon: Tickets, bg: '#f5f0ff', color: '#9b23ea' },
    { key: 'checkin', label: '签到人次', value: o.checkinCount ?? 0, icon: Checked, bg: '#e8f8f5', color: '#11998e' },
    { key: 'comment', label: '评价总数', value: o.commentCount ?? 0, icon: Document, bg: '#fff4e6', color: '#ff9a44' },
    {
      key: 'score', label: '平均评分', value: o.avgScore ?? 0, unit: ' 分',
      icon: Star, bg: '#fff0f0', color: '#fc6076',
    },
  ]
})

function percent(a, b) {
  if (!b) return 0
  return Math.min(100, Math.round((Number(a || 0) / Number(b)) * 100))
}

const trendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  legend: { data: ['新增活动', '报名人次'], top: 0, textStyle: { color: '#606266' } },
  grid: { left: 50, right: 30, top: 40, bottom: 40 },
  xAxis: {
    type: 'category',
    data: activityTrend.value.map((i) => String(i.date).slice(5)),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#909399' },
  },
  yAxis: [
    {
      type: 'value', name: '活动', minInterval: 1,
      axisLabel: { color: '#909399' }, splitLine: { lineStyle: { color: '#f0f2f5' } },
    },
    {
      type: 'value', name: '报名', minInterval: 1,
      axisLabel: { color: '#909399' }, splitLine: { show: false },
    },
  ],
  series: [
    {
      name: '新增活动', type: 'bar', barMaxWidth: 22,
      data: activityTrend.value.map((i) => i.count),
      itemStyle: { color: '#409eff', borderRadius: [4, 4, 0, 0] },
    },
    {
      name: '报名人次', type: 'line', smooth: true, yAxisIndex: 1,
      data: signupTrend.value.map((i) => i.count),
      itemStyle: { color: '#f56c6c' },
      areaStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(245,108,108,0.28)' },
            { offset: 1, color: 'rgba(245,108,108,0.02)' },
          ],
        },
      },
    },
  ],
}))

const statusOption = computed(() => ({
  tooltip: { trigger: 'item', formatter: '{b}: {c} 个 ({d}%)' },
  legend: { bottom: 0, textStyle: { color: '#606266' }, itemWidth: 10, itemHeight: 10 },
  series: [
    {
      type: 'pie',
      radius: ['38%', '62%'],
      center: ['50%', '44%'],
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { formatter: '{b}\n{c}' },
      labelLine: { length: 10, length2: 8 },
      data: statusDist.value.filter((i) => Number(i.value) > 0).map((i) => ({ name: i.name, value: i.value })),
    },
  ],
}))

const categoryOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 100, right: 40, top: 20, bottom: 30 },
  xAxis: {
    type: 'value', minInterval: 1,
    axisLabel: { color: '#909399' }, splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  yAxis: {
    type: 'category',
    data: categoryDist.value.map((i) => i.name),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#606266' },
  },
  series: [
    {
      type: 'bar',
      data: categoryDist.value.map((i) => i.value),
      itemStyle: { color: '#67c23a', borderRadius: [0, 4, 4, 0] },
      barMaxWidth: 20,
      label: { show: true, position: 'right', color: '#909399' },
    },
  ],
}))

const clubOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  legend: { data: ['活动数', '报名数'], top: 0, textStyle: { color: '#606266' } },
  grid: { left: 110, right: 40, top: 36, bottom: 24 },
  xAxis: {
    type: 'value', minInterval: 1,
    axisLabel: { color: '#909399' }, splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  yAxis: {
    type: 'category',
    data: clubRanking.value.map((i) => i.name),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#606266', width: 100, overflow: 'truncate' },
  },
  series: [
    {
      name: '活动数', type: 'bar',
      data: clubRanking.value.map((i) => i.activityCount),
      itemStyle: { color: '#409eff', borderRadius: [0, 3, 3, 0] },
      barMaxWidth: 12,
    },
    {
      name: '报名数', type: 'bar',
      data: clubRanking.value.map((i) => i.signupCount),
      itemStyle: { color: '#e6a23c', borderRadius: [0, 3, 3, 0] },
      barMaxWidth: 12,
    },
  ],
}))

const checkinOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 50, right: 30, top: 20, bottom: 90 },
  xAxis: {
    type: 'category',
    data: checkinRate.value.map((i) => i.title),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#606266', rotate: 30, interval: 0, width: 80, overflow: 'truncate' },
  },
  yAxis: {
    type: 'value', max: 100, name: '签到率(%)',
    axisLabel: { color: '#909399' }, splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  series: [
    {
      type: 'bar',
      data: checkinRate.value.map((i) => ({
        value: percent(i.checkinCount, i.enrolledCount),
        itemStyle: { color: '#67c23a', borderRadius: [4, 4, 0, 0] },
      })),
      barMaxWidth: 26,
      label: { show: true, position: 'top', formatter: '{c}%', color: '#909399' },
    },
  ],
}))

async function loadTrend() {
  const [a, s] = await Promise.all([
    statActivityTrend(days.value),
    statSignupTrend(days.value),
  ])
  activityTrend.value = a.data || []
  signupTrend.value = s.data || []
}

async function loadAll() {
  loading.value = true
  try {
    const [o, c, r, h, st, cr] = await Promise.all([
      statOverview(),
      statCategory(),
      statClubRanking(10),
      statHotActivities(10),
      statStatus(),
      statCheckinRate(10),
    ])
    overview.value = o.data || {}
    categoryDist.value = c.data || []
    clubRanking.value = r.data || []
    hotList.value = h.data || []
    statusDist.value = st.data || []
    checkinRate.value = cr.data || []
    await loadTrend()
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.metric-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px;
  margin-bottom: 16px;
}

.metric-icon {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.metric-value {
  font-size: 24px;
  font-weight: 700;
  color: #1f2d3d;
  line-height: 1.2;
}

.metric-value small {
  font-size: 13px;
  font-weight: 400;
  color: #909399;
}

.metric-label {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.chart-card {
  margin-bottom: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 12px;
}

.card-head .card-title {
  margin: 0;
}

.card-sub {
  font-size: 12px;
  color: #909399;
}

.progress-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.progress-cell :deep(.el-progress) {
  flex: 1;
}

.progress-text {
  font-size: 12px;
  color: #606266;
  flex-shrink: 0;
  min-width: 56px;
  text-align: right;
}
</style>

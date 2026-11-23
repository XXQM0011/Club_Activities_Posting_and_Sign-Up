<template>
  <div v-loading="loading" class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">数据看板</h2>
        <p class="page-sub">平台运行总览与近 7 天趋势</p>
      </div>
      <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新数据</el-button>
    </div>

    <!-- 核心指标 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="8" :md="6" v-for="c in cards" :key="c.key">
        <div class="stat-card" :style="{ background: c.gradient }">
          <div class="stat-top">
            <span class="stat-label">{{ c.label }}</span>
            <el-icon :size="20" class="stat-icon"><component :is="c.icon" /></el-icon>
          </div>
          <div class="stat-value">{{ c.value }}</div>
          <div class="stat-foot">{{ c.foot }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="16">
        <div class="page-card chart-card">
          <div class="card-head">
            <h3 class="card-title">平台活跃趋势</h3>
            <el-tag size="small" effect="plain">近 7 天</el-tag>
          </div>
          <ChartBox :option="trendOption" height="320px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="8">
        <div class="page-card chart-card">
          <div class="card-head">
            <h3 class="card-title">活动状态分布</h3>
          </div>
          <ChartBox :option="statusOption" height="320px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <div class="card-head">
            <h3 class="card-title">活动分类分布</h3>
          </div>
          <ChartBox :option="categoryOption" height="300px" />
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card chart-card">
          <div class="card-head">
            <h3 class="card-title">社团活跃度排行</h3>
          </div>
          <ChartBox :option="clubOption" height="300px" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="page-card">
          <div class="card-head">
            <h3 class="card-title">热门活动 Top5</h3>
            <el-button link type="primary" size="small" @click="$router.push('/activities')">
              查看全部
            </el-button>
          </div>
          <div class="hot-list">
            <div
              v-for="(h, i) in hotActivities"
              :key="h.id"
              class="hot-item"
              @click="$router.push(`/activities/${h.id}`)"
            >
              <span class="hot-rank" :class="`rank-${i + 1}`">{{ i + 1 }}</span>
              <span class="hot-title ellipsis">{{ h.title }}</span>
              <span class="hot-value">{{ h.enrolledCount }}/{{ h.capacity }}</span>
              <el-rate v-if="h.scoreAvg" :model-value="Number(h.scoreAvg)" disabled size="small" />
            </div>
            <el-empty v-if="hotActivities.length === 0" description="暂无数据" :image-size="60" />
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :md="12">
        <div class="page-card">
          <div class="card-head">
            <h3 class="card-title">快捷入口</h3>
          </div>
          <div class="quick-grid">
            <div
              v-for="q in quickLinks"
              :key="q.path"
              class="quick-item"
              @click="$router.push(q.path)"
            >
              <div class="quick-icon" :style="{ background: q.bg, color: q.color }">
                <el-icon :size="20"><component :is="q.icon" /></el-icon>
              </div>
              <span class="quick-label">{{ q.label }}</span>
              <el-badge v-if="q.badge > 0" :value="q.badge" class="quick-badge" />
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  User, OfficeBuilding, Calendar, Tickets, Refresh, Checked, Star,
  Document, DataAnalysis,
} from '@element-plus/icons-vue'
import { statDashboard } from '@/api/stat'
import { pendingCount } from '@/api/activity'
import ChartBox from '@/components/ChartBox.vue'

const loading = ref(false)
const data = ref({})
const pending = ref(0)

const overview = computed(() => data.value.overview || {})
const activityTrend = computed(() => data.value.activityTrend || [])
const signupTrend = computed(() => data.value.signupTrend || [])
const statusDist = computed(() => data.value.statusDistribution || [])
const categoryDist = computed(() => data.value.categoryDistribution || [])
const clubRanking = computed(() => data.value.clubRanking || [])
const hotActivities = computed(() => data.value.hotActivities || [])

const cards = computed(() => [
  {
    key: 'user', label: '平台用户', value: overview.value.userCount ?? 0, foot: '已启用账号数',
    icon: User, gradient: 'linear-gradient(135deg, #667eea, #764ba2)',
  },
  {
    key: 'club', label: '在册社团', value: overview.value.clubCount ?? 0, foot: '正常运营社团',
    icon: OfficeBuilding, gradient: 'linear-gradient(135deg, #11998e, #38ef7d)',
  },
  {
    key: 'activity', label: '活动总数', value: overview.value.activityCount ?? 0,
    foot: `进行中 ${overview.value.ongoingActivityCount ?? 0} 个`,
    icon: Calendar, gradient: 'linear-gradient(135deg, #f7971e, #ffd200)',
  },
  {
    key: 'signup', label: '报名人次', value: overview.value.signupCount ?? 0, foot: '已通过报名',
    icon: Tickets, gradient: 'linear-gradient(135deg, #f857a6, #ff5858)',
  },
  {
    key: 'checkin', label: '签到人次', value: overview.value.checkinCount ?? 0, foot: '正常签到记录',
    icon: Checked, gradient: 'linear-gradient(135deg, #43cea2, #185a9d)',
  },
  {
    key: 'comment', label: '活动评价', value: overview.value.commentCount ?? 0, foot: '学生评价总数',
    icon: Document, gradient: 'linear-gradient(135deg, #5f72bd, #9b23ea)',
  },
  {
    key: 'score', label: '平均评分', value: overview.value.avgScore ?? 0, foot: '满分 5 分',
    icon: Star, gradient: 'linear-gradient(135deg, #ff9a44, #fc6076)',
  },
  {
    key: 'pending', label: '待审核', value: pending.value, foot: '待处理活动',
    icon: DataAnalysis, gradient: 'linear-gradient(135deg, #4facfe, #00f2fe)',
  },
])

const quickLinks = computed(() => [
  { path: '/admin/audit', label: '活动审核', icon: Checked, bg: '#fdf6ec', color: '#e6a23c', badge: pending.value },
  { path: '/admin/users', label: '用户管理', icon: User, bg: '#ecf5ff', color: '#409eff', badge: 0 },
  { path: '/admin/clubs', label: '社团管理', icon: OfficeBuilding, bg: '#f0f9eb', color: '#67c23a', badge: 0 },
  { path: '/admin/notices', label: '公告管理', icon: Document, bg: '#fef0f0', color: '#f56c6c', badge: 0 },
  { path: '/admin/statistics', label: '统计分析', icon: DataAnalysis, bg: '#f4f4f5', color: '#606266', badge: 0 },
  { path: '/admin/logs', label: '操作日志', icon: Document, bg: '#f5f0ff', color: '#9b23ea', badge: 0 },
])

const trendOption = computed(() => ({
  tooltip: { trigger: 'axis' },
  legend: { data: ['新增活动', '报名人次'], bottom: 0, textStyle: { color: '#606266' } },
  grid: { left: 45, right: 24, top: 30, bottom: 50 },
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
    {
      name: '报名人次',
      type: 'line',
      smooth: true,
      data: signupTrend.value.map((i) => i.count),
      itemStyle: { color: '#67c23a' },
      areaStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(103,194,58,0.28)' },
            { offset: 1, color: 'rgba(103,194,58,0.02)' },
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
      radius: ['40%', '64%'],
      center: ['50%', '44%'],
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      data: statusDist.value
        .filter((i) => Number(i.value) > 0)
        .map((i) => ({ name: i.name, value: i.value })),
    },
  ],
}))

const categoryOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 90, right: 30, top: 20, bottom: 24 },
  xAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: { color: '#909399' },
    splitLine: { lineStyle: { color: '#f0f2f5' } },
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
      itemStyle: { color: '#409eff', borderRadius: [0, 4, 4, 0] },
      barMaxWidth: 18,
    },
  ],
}))

const clubOption = computed(() => ({
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 100, right: 30, top: 20, bottom: 24 },
  xAxis: {
    type: 'value',
    minInterval: 1,
    axisLabel: { color: '#909399' },
    splitLine: { lineStyle: { color: '#f0f2f5' } },
  },
  yAxis: {
    type: 'category',
    data: clubRanking.value.map((i) => i.name),
    axisLine: { lineStyle: { color: '#e4e7ed' } },
    axisLabel: { color: '#606266' },
  },
  series: [
    {
      name: '活动数',
      type: 'bar',
      data: clubRanking.value.map((i) => i.activityCount),
      itemStyle: { color: '#67c23a', borderRadius: [0, 4, 4, 0] },
      barMaxWidth: 18,
    },
  ],
}))

async function loadAll() {
  loading.value = true
  try {
    const [dashRes, pendingRes] = await Promise.all([
      statDashboard(),
      pendingCount().catch(() => ({ data: 0 })),
    ])
    data.value = dashRes.data || {}
    pending.value = pendingRes.data || 0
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

.stat-row {
  margin-bottom: 0;
}

.stat-card {
  border-radius: 12px;
  padding: 18px;
  color: #fff;
  margin-bottom: 16px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.1);
  transition: transform 0.25s;
}

.stat-card:hover {
  transform: translateY(-3px);
}

.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.stat-label {
  font-size: 13px;
  opacity: 0.92;
}

.stat-icon {
  opacity: 0.85;
}

.stat-value {
  font-size: 28px;
  font-weight: 700;
  line-height: 1.2;
  margin-bottom: 4px;
}

.stat-foot {
  font-size: 12px;
  opacity: 0.8;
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
  margin: 0;
}

.hot-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 120px;
}

.hot-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.hot-item:hover {
  background: #f5f9ff;
}

.hot-rank {
  width: 22px;
  height: 22px;
  border-radius: 6px;
  background: #f0f2f5;
  color: #909399;
  font-size: 12px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.hot-rank.rank-1 {
  background: #fef0f0;
  color: #f56c6c;
}

.hot-rank.rank-2 {
  background: #fdf6ec;
  color: #e6a23c;
}

.hot-rank.rank-3 {
  background: #f0f9eb;
  color: #67c23a;
}

.hot-title {
  flex: 1;
  font-size: 13px;
  color: #303133;
  min-width: 0;
}

.hot-value {
  font-size: 12px;
  color: #909399;
  flex-shrink: 0;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.quick-item {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 8px;
  border-radius: 10px;
  border: 1px solid #ebeef5;
  cursor: pointer;
  transition: all 0.2s;
}

.quick-item:hover {
  border-color: #c6e2ff;
  background: #f9fbff;
  transform: translateY(-2px);
}

.quick-icon {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.quick-label {
  font-size: 13px;
  color: #606266;
}

.quick-badge {
  position: absolute;
  top: 8px;
  right: 8px;
}
</style>

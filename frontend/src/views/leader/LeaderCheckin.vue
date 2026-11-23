<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">签到管理</h2>
        <p class="page-sub">{{ pageSub }}</p>
      </div>
      <el-button :icon="Refresh" @click="loadData">刷新</el-button>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <el-radio-group v-model="activeTab" @change="handleTabChange">
          <el-radio-button value="ongoing">进行中</el-radio-button>
          <el-radio-button value="signup">报名中</el-radio-button>
          <el-radio-button value="all">全部可签到</el-radio-button>
        </el-radio-group>

        <el-select
          v-if="clubs.length > 0"
          v-model="query.clubId"
          placeholder="全部社团"
          clearable
          style="width: 180px; margin-left: 8px"
          @change="handleSearch"
        >
          <el-option v-for="c in clubs" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>

        <el-input
          v-model="query.keyword"
          placeholder="搜索活动标题"
          clearable
          style="width: 220px; margin-left: auto"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button :icon="Search" @click="handleSearch">搜索</el-button>
      </div>
    </div>

    <div v-loading="loading" class="activity-grid-wrap">
      <el-empty
        v-if="!loading && list.length === 0"
        :description="emptyText"
      />
      <el-row v-else :gutter="16">
        <el-col v-for="row in list" :key="row.id" :xs="24" :sm="12" :lg="8">
          <div class="page-card activity-card">
            <div class="ac-cover">
              <img v-if="row.cover" :src="row.cover" class="cover-img" :alt="row.title" />
              <div v-else class="cover-placeholder">{{ (row.title || '活').slice(0, 1) }}</div>
              <div class="ac-cover-tag">
                <StatusTag :value="row.status" kind="activity" size="small" />
              </div>
            </div>

            <div class="ac-body">
              <h3 class="ac-title ellipsis" :title="row.title">{{ row.title }}</h3>
              <div class="ac-sub ellipsis">
                {{ row.clubName }}<span v-if="row.categoryName"> · {{ row.categoryName }}</span>
              </div>

              <div class="ac-meta">
                <span class="ac-meta-label">活动时间</span>
                <span class="ac-meta-value">
                  {{ row.startTime }}<br />
                  <span class="ac-meta-end">至 {{ row.endTime }}</span>
                </span>
              </div>

              <div class="ac-meta">
                <span class="ac-meta-label">报名/应到</span>
                <span class="ac-meta-value">
                  <b>{{ row.enrolledCount || 0 }}</b> / {{ row.capacity || 0 }} 人
                </span>
              </div>

              <div class="ac-checkin">
                <el-tag :type="windowTagType(row.checkinWindowStatus)" size="small" effect="plain">
                  签到{{ row.checkinWindowStatus || '未发起' }}
                </el-tag>
                <span v-if="row.checkinMode" class="ac-mode">{{ row.checkinModeText }}</span>
                <span v-else class="ac-mode ac-mode-off">尚未设置签到方式</span>
              </div>
            </div>

            <div class="ac-actions">
              <el-button link type="primary" size="small" @click="$router.push(`/leader/signups/${row.id}`)">
                报名名单
              </el-button>
              <el-button
                :type="row.checkinWindowStatus === '进行中' ? 'success' : 'primary'"
                :icon="Location"
                @click="goCheckin(row)"
              >
                {{ row.checkinWindowStatus === '进行中' ? '查看签到' : '发起签到' }}
              </el-button>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <div v-if="total > 0" class="pagination-wrap">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :page-sizes="[9, 12, 24]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @size-change="loadData"
        @current-change="loadData"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh, Location } from '@element-plus/icons-vue'
import { myActivities } from '@/api/activity'
import { myClubs, listClubs } from '@/api/club'
import { useUserStore } from '@/stores/user'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const clubs = ref([])
const activeTab = ref('ongoing')

const pageSub = computed(() =>
  userStore.isAdmin
    ? '管理员视角：这里显示全部社团当前可以签到的活动，选择活动后进入发起签到'
    : '这里显示您负责社团当前可以签到的活动，选择活动后进入发起签到',
)

const query = reactive({
  mine: true,
  keyword: '',
  clubId: null,
  current: 1,
  size: 9,
})

const emptyText = computed(() => {
  if (query.keyword) return '没有匹配的活动'
  const scope = userStore.isAdmin ? '目前没有' : '您的社团目前没有'
  if (activeTab.value === 'ongoing') return `${scope}进行中的活动`
  if (activeTab.value === 'signup') return `${scope}报名中的活动`
  return `${scope}可签到的活动`
})

function buildParams() {
  const params = {
    mine: true,
    keyword: query.keyword || undefined,
    clubId: query.clubId || undefined,
    current: query.current,
    size: query.size,
  }
  // 签到只能在「报名中」或「进行中」的活动里发起，所以这两种状态之外的不展示
  if (activeTab.value === 'ongoing') {
    params.status = 4
  } else if (activeTab.value === 'signup') {
    params.status = 3
  } else {
    params.statuses = '3,4'
  }
  return params
}

async function loadData() {
  loading.value = true
  try {
    const res = await myActivities(buildParams())
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadClubs() {
  try {
    // 管理员没有「我负责的社团」，改成全部社团作为筛选项
    const res = userStore.isAdmin ? await listClubs() : await myClubs()
    clubs.value = res.data || []
  } catch (e) {
    clubs.value = []
  }
}

function handleTabChange() {
  query.current = 1
  loadData()
}

function handleSearch() {
  query.current = 1
  loadData()
}

function goCheckin(row) {
  router.push(`/leader/checkin/${row.id}`)
}

function windowTagType(status) {
  if (status === '进行中') return 'success'
  if (status === '未开始') return 'warning'
  if (status === '已结束') return 'info'
  return 'info'
}

onMounted(() => {
  loadClubs()
  loadData()
})
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.filter-card {
  padding: 16px 20px;
  margin-bottom: 16px;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.activity-grid-wrap {
  min-height: 200px;
}

.activity-card {
  padding: 0;
  margin-bottom: 16px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  transition: box-shadow 0.2s;
}

.activity-card:hover {
  box-shadow: 0 6px 20px 0 rgba(0, 0, 0, 0.12);
}

.ac-cover {
  position: relative;
  height: 132px;
  overflow: hidden;
  background: #f5f7fa;
}

.ac-cover-tag {
  position: absolute;
  top: 8px;
  right: 8px;
}

.ac-body {
  padding: 14px 16px 0;
  flex: 1;
}

.ac-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
}

.ac-sub {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}

.ac-meta {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.6;
}

.ac-meta-label {
  color: #909399;
  flex-shrink: 0;
  width: 58px;
}

.ac-meta-value {
  color: #303133;
}

.ac-meta-value b {
  color: #409eff;
  font-size: 14px;
}

.ac-meta-end {
  color: #909399;
}

.ac-checkin {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0;
  flex-wrap: wrap;
}

.ac-mode {
  font-size: 12px;
  color: #606266;
}

.ac-mode-off {
  color: #c0c4cc;
}

.ac-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  border-top: 1px solid #f0f2f5;
  background: #fafbfc;
}
</style>

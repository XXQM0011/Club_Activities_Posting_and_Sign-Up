<template>
  <div class="page-container">
    <!-- 顶部轮播 + 公告 -->
    <el-row :gutter="16" class="top-row">
      <el-col :xs="24" :md="17">
        <el-carousel height="220px" :interval="5000" class="banner">
          <el-carousel-item v-for="b in banners" :key="b.title">
            <div class="banner-item" :style="{ background: b.bg }">
              <h2 class="banner-title">{{ b.title }}</h2>
              <p class="banner-desc">{{ b.desc }}</p>
            </div>
          </el-carousel-item>
        </el-carousel>
      </el-col>
      <el-col :xs="24" :md="7">
        <div class="notice-panel">
          <div class="notice-head">
            <span class="notice-title"><el-icon><Bell /></el-icon> 最新公告</span>
            <el-link type="primary" :underline="false" @click="$router.push('/notices')">更多</el-link>
          </div>
          <el-scrollbar height="176px">
            <div
              v-for="n in notices"
              :key="n.id"
              class="notice-item"
              @click="$router.push(`/notices/${n.id}`)"
            >
              <el-tag v-if="n.isTop === 1" type="danger" size="small" effect="plain">置顶</el-tag>
              <span class="notice-text ellipsis">{{ n.title }}</span>
            </div>
            <el-empty v-if="notices.length === 0" description="暂无公告" :image-size="60" />
          </el-scrollbar>
        </div>
      </el-col>
    </el-row>

    <!-- 筛选区 -->
    <div class="filter-card">
      <div class="filter-row">
        <span class="filter-label">活动分类：</span>
        <el-radio-group v-model="query.categoryId" size="default" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button v-for="c in categories" :key="c.id" :value="c.id">
            {{ c.name }}
          </el-radio-button>
        </el-radio-group>
      </div>

      <div class="filter-row">
        <span class="filter-label">排序：</span>
        <el-radio-group v-model="sortValue" size="default" @change="handleSortChange">
          <el-radio-button value="createTime">最新发布</el-radio-button>
          <el-radio-button value="startTime">即将开始</el-radio-button>
          <el-radio-button value="enrolledCount">最热门</el-radio-button>
        </el-radio-group>

        <div class="search-box">
          <el-input
            v-model="query.keyword"
            placeholder="搜索活动名称 / 关键词"
            clearable
            class="search-input"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
        </div>
      </div>

      <div class="filter-row">
        <span class="filter-label">快速筛选：</span>
        <el-checkbox v-model="query.joined" label="只看我报名的" @change="handleSearch" />
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          size="default"
          class="date-picker"
          @change="handleSearch"
        />
      </div>
    </div>

    <!-- 活动列表 -->
    <div v-loading="loading" class="activity-wrap">
      <el-row :gutter="16">
        <el-col v-for="a in list" :key="a.id" :xs="24" :sm="12" :md="8" :lg="6" class="card-col">
          <ActivityCard :activity="a" />
        </el-col>
      </el-row>

      <el-empty v-if="!loading && list.length === 0" description="没有找到符合条件的活动" />

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.current"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[8, 12, 24, 48]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSearch"
          @current-change="loadData"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { pageActivities, listActivityCategories } from '@/api/activity'
import { latestNotices } from '@/api/notice'
import ActivityCard from '@/components/ActivityCard.vue'

const banners = [
  {
    title: '发现社团精彩，报名心动活动',
    desc: '一站式浏览校园社团活动，扫码签到、在线评价',
    bg: 'linear-gradient(135deg, #2c5fb8 0%, #4a90e2 100%)',
  },
  {
    title: '名额有限，先到先得',
    desc: '满员自动进入候补队列，有人取消即刻转正',
    bg: 'linear-gradient(135deg, #11998e 0%, #38ef7d 100%)',
  },
  {
    title: '参与活动，积累实践经历',
    desc: '查看历史报名与签到记录，随时回顾成长足迹',
    bg: 'linear-gradient(135deg, #614385 0%, #516395 100%)',
  },
]

const loading = ref(false)
const list = ref([])
const total = ref(0)
const categories = ref([])
const notices = ref([])
const dateRange = ref([])
const sortValue = ref('createTime')

const query = reactive({
  keyword: '',
  categoryId: null,
  joined: false,
  sortBy: 'createTime',
  sortOrder: 'desc',
  current: 1,
  size: 12,
})

function handleSortChange(v) {
  query.sortBy = v
  // 热度与报名数按降序，时间按升序更符合"即将开始"
  query.sortOrder = v === 'startTime' ? 'asc' : 'desc'
  handleSearch()
}

function handleSearch() {
  query.current = 1
  loadData()
}

async function loadData() {
  loading.value = true
  try {
    const params = { ...query }
    if (dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    if (!params.categoryId) delete params.categoryId
    if (!params.keyword) delete params.keyword
    if (!params.joined) delete params.joined

    const res = await pageActivities(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  const res = await listActivityCategories()
  categories.value = res.data || []
}

async function loadNotices() {
  try {
    const res = await latestNotices(6)
    notices.value = res.data || []
  } catch {
    notices.value = []
  }
}

onMounted(() => {
  loadCategories()
  loadNotices()
  loadData()
})
</script>

<style scoped>
.top-row {
  margin-bottom: 16px;
}

.banner {
  border-radius: 10px;
  overflow: hidden;
}

.banner-item {
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 0 48px;
  color: #fff;
}

.banner-title {
  font-size: 28px;
  margin: 0 0 12px;
  font-weight: 700;
}

.banner-desc {
  font-size: 14px;
  margin: 0;
  opacity: 0.9;
}

.notice-panel {
  background: #fff;
  border-radius: 10px;
  padding: 14px 16px;
  height: 220px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  display: flex;
  flex-direction: column;
}

.notice-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  flex-shrink: 0;
}

.notice-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.notice-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 0;
  border-bottom: 1px dashed #f0f0f0;
  cursor: pointer;
  font-size: 13px;
  color: #606266;
}

.notice-item:hover {
  color: #409eff;
}

.notice-text {
  flex: 1;
  min-width: 0;
}

.filter-card {
  background: #fff;
  border-radius: 10px;
  padding: 16px 20px 6px;
  margin-bottom: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}

.filter-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}

.filter-label {
  font-size: 13px;
  color: #909399;
  min-width: 68px;
}

.search-box {
  display: flex;
  gap: 8px;
  margin-left: auto;
}

.search-input {
  width: 240px;
}

.date-picker {
  width: 260px;
}

.activity-wrap {
  min-height: 300px;
}

.card-col {
  margin-bottom: 16px;
}

.pagination-wrap {
  display: flex;
  justify-content: center;
  margin: 12px 0 4px;
}
</style>

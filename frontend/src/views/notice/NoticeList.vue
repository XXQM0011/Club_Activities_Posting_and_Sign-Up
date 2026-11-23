<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">公告通知</h2>
        <p class="page-sub">系统公告与社团通知</p>
      </div>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <span class="filter-label">公告类型</span>
        <el-radio-group v-model="query.type" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button :value="1">系统公告</el-radio-button>
          <el-radio-button :value="2">社团通知</el-radio-button>
        </el-radio-group>
        <el-input
          v-model="query.keyword"
          placeholder="搜索公告标题"
          clearable
          style="width: 240px; margin-left: auto"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      </div>
    </div>

    <div v-loading="loading" class="page-card notice-list">
      <div
        v-for="n in list"
        :key="n.id"
        class="notice-item"
        @click="$router.push(`/notices/${n.id}`)"
      >
        <div class="notice-icon" :class="n.type === 1 ? 'sys' : 'club'">
          <el-icon><Bell v-if="n.type === 1" /><ChatDotSquare v-else /></el-icon>
        </div>
        <div class="notice-main">
          <div class="notice-title-row">
            <el-tag v-if="n.isTop === 1" type="danger" size="small" effect="dark">置顶</el-tag>
            <el-tag :type="n.type === 1 ? 'primary' : 'success'" size="small" effect="plain">
              {{ n.typeText || (n.type === 1 ? '系统公告' : '社团通知') }}
            </el-tag>
            <span class="notice-title ellipsis">{{ n.title }}</span>
          </div>
          <div class="notice-meta">
            <span v-if="n.clubName"><el-icon><OfficeBuilding /></el-icon> {{ n.clubName }}</span>
            <span><el-icon><User /></el-icon> {{ n.publisherName || '系统' }}</span>
            <span><el-icon><Clock /></el-icon> {{ n.publishTime || n.createTime }}</span>
            <span><el-icon><View /></el-icon> {{ n.viewCount || 0 }}</span>
          </div>
        </div>
        <el-icon class="notice-arrow"><ArrowRight /></el-icon>
      </div>

      <el-empty v-if="!loading && list.length === 0" description="暂无公告" />
    </div>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :page-sizes="[10, 20, 50]"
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
import { ref, reactive, onMounted } from 'vue'
import { Search, Bell, ChatDotSquare, OfficeBuilding, User, Clock, View, ArrowRight } from '@element-plus/icons-vue'
import { pageNotices } from '@/api/notice'

const loading = ref(false)
const list = ref([])
const total = ref(0)

const query = reactive({
  keyword: '',
  type: null,
  current: 1,
  size: 10,
})

async function loadData() {
  loading.value = true
  try {
    const res = await pageNotices(query)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.current = 1
  loadData()
}

onMounted(loadData)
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
  gap: 12px;
  flex-wrap: wrap;
}

.filter-label {
  font-size: 14px;
  color: #606266;
}

.notice-list {
  padding: 8px 20px;
  min-height: 200px;
}

.notice-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 0;
  border-bottom: 1px solid #f0f2f5;
  cursor: pointer;
  transition: background 0.2s;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item:hover {
  background: #f9fbff;
}

.notice-icon {
  width: 42px;
  height: 42px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  flex-shrink: 0;
}

.notice-icon.sys {
  background: #ecf5ff;
  color: #409eff;
}

.notice-icon.club {
  background: #f0f9eb;
  color: #67c23a;
}

.notice-main {
  flex: 1;
  min-width: 0;
}

.notice-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 7px;
}

.notice-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
}

.notice-meta {
  display: flex;
  gap: 18px;
  font-size: 12px;
  color: #a8abb2;
  flex-wrap: wrap;
}

.notice-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.notice-arrow {
  color: #c0c4cc;
  flex-shrink: 0;
}
</style>

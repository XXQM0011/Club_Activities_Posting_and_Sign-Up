<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">社团中心</h2>
        <p class="page-sub">发现校园里的每一个精彩组织</p>
      </div>
      <el-input
        v-model="query.keyword"
        placeholder="搜索社团名称或简介"
        clearable
        style="width: 260px"
        @keyup.enter="handleSearch"
        @clear="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
        <template #append>
          <el-button :icon="Search" @click="handleSearch" />
        </template>
      </el-input>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <span class="filter-label">社团类型</span>
        <el-radio-group v-model="query.categoryId" size="default" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <div v-loading="loading" class="club-grid">
      <div v-for="club in list" :key="club.id" class="club-card" @click="$router.push(`/clubs/${club.id}`)">
        <div class="club-logo">
          <img v-if="club.logo" :src="club.logo" class="cover-img" :alt="club.name" />
          <div v-else class="logo-placeholder">{{ (club.name || '社').slice(0, 1) }}</div>
        </div>
        <div class="club-body">
          <h3 class="club-name ellipsis">{{ club.name }}</h3>
          <el-tag size="small" effect="plain" class="mb-8">{{ club.categoryName || '未分类' }}</el-tag>
          <p class="club-intro ellipsis-2">{{ club.intro || '这个社团还没有填写简介' }}</p>
        </div>
        <div class="club-footer">
          <span><el-icon><User /></el-icon> {{ club.memberCount || 0 }} 成员</span>
          <span><el-icon><Calendar /></el-icon> {{ club.activityCount || 0 }} 活动</span>
        </div>
      </div>
      <el-empty v-if="!loading && list.length === 0" description="暂无社团" class="grid-empty" />
    </div>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :page-sizes="[8, 12, 24, 48]"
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
import { Search, User, Calendar } from '@element-plus/icons-vue'
import { pageClubs, listClubCategories } from '@/api/club'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const categories = ref([])

const query = reactive({
  keyword: '',
  categoryId: null,
  current: 1,
  size: 12,
})

async function loadCategories() {
  const res = await listClubCategories()
  categories.value = res.data || []
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageClubs(query)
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

onMounted(() => {
  loadCategories()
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
  gap: 14px;
  flex-wrap: wrap;
}

.filter-label {
  font-size: 14px;
  color: #606266;
  flex-shrink: 0;
}

.club-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  min-height: 200px;
}

@media (max-width: 1400px) {
  .club-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 1000px) {
  .club-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

.club-card {
  background: #fff;
  border-radius: 10px;
  overflow: hidden;
  cursor: pointer;
  transition: all 0.25s;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  display: flex;
  flex-direction: column;
}

.club-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(64, 158, 255, 0.18);
}

.club-logo {
  height: 120px;
  background: linear-gradient(135deg, #ecf5ff, #d9ecff);
  display: flex;
  align-items: center;
  justify-content: center;
}

.logo-placeholder {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  font-size: 26px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.club-body {
  padding: 14px 16px 8px;
  flex: 1;
}

.club-name {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 8px;
}

.mb-8 {
  margin-bottom: 8px;
}

.club-intro {
  font-size: 13px;
  color: #909399;
  line-height: 1.6;
  margin: 0;
  min-height: 42px;
}

.club-footer {
  display: flex;
  justify-content: space-between;
  padding: 10px 16px;
  border-top: 1px solid #f0f2f5;
  font-size: 12px;
  color: #909399;
}

.club-footer span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.grid-empty {
  grid-column: 1 / -1;
}
</style>

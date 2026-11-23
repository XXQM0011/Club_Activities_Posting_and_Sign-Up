<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">我的社团</h2>
        <p class="page-sub">这里显示您已加入的社团，共 {{ total }} 个</p>
      </div>
      <el-button type="primary" plain :icon="Search" @click="$router.push('/clubs')">
        发现更多社团
      </el-button>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <span class="filter-label">社团名称</span>
        <el-input
          v-model="query.keyword"
          placeholder="搜索我加入的社团"
          clearable
          style="width: 260px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button :icon="Search" @click="handleSearch">搜索</el-button>
      </div>
    </div>

    <div v-loading="loading" class="my-club-grid">
      <div v-for="c in list" :key="c.id" class="page-card my-club-card">
        <div class="mc-head" @click="$router.push(`/clubs/${c.id}`)">
          <div class="mc-logo">
            <img v-if="c.logo" :src="c.logo" class="cover-img" :alt="c.name" />
            <div v-else class="logo-placeholder">{{ (c.name || '社').slice(0, 1) }}</div>
          </div>
          <div class="mc-title">
            <h3 class="mc-name ellipsis">{{ c.name }}</h3>
            <div class="mc-tags">
              <el-tag size="small" effect="plain">{{ c.categoryName || '未分类' }}</el-tag>
              <el-tag v-if="c.myRole === 2" size="small" type="warning" effect="light">负责人</el-tag>
              <el-tag v-else size="small" type="info" effect="plain">成员</el-tag>
              <el-tag v-if="c.status === 2" size="small" type="danger" effect="plain">已停用</el-tag>
              <el-tag v-else-if="c.status === 0" size="small" type="warning" effect="plain">待审核</el-tag>
            </div>
          </div>
        </div>

        <p class="mc-intro ellipsis-2">{{ c.intro || '这个社团还没有填写简介' }}</p>

        <div class="mc-meta">
          <span><el-icon><User /></el-icon> {{ c.presidentName || '待定' }} · 负责人</span>
          <span><el-icon><Avatar /></el-icon> {{ c.memberCount || 0 }} 成员</span>
          <span><el-icon><Calendar /></el-icon> {{ c.activityCount || 0 }} 活动</span>
        </div>

        <div class="mc-footer">
          <span class="mc-join">加入时间：{{ c.joinTime || '-' }}</span>
          <div class="mc-actions">
            <el-button size="small" @click="$router.push(`/clubs/${c.id}`)">查看社团</el-button>
            <el-button
              size="small"
              type="danger"
              plain
              :disabled="c.myRole === 2"
              :loading="quittingId === c.id"
              @click="handleQuit(c)"
            >
              {{ c.myRole === 2 ? '负责人不可退出' : '退出社团' }}
            </el-button>
          </div>
        </div>
      </div>

      <el-empty
        v-if="!loading && list.length === 0"
        :description="query.keyword ? '没有匹配的社团' : '您还没有加入任何社团'"
        class="grid-empty page-card"
      >
        <el-button type="primary" @click="$router.push('/clubs')">去逛逛社团</el-button>
      </el-empty>
    </div>

    <div v-if="total > 0" class="pagination-wrap">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :page-sizes="[8, 12, 24, 48]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @size-change="handleSearch"
        @current-change="loadData"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, User, Avatar, Calendar } from '@element-plus/icons-vue'
import { joinedClubs, quitClub } from '@/api/club'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const quittingId = ref(null)

const query = reactive({
  keyword: '',
  current: 1,
  size: 12,
})

async function loadData() {
  loading.value = true
  try {
    const res = await joinedClubs({
      keyword: query.keyword || undefined,
      current: query.current,
      size: query.size,
    })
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

async function handleQuit(club) {
  await ElMessageBox.confirm(`确定要退出「${club.name}」吗？`, '提示', { type: 'warning' })
  quittingId.value = club.id
  try {
    await quitClub(club.id)
    ElMessage.success('已退出社团')
    if (list.value.length === 1 && query.current > 1) {
      query.current -= 1
    }
    await loadData()
  } finally {
    quittingId.value = null
  }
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
  gap: 14px;
  flex-wrap: wrap;
}

.filter-label {
  font-size: 14px;
  color: #606266;
  flex-shrink: 0;
}

.my-club-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  min-height: 200px;
}

@media (max-width: 1300px) {
  .my-club-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 900px) {
  .my-club-grid {
    grid-template-columns: 1fr;
  }
}

.my-club-card {
  padding: 18px 20px;
  display: flex;
  flex-direction: column;
  transition: box-shadow 0.25s;
}

.my-club-card:hover {
  box-shadow: 0 8px 24px rgba(64, 158, 255, 0.16);
}

.mc-head {
  display: flex;
  gap: 12px;
  align-items: center;
  cursor: pointer;
}

.mc-logo {
  width: 52px;
  height: 52px;
  border-radius: 10px;
  overflow: hidden;
  flex-shrink: 0;
  background: linear-gradient(135deg, #ecf5ff, #d9ecff);
  display: flex;
  align-items: center;
  justify-content: center;
}

.cover-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.logo-placeholder {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: #409eff;
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.mc-title {
  min-width: 0;
  flex: 1;
}

.mc-name {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 6px;
}

.mc-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.mc-intro {
  font-size: 13px;
  color: #909399;
  line-height: 1.6;
  margin: 12px 0;
  min-height: 42px;
}

.mc-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: #909399;
  padding: 10px 0;
  border-top: 1px dashed #ebeef5;
  border-bottom: 1px dashed #ebeef5;
}

.mc-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.mc-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.mc-join {
  font-size: 12px;
  color: #c0c4cc;
}

.mc-actions {
  display: flex;
  gap: 8px;
}

.grid-empty {
  grid-column: 1 / -1;
}
</style>

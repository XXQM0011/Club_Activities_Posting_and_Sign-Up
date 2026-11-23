<template>
  <div v-loading="loading" class="page-container">
    <template v-if="notice">
      <el-page-header class="back-bar" @back="$router.back()">
        <template #content><span class="page-title">公告详情</span></template>
      </el-page-header>

      <div class="page-card">
        <h1 class="notice-title">{{ notice.title }}</h1>
        <div class="notice-meta">
          <el-tag :type="notice.type === 1 ? 'primary' : 'success'" size="small" effect="plain">
            {{ notice.typeText || (notice.type === 1 ? '系统公告' : '社团通知') }}
          </el-tag>
          <el-tag v-if="notice.isTop === 1" type="danger" size="small" effect="dark">置顶</el-tag>
          <span v-if="notice.clubName">{{ notice.clubName }}</span>
          <span>发布人：{{ notice.publisherName || '系统' }}</span>
          <span>{{ notice.publishTime || notice.createTime }}</span>
          <span><el-icon><View /></el-icon> {{ notice.viewCount || 0 }} 次阅读</span>
        </div>

        <el-divider />

        <div class="rich-content" v-html="notice.content || '<p>暂无内容</p>'"></div>

        <el-divider />
        <div class="notice-footer">
          <el-button @click="$router.push('/notices')">返回列表</el-button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { View } from '@element-plus/icons-vue'
import { getNotice } from '@/api/notice'

const route = useRoute()
const loading = ref(false)
const notice = ref(null)
const noticeId = computed(() => route.params.id)

async function load() {
  loading.value = true
  try {
    const res = await getNotice(noticeId.value)
    notice.value = res.data
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.back-bar {
  background: #fff;
  padding: 14px 20px;
  border-radius: 8px;
  margin-bottom: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}

.notice-title {
  font-size: 24px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 0 0 16px;
  line-height: 1.4;
}

.notice-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #909399;
}

.notice-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.notice-footer {
  text-align: center;
}
</style>

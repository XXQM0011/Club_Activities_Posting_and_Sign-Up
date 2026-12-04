<template>
  <el-dialog
    v-model="visible"
    :title="`你有 ${list.length} 条新通知`"
    width="520px"
    class="notice-popup"
    align-center
    @closed="handleClosed"
  >
    <div v-loading="loading" class="popup-list">
      <div v-for="n in list" :key="n.id" class="popup-item" @click="handleOpen(n)">
        <div class="item-icon" :style="{ background: categoryStyle(n.category).bg, color: categoryStyle(n.category).color }">
          <el-icon><component :is="categoryStyle(n.category).icon" /></el-icon>
        </div>
        <div class="item-main">
          <div class="item-title ellipsis">{{ n.title }}</div>
          <div class="item-summary ellipsis">{{ stripHtml(n.content) || '暂无摘要' }}</div>
          <div class="item-time">{{ n.createTime }}</div>
        </div>
        <el-icon v-if="resolvable(n)" class="item-arrow"><ArrowRight /></el-icon>
      </div>
      <el-empty v-if="!loading && list.length === 0" description="暂无新通知" :image-size="70" />
    </div>

    <template #footer>
      <el-button @click="handleClose">知道了</el-button>
      <el-button type="primary" @click="goCenter">查看全部</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { latestUnread } from '@/api/notification'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'
import { resolveNoticeLink, categoryStyle } from '@/utils/noticeLink'

const router = useRouter()
const userStore = useUserStore()
const noticeStore = useNoticeStore()

const visible = ref(false)
const loading = ref(false)
const list = ref([])

// sessionStorage key：当天已弹过就不再弹，避免每次刷新都打扰
const POPUP_KEY = 'notice_popup_shown'

function todayKey() {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${POPUP_KEY}_${d.getFullYear()}-${m}-${day}`
}

function stripHtml(html) {
  if (!html) return ''
  return String(html)
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/g, ' ')
    .trim()
}

function resolvable(n) {
  return !!resolveNoticeLink(n.linkType, n.linkId, {
    isAdmin: userStore.isAdmin,
    isLeader: userStore.isLeader,
  })
}

// 拉取最近未读并弹窗；当天已弹过则直接跳过
async function openOnce() {
  if (!userStore.isLogin) return
  // 已经在通知中心里，就没必要再弹一次打扰
  if (router.currentRoute.value.path.startsWith('/notices')) return
  if (sessionStorage.getItem(todayKey())) return

  loading.value = true
  try {
    const res = await latestUnread(5)
    const data = res.data || []
    // 记录当天已弹（无论是否有数据，避免无通知时反复请求）
    sessionStorage.setItem(todayKey(), '1')
    if (!data.length) return
    list.value = data
    visible.value = true
  } catch {
    // 新接口未生效 / 网络异常时静默跳过，不影响首页
  } finally {
    loading.value = false
  }
}

async function handleOpen(n) {
  if (n.isRead === 0) {
    await noticeStore.markRead(n.id, n.category)
  }
  const target = resolveNoticeLink(n.linkType, n.linkId, {
    isAdmin: userStore.isAdmin,
    isLeader: userStore.isLeader,
  })
  visible.value = false
  if (target) router.push(target)
}

function goCenter() {
  visible.value = false
  router.push('/notices/center')
}

function handleClose() {
  visible.value = false
}

function handleClosed() {
  list.value = []
}

defineExpose({ openOnce })
</script>

<style scoped>
.popup-list {
  max-height: 380px;
  overflow-y: auto;
  min-height: 80px;
}

.popup-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 8px;
  border-bottom: 1px solid #f0f2f5;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.popup-item:last-child {
  border-bottom: none;
}

.popup-item:hover {
  background: #f5f9ff;
}

.item-icon {
  width: 36px;
  height: 36px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  flex-shrink: 0;
}

.item-main {
  flex: 1;
  min-width: 0;
}

.item-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 3px;
}

.item-summary {
  font-size: 12px;
  color: #909399;
  margin-bottom: 3px;
}

.item-time {
  font-size: 12px;
  color: #c0c4cc;
}

.item-arrow {
  color: #c0c4cc;
  flex-shrink: 0;
}
</style>

<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">通知中心</h2>
        <p class="page-sub">系统公告、社团与活动的处理提醒都会汇总到这里</p>
      </div>
      <div class="header-actions">
        <span class="unread-tip">
          未读 <b>{{ noticeStore.unread.total }}</b> 条
        </span>
        <el-button :icon="Check" :disabled="noticeStore.unread.total === 0" @click="handleReadAll">
          全部已读
        </el-button>
      </div>
    </div>

    <!-- 分类 tab（带未读数徽标） -->
    <div class="page-card tab-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane name="all">
          <template #label>
            <span class="tab-label">
              全部
              <el-badge v-if="noticeStore.unread.total > 0" :value="noticeStore.unread.total" :max="99" class="tab-badge" />
            </span>
          </template>
        </el-tab-pane>
        <el-tab-pane v-for="c in visibleCategories" :key="c.code" :name="String(c.code)">
          <template #label>
            <span class="tab-label">
              {{ c.text }}
              <el-badge
                v-if="unreadOf(c.code) > 0"
                :value="unreadOf(c.code)"
                :max="99"
                :type="badgeType(c.code)"
                class="tab-badge"
              />
            </span>
          </template>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 工具栏 -->
    <div class="page-card filter-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索通知标题"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-radio-group v-model="query.isRead" @change="handleSearch">
          <el-radio-button :value="0">未读</el-radio-button>
          <el-radio-button :value="''">全部</el-radio-button>
        </el-radio-group>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
        <span class="filter-tip">{{ categoryTip }}</span>
      </div>
    </div>

    <!-- 通知列表（卡片式） -->
    <div v-loading="loading" class="page-card notice-list">
      <div
        v-for="n in list"
        :key="n.id"
        class="notice-item"
        :class="{ unread: n.isRead === 0 }"
        @click="handleOpen(n)"
      >
        <div class="notice-icon" :style="{ background: categoryStyle(n.category).bg, color: categoryStyle(n.category).color }">
          <el-icon><component :is="categoryStyle(n.category).icon" /></el-icon>
        </div>

        <div class="notice-main">
          <div class="notice-title-row">
            <span v-if="n.isRead === 0" class="dot"></span>
            <span class="notice-title ellipsis" :class="{ bold: n.isRead === 0 }">{{ n.title }}</span>
            <el-tag size="small" effect="plain" :color="categoryStyle(n.category).bg" :style="{ color: categoryStyle(n.category).color, borderColor: categoryStyle(n.category).color }">
              {{ n.categoryText || categoryStyle(n.category).text }}
            </el-tag>
          </div>
          <div class="notice-summary ellipsis">{{ stripHtml(n.content) || '暂无摘要' }}</div>
          <div class="notice-meta">
            <span><el-icon><Clock /></el-icon> {{ n.createTime }}</span>
          </div>
        </div>

        <div class="notice-right">
          <el-button
            v-if="n.isRead === 0"
            link
            type="primary"
            size="small"
            @click.stop="handleReadOnly(n)"
          >
            标为已读
          </el-button>
          <span v-else class="read-text">已读</span>
          <el-icon v-if="resolvable(n)" class="notice-arrow"><ArrowRight /></el-icon>
        </div>
      </div>

      <el-empty v-if="!loading && list.length === 0" :description="emptyText" :image-size="90" />
    </div>

    <div v-if="total > 0" class="pagination-wrap">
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
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, Check, Clock, ArrowRight } from '@element-plus/icons-vue'
import { pageNotifications, listNoticeCategories, readAllNotifications } from '@/api/notification'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'
import { resolveNoticeLink, categoryStyle } from '@/utils/noticeLink'

const router = useRouter()
const userStore = useUserStore()
const noticeStore = useNoticeStore()

const loading = ref(false)
const list = ref([])
const total = ref(0)
const activeTab = ref('all')
const categories = ref([])

const query = reactive({
  keyword: '',
  isRead: 0,
  current: 1,
  size: 10,
})

// 兜底分类：接口不可用时仍能渲染 tab（roles 为空表示全体可见）
const FALLBACK_CATEGORIES = [
  { code: 1, text: '校级通知', desc: '管理员发布的系统公告', roles: [] },
  { code: 2, text: '社团通知', desc: '入社申请与审核结果', roles: [] },
  { code: 3, text: '活动通知', desc: '报名审核与签到提醒', roles: [] },
  { code: 4, text: '管理通知', desc: '活动审核相关通知', roles: ['ADMIN', 'LEADER'] },
]

const isAdmin = computed(() => userStore.isAdmin)
const isLeader = computed(() => userStore.isLeader)

// 按当前角色过滤可见分类
const visibleCategories = computed(() =>
  categories.value.filter((c) => {
    const roles = c.roles || []
    if (!roles.length) return true
    return roles.some((r) => userStore.roles.includes(r))
  }),
)

// 当前 tab 的说明文案
const categoryTip = computed(() => {
  if (activeTab.value === 'all') return '展示全部通知'
  const c = categories.value.find((x) => String(x.code) === activeTab.value)
  return c?.desc || c?.text || ''
})

// 空态文案：区分「全部」与具体分类
const emptyText = computed(() => {
  if (query.keyword) return `没有搜索到包含「${query.keyword}」的通知`
  if (query.isRead === 0) {
    return activeTab.value === 'all' ? '太棒了，暂时没有未读通知' : '该分类暂无未读通知'
  }
  if (activeTab.value === 'all') return '还没有收到任何通知'
  const c = categories.value.find((x) => String(x.code) === activeTab.value)
  return `暂无${c?.text || '该分类'}通知`
})

// 分类 code → 未读数
function unreadOf(code) {
  if (code === 1) return noticeStore.unread.school
  if (code === 2) return noticeStore.unread.club
  if (code === 3) return noticeStore.unread.activity
  if (code === 4) return noticeStore.unread.manage
  return 0
}

function badgeType(code) {
  return { 1: 'primary', 2: 'success', 3: 'warning', 4: 'danger' }[code] || 'danger'
}

// 去掉富文本标签，作为摘要展示
function stripHtml(html) {
  if (!html) return ''
  return String(html)
    .replace(/<[^>]+>/g, '')
    .replace(/&nbsp;/g, ' ')
    .trim()
}

// 该条通知是否有可跳转目标
function resolvable(n) {
  return !!resolveNoticeLink(n.linkType, n.linkId, { isAdmin: isAdmin.value, isLeader: isLeader.value })
}

async function loadCategories() {
  try {
    const res = await listNoticeCategories()
    const data = res.data || []
    categories.value = data.length ? data : FALLBACK_CATEGORIES
  } catch {
    // 新接口未生效时用兜底分类，保证页面可用
    categories.value = FALLBACK_CATEGORIES
  }
}

async function loadData() {
  loading.value = true
  try {
    const params = {
      keyword: query.keyword || undefined,
      current: query.current,
      size: query.size,
    }
    if (activeTab.value !== 'all') params.category = Number(activeTab.value)
    if (query.isRead === 0 || query.isRead === 1) params.isRead = query.isRead

    const res = await pageNotifications(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    list.value = []
    total.value = 0
  } finally {
    loading.value = false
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

// 点击一条：先标已读，再按 linkType 跳转
async function handleOpen(n) {
  if (n.isRead === 0) {
    await noticeStore.markRead(n.id, n.category)
    n.isRead = 1
  }
  const target = resolveNoticeLink(n.linkType, n.linkId, {
    isAdmin: isAdmin.value,
    isLeader: isLeader.value,
  })
  if (!target) return
  router.push(target)
}

// 仅标已读，不跳转
async function handleReadOnly(n) {
  const ok = await noticeStore.markRead(n.id, n.category)
  if (ok) {
    n.isRead = 1
    ElMessage.success('已标为已读')
  }
}

// 全部已读（当前分类，无分类即全部）
async function handleReadAll() {
  try {
    const count = await readAllNotifications(activeTab.value === 'all' ? null : Number(activeTab.value))
    ElMessage.success(count ? `已将 ${count} 条通知标为已读` : '没有需要处理的未读通知')
    list.value.forEach((n) => {
      if (n.isRead === 0) n.isRead = 1
    })
    await loadData()
  } catch {
    // 接口异常提示已由拦截器统一处理
  }
}

onMounted(() => {
  loadCategories()
  loadData()
  noticeStore.refresh()
})
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 14px;
}

.unread-tip {
  font-size: 13px;
  color: #909399;
}

.unread-tip b {
  color: #f56c6c;
  font-size: 15px;
}

.tab-card {
  padding: 8px 20px 0;
  margin-bottom: 16px;
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.tab-badge {
  transform: translateY(-6px);
}

.tab-badge :deep(.el-badge__content) {
  transform: scale(0.82);
}

.filter-card {
  padding: 16px 20px;
  margin-bottom: 16px;
  border-radius: 10px;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.filter-tip {
  margin-left: auto;
  font-size: 12px;
  color: #a8abb2;
}

.notice-list {
  padding: 8px 20px;
  min-height: 240px;
  border-radius: 10px;
}

.notice-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 12px;
  border-bottom: 1px solid #f0f2f5;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item:hover {
  background: #f5f9ff;
}

.notice-item.unread {
  background: #fbfdff;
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

.notice-main {
  flex: 1;
  min-width: 0;
}

.notice-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #f56c6c;
  flex-shrink: 0;
}

.notice-title {
  font-size: 15px;
  color: #1f2d3d;
  max-width: 520px;
}

.notice-title.bold {
  font-weight: 600;
}

.notice-summary {
  font-size: 13px;
  color: #909399;
  margin-bottom: 6px;
  max-width: 720px;
}

.notice-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: #a8abb2;
}

.notice-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.notice-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.read-text {
  font-size: 12px;
  color: #c0c4cc;
}

.notice-arrow {
  color: #c0c4cc;
}
</style>

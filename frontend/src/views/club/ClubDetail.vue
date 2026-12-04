<template>
  <div v-loading="loading" class="page-container">
    <template v-if="club">
      <el-page-header class="back-bar" @back="$router.back()">
        <template #content><span class="page-title">社团详情</span></template>
      </el-page-header>

      <div class="page-card club-header">
        <div class="club-logo">
          <img v-if="club.logo" :src="club.logo" class="cover-img" :alt="club.name" />
          <div v-else class="logo-placeholder">{{ (club.name || '社').slice(0, 1) }}</div>
        </div>
        <div class="club-main">
          <h1 class="club-name">{{ club.name }}</h1>
          <div class="club-tags">
            <el-tag effect="plain">{{ club.categoryName || '未分类' }}</el-tag>
            <el-tag type="success" effect="plain" v-if="club.status === 1">正常运营</el-tag>
            <el-tag type="info" effect="plain" v-else>已停用</el-tag>
          </div>
          <div class="club-stats">
            <div class="stat"><b>{{ club.memberCount || 0 }}</b><span>成员</span></div>
            <div class="stat"><b>{{ club.activityCount || 0 }}</b><span>活动</span></div>
            <div class="stat"><b>{{ club.presidentName || '-' }}</b><span>负责人</span></div>
          </div>
        </div>
        <div class="club-actions">
          <template v-if="!isMember">
            <!-- 无申请记录 → 申请加入 -->
            <el-button v-if="myApplyStatus === null" type="primary" :loading="joinLoading" @click="openApply">
              申请加入
            </el-button>
            <!-- 待审核 → 禁用 -->
            <el-tooltip v-else-if="myApplyStatus === 0" content="已提交申请，等待负责人审核" placement="bottom">
              <el-button type="info" plain disabled>审核中</el-button>
            </el-tooltip>
            <!-- 已拒绝 → 允许重新申请 -->
            <template v-else-if="myApplyStatus === 2">
              <el-button type="primary" plain :loading="joinLoading" @click="openApply">重新申请</el-button>
              <div v-if="myApply?.auditRemark" class="reject-tip">上次拒绝原因：{{ myApply.auditRemark }}</div>
            </template>
          </template>
          <el-button v-else :loading="joinLoading" @click="handleQuit">退出社团</el-button>
        </div>
      </div>

      <!-- 申请加入弹窗：可填写申请理由（非必填） -->
      <el-dialog v-model="applyVisible" title="申请加入社团" width="460px" destroy-on-close>
        <el-form label-width="80px">
          <el-form-item label="申请社团">
            <span class="apply-club-name">{{ club?.name }}</span>
          </el-form-item>
          <el-form-item label="申请理由">
            <el-input
              v-model="applyRemark"
              type="textarea"
              :rows="4"
              maxlength="200"
              show-word-limit
              placeholder="简单介绍一下自己与加入意愿（选填）"
            />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="applyVisible = false">取消</el-button>
          <el-button type="primary" :loading="joinLoading" @click="handleApply">提交申请</el-button>
        </template>
      </el-dialog>

      <el-row :gutter="16">
        <el-col :xs="24" :md="16">
          <div class="page-card">
            <el-tabs v-model="activeTab">
              <el-tab-pane label="社团简介" name="intro">
                <p class="intro-text">{{ club.intro || '这个社团还没有填写简介' }}</p>
              </el-tab-pane>
              <el-tab-pane :label="`社团活动 (${activityTotal})`" name="activities">
                <div v-loading="activityLoading" class="activity-list">
                  <div
                    v-for="a in activities"
                    :key="a.id"
                    class="activity-row"
                    @click="$router.push(`/activities/${a.id}`)"
                  >
                    <div class="row-cover">
                      <img v-if="a.cover" :src="a.cover" class="cover-img" :alt="a.title" />
                      <div v-else class="cover-placeholder">{{ (a.title || '活').slice(0, 1) }}</div>
                    </div>
                    <div class="row-main">
                      <div class="row-title ellipsis">{{ a.title }}</div>
                      <div class="row-meta">
                        <span><el-icon><Clock /></el-icon> {{ a.startTime }}</span>
                        <span><el-icon><Location /></el-icon> {{ a.location || '待定' }}</span>
                      </div>
                    </div>
                    <StatusTag :value="a.status" kind="activity" />
                  </div>
                  <el-empty v-if="!activityLoading && activities.length === 0" description="该社团暂无活动" :image-size="70" />
                  <div class="pagination-wrap" v-if="activityTotal > activities.length">
                    <el-button link type="primary" @click="loadMoreActivities">加载更多</el-button>
                  </div>
                </div>
              </el-tab-pane>
            </el-tabs>
          </div>
        </el-col>

        <el-col :xs="24" :md="8">
          <div class="page-card">
            <h3 class="side-title">社团成员</h3>
            <div v-loading="memberLoading" class="member-list">
              <div v-for="m in members" :key="m.id" class="member-item">
                <el-avatar :size="34" :src="m.avatar || ''">{{ (m.realName || '?').slice(0, 1) }}</el-avatar>
                <div class="member-info">
                  <div class="member-name ellipsis">{{ m.realName || m.username }}</div>
                  <div class="member-sub ellipsis">{{ m.college || '' }} {{ m.className || '' }}</div>
                </div>
                <el-tag v-if="m.role === 2" type="warning" size="small">负责人</el-tag>
              </div>
              <el-empty v-if="!memberLoading && members.length === 0" description="暂无成员" :image-size="60" />
            </div>
          </div>
        </el-col>
      </el-row>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, Location } from '@element-plus/icons-vue'
import { getClub, listClubMembers, joinClub, quitClub, myClubApply } from '@/api/club'
import { pageActivities } from '@/api/activity'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'
import StatusTag from '@/components/StatusTag.vue'

const route = useRoute()
const userStore = useUserStore()
const noticeStore = useNoticeStore()

const loading = ref(false)
const club = ref(null)
const activeTab = ref('intro')
const joinLoading = ref(false)

// 入社申请相关：myApply 为最近一条申请，myApplyStatus 为约定状态（null/0/1/2）
const myApply = ref(null)
const myApplyStatus = ref(null)
const applyVisible = ref(false)
const applyRemark = ref('')

const members = ref([])
const memberLoading = ref(false)

const activities = ref([])
const activityTotal = ref(0)
const activityCurrent = ref(1)
const activityLoading = ref(false)

const clubId = computed(() => route.params.id)

const isMember = computed(() => {
  const uid = userStore.userInfo?.userId
  if (!uid) return false
  // 后端详情 VO 已确认通过（myApplyStatus=1）也视为成员
  if (myApplyStatus.value === 1) return true
  return members.value.some((m) => m.userId === uid)
})

async function loadClub() {
  loading.value = true
  try {
    const res = await getClub(clubId.value)
    club.value = res.data
    // 详情 VO 中的 myApplyStatus 优先（后端补充字段）
    if (res.data && res.data.myApplyStatus !== undefined && res.data.myApplyStatus !== null) {
      myApplyStatus.value = Number(res.data.myApplyStatus)
    }
  } finally {
    loading.value = false
  }
  // 已登录学生才需要查询自己的申请状态
  if (userStore.isLogin) loadMyApply()
}

// 查询当前用户对该社团的最近一条申请，用于决定按钮文案
async function loadMyApply() {
  try {
    const res = await myClubApply(clubId.value)
    myApply.value = res.data || null
    if (res.data) myApplyStatus.value = Number(res.data.status)
    else if (club.value && club.value.myApplyStatus === null) myApplyStatus.value = null
  } catch {
    // 新接口未生效时保留详情 VO 的 myApplyStatus
  }
}

async function loadMembers() {
  memberLoading.value = true
  try {
    const res = await listClubMembers(clubId.value)
    members.value = res.data || []
  } finally {
    memberLoading.value = false
  }
}

async function loadActivities(reset = true) {
  if (reset) activityCurrent.value = 1
  activityLoading.value = true
  try {
    const res = await pageActivities({
      clubId: clubId.value,
      current: activityCurrent.value,
      size: 6,
    })
    const records = res.data?.records || []
    activities.value = reset ? records : [...activities.value, ...records]
    activityTotal.value = res.data?.total || 0
  } finally {
    activityLoading.value = false
  }
}

function loadMoreActivities() {
  activityCurrent.value += 1
  loadActivities(false)
}

// 打开申请弹窗（申请理由可选）
function openApply() {
  applyRemark.value = ''
  applyVisible.value = true
}

// 提交入社申请
async function handleApply() {
  joinLoading.value = true
  try {
    await joinClub(clubId.value, { applyRemark: applyRemark.value.trim() || null })
    ElMessage.success('申请已提交，等待社团负责人审核')
    applyVisible.value = false
    // 提交后按钮立即变为「审核中」
    myApplyStatus.value = 0
    if (myApply.value) myApply.value.status = 0
    else myApply.value = { status: 0, auditRemark: null }
    // 通知中心可能有新消息，刷新未读数
    noticeStore.refresh()
  } finally {
    joinLoading.value = false
  }
}

async function handleQuit() {
  await ElMessageBox.confirm('确定要退出该社团吗？', '提示', { type: 'warning' })
  joinLoading.value = true
  try {
    await quitClub(clubId.value)
    ElMessage.success('已退出社团')
    // 退出后回到「申请加入」状态
    myApplyStatus.value = null
    myApply.value = null
    await loadMembers()
    await loadClub()
  } finally {
    joinLoading.value = false
  }
}

onMounted(() => {
  loadClub()
  loadMembers()
  loadActivities()
})
</script>

<style scoped>
.back-bar {
  background: #fff;
  padding: 14px 20px;
  border-radius: 8px;
  margin-bottom: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}

.club-header {
  display: flex;
  gap: 20px;
  align-items: center;
  margin-bottom: 16px;
}

.club-logo {
  width: 96px;
  height: 96px;
  border-radius: 14px;
  overflow: hidden;
  flex-shrink: 0;
  background: linear-gradient(135deg, #ecf5ff, #d9ecff);
  display: flex;
  align-items: center;
  justify-content: center;
}

.logo-placeholder {
  width: 96px;
  height: 96px;
  background: #409eff;
  color: #fff;
  font-size: 38px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.club-main {
  flex: 1;
  min-width: 0;
}

.club-name {
  font-size: 22px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 0 0 10px;
}

.club-tags {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.club-stats {
  display: flex;
  gap: 36px;
}

.stat {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.stat b {
  font-size: 18px;
  color: #409eff;
}

.stat span {
  font-size: 12px;
  color: #909399;
}

/* 入社申请相关 */
.club-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.reject-tip {
  font-size: 12px;
  color: #f56c6c;
  max-width: 220px;
  text-align: right;
  line-height: 1.5;
}

.apply-club-name {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.intro-text {
  font-size: 14px;
  line-height: 1.9;
  color: #606266;
  margin: 0;
  white-space: pre-wrap;
}

.activity-list {
  min-height: 120px;
}

.activity-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.2s;
}

.activity-row:hover {
  background: #f5f9ff;
}

.row-cover {
  width: 76px;
  height: 56px;
  border-radius: 6px;
  overflow: hidden;
  flex-shrink: 0;
}

.row-main {
  flex: 1;
  min-width: 0;
}

.row-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 6px;
}

.row-meta {
  display: flex;
  gap: 16px;
  font-size: 12px;
  color: #909399;
}

.row-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.side-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 14px;
}

.member-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 520px;
  overflow-y: auto;
}

.member-item {
  display: flex;
  align-items: center;
  gap: 10px;
}

.member-info {
  flex: 1;
  min-width: 0;
}

.member-name {
  font-size: 13px;
  font-weight: 500;
  color: #303133;
}

.member-sub {
  font-size: 12px;
  color: #c0c4cc;
}
</style>

<template>
  <div class="page-container">
    <el-page-header class="back-bar" @back="$router.push('/leader/activities')">
      <template #content><span class="page-title">报名名单</span></template>
    </el-page-header>

    <div class="page-card head-card">
      <div class="head-main">
        <h3 class="head-title">{{ activity?.title || '活动' }}</h3>
        <div class="head-meta">
          <span><el-icon><Clock /></el-icon> {{ activity?.startTime }}</span>
          <span><el-icon><Location /></el-icon> {{ activity?.location || '待定' }}</span>
          <StatusTag v-if="activity" :value="activity.status" kind="activity" />
        </div>
      </div>
      <div class="head-stats">
        <div class="stat"><b>{{ summary.total }}</b><span>报名总数</span></div>
        <div class="stat"><b class="ok">{{ summary.approved }}</b><span>已通过</span></div>
        <div class="stat"><b class="warn">{{ summary.pending }}</b><span>待审核</span></div>
        <div class="stat"><b class="info">{{ summary.waitlist }}</b><span>候补中</span></div>
        <div class="stat"><b class="checked">{{ summary.checkedIn }}</b><span>已签到</span></div>
      </div>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <el-radio-group v-model="query.status" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button :value="0">待审核</el-radio-button>
          <el-radio-button :value="1">已通过</el-radio-button>
          <el-radio-button :value="3">候补中</el-radio-button>
          <el-radio-button :value="2">已取消</el-radio-button>
          <el-radio-button :value="4">已拒绝</el-radio-button>
        </el-radio-group>
        <el-input
          v-model="query.keyword"
          placeholder="搜索姓名/学号/账号"
          clearable
          style="width: 220px; margin-left: auto"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button :icon="Search" @click="handleSearch">搜索</el-button>
        <el-button type="success" :icon="Download" :loading="exporting" @click="handleExport">导出 Excel</el-button>
      </div>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="list" stripe style="width: 100%">
        <el-table-column type="index" label="#" width="55" align="center" />
        <el-table-column label="姓名" width="110">
          <template #default="{ row }">
            <span class="name-cell">{{ row.realName || row.username }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="studentNo" label="学号" width="140" />
        <el-table-column prop="username" label="账号" width="120" />
        <el-table-column label="学院/班级" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ [row.college, row.major, row.className].filter(Boolean).join(' / ') || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="报名状态" width="110" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status" kind="signup" />
            <div v-if="row.status === 3" class="waitlist-no">第 {{ row.waitlistNo }} 位</div>
          </template>
        </el-table-column>
        <el-table-column label="签到" width="100" align="center">
          <template #default="{ row }">
            <StatusTag v-if="row.checkinStatus !== null && row.checkinStatus !== undefined" :value="row.checkinStatus" kind="checkin" size="small" />
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="signupTime" label="报名时间" width="165" align="center" />
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 0"
              link
              type="success"
              size="small"
              @click="handleAudit(row, 1)"
            >
              通过
            </el-button>
            <el-button
              v-if="row.status === 0"
              link
              type="danger"
              size="small"
              @click="handleAudit(row, 2)"
            >
              拒绝
            </el-button>
            <el-button
              v-if="row.status === 1 && row.checkinStatus !== 1"
              link
              type="warning"
              size="small"
              @click="handleManualCheckin(row)"
            >
              补签
            </el-button>
            <el-button
              v-if="row.status === 0 || row.status === 1 || row.status === 3"
              link
              type="danger"
              size="small"
              @click="handleRemove(row)"
            >
              移除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :page-sizes="[10, 20, 50, 100]"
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
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Download, Clock, Location } from '@element-plus/icons-vue'
import { getActivity } from '@/api/activity'
import { activitySignups, auditSignup, removeSignup, exportSignups } from '@/api/signup'
import { manualCheckin } from '@/api/checkin'
import { downloadBlob, parseFilename } from '@/utils'
import StatusTag from '@/components/StatusTag.vue'

const route = useRoute()
const loading = ref(false)
const exporting = ref(false)
const list = ref([])
const total = ref(0)
const activity = ref(null)
const allSignups = ref([])

const activityId = computed(() => route.params.id)

const query = reactive({
  keyword: '',
  status: null,
  current: 1,
  size: 20,
})

const summary = computed(() => {
  const arr = allSignups.value
  return {
    total: arr.filter((s) => s.status !== 2).length,
    approved: arr.filter((s) => s.status === 1).length,
    pending: arr.filter((s) => s.status === 0).length,
    waitlist: arr.filter((s) => s.status === 3).length,
    checkedIn: arr.filter((s) => s.checkinStatus === 1).length,
  }
})

async function loadActivity() {
  const res = await getActivity(activityId.value)
  activity.value = res.data
}

async function loadAllSignups() {
  try {
    const res = await activitySignups(activityId.value, { current: 1, size: 500 })
    allSignups.value = res.data?.records || []
  } catch (e) {
    allSignups.value = []
  }
}

async function loadData() {
  loading.value = true
  try {
    const res = await activitySignups(activityId.value, query)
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

async function handleAudit(row, result) {
  const isPass = result === 1
  if (!isPass) {
    const { value } = await ElMessageBox.prompt('请输入拒绝原因', '拒绝报名', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPlaceholder: '如：名额已满，建议参加下次活动',
    }).catch(() => ({ value: null }))
    if (value === null) return
    await auditSignup(row.id, { result: 2, remark: value })
    ElMessage.success('已拒绝该报名')
  } else {
    await auditSignup(row.id, { result: 1 })
    ElMessage.success('已通过该报名')
  }
  await loadData()
  await loadAllSignups()
}

async function handleManualCheckin(row) {
  const { value } = await ElMessageBox.prompt(`为「${row.realName || row.username}」补签，请填写补签原因`, '人工补签', {
    confirmButtonText: '确认补签',
    cancelButtonText: '取消',
    inputValue: '现场已核验，负责人手动补签',
  }).catch(() => ({ value: null }))
  if (value === null) return
  await manualCheckin(row.id, value)
  ElMessage.success('补签成功')
  await loadData()
  await loadAllSignups()
}

async function handleRemove(row) {
  await ElMessageBox.confirm(`确定移除「${row.realName || row.username}」的报名吗？`, '提示', { type: 'warning' })
  await removeSignup(row.id)
  ElMessage.success('已移除')
  await loadData()
  await loadAllSignups()
}

async function handleExport() {
  exporting.value = true
  try {
    const res = await exportSignups(activityId.value)
    downloadBlob(res.data, parseFilename(res.headers) || `报名名单_${activityId.value}.xlsx`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error('导出失败')
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  loadActivity()
  loadAllSignups()
  loadData()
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

.head-card {
  display: flex;
  align-items: center;
  gap: 24px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.head-main {
  flex: 1;
  min-width: 260px;
}

.head-title {
  font-size: 18px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 0 0 10px;
}

.head-meta {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 13px;
  color: #909399;
  flex-wrap: wrap;
}

.head-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.head-stats {
  display: flex;
  gap: 26px;
}

.stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}

.stat b {
  font-size: 20px;
  color: #409eff;
}

.stat b.ok {
  color: #67c23a;
}

.stat b.warn {
  color: #e6a23c;
}

.stat b.info {
  color: #909399;
}

.stat b.checked {
  color: #409eff;
}

.stat span {
  font-size: 12px;
  color: #909399;
  white-space: nowrap;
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

.name-cell {
  font-weight: 500;
  color: #303133;
}

.waitlist-no {
  font-size: 12px;
  color: #e6a23c;
  margin-top: 3px;
}
</style>

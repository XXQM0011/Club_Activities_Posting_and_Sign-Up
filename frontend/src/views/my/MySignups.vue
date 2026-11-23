<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">我的报名</h2>
        <p class="page-sub">查看报名状态、候补进度与活动记录</p>
      </div>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <span class="filter-label">报名状态</span>
        <el-radio-group v-model="query.status" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button :value="0">待审核</el-radio-button>
          <el-radio-button :value="1">已通过</el-radio-button>
          <el-radio-button :value="3">候补中</el-radio-button>
          <el-radio-button :value="2">已取消</el-radio-button>
          <el-radio-button :value="4">已拒绝</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <div v-loading="loading" class="signup-list">
      <div v-for="s in list" :key="s.id" class="page-card signup-item">
        <div class="item-cover" @click="$router.push(`/activities/${s.activityId}`)">
          <img v-if="s.activityCover" :src="s.activityCover" class="cover-img" :alt="s.activityTitle" />
          <div v-else class="cover-placeholder">{{ (s.activityTitle || '活').slice(0, 1) }}</div>
        </div>
        <div class="item-main">
          <div class="item-title-row">
            <span class="item-title" @click="$router.push(`/activities/${s.activityId}`)">
              {{ s.activityTitle }}
            </span>
            <StatusTag :value="s.status" kind="signup" />
            <el-tag v-if="s.status === 3 && s.waitlistNo > 0" type="warning" size="small" effect="plain">
              候补第 {{ s.waitlistNo }} 位
            </el-tag>
          </div>
          <div class="item-meta">
            <span><el-icon><Clock /></el-icon> {{ s.activityStartTime }} ~ {{ s.activityEndTime }}</span>
            <span><el-icon><Location /></el-icon> {{ s.activityLocation || '待定' }}</span>
          </div>
          <div class="item-meta">
            <span>报名时间：{{ s.signupTime }}</span>
            <span v-if="s.checkinStatus !== null && s.checkinStatus !== undefined">
              签到状态：<StatusTag :value="s.checkinStatus" kind="checkin" size="small" />
            </span>
            <span v-if="s.checkinTime">签到时间：{{ s.checkinTime }}</span>
            <span v-if="s.auditTime">审核时间：{{ s.auditTime }}</span>
          </div>
          <div v-if="checkinHint(s)" class="item-checkin-hint">
            <el-tag :type="checkinHint(s).type" size="small" effect="plain">
              {{ checkinHint(s).text }}
            </el-tag>
          </div>
          <div v-if="s.remark" class="item-remark">备注：{{ s.remark }}</div>
        </div>
        <div class="item-actions">
          <el-button
            v-if="s.canCheckin"
            type="success"
            size="small"
            @click="$router.push(`/activities/${s.activityId}`)"
          >
            {{ checkinButtonText(s) }}
          </el-button>
          <el-button
            v-if="s.canComment"
            type="primary"
            size="small"
            @click="$router.push(`/activities/${s.activityId}`)"
          >
            去评价
          </el-button>
          <el-button
            v-if="s.canCancel"
            size="small"
            :loading="cancelingId === s.id"
            @click="handleCancel(s)"
          >
            取消报名
          </el-button>
          <el-button link type="primary" size="small" @click="$router.push(`/activities/${s.activityId}`)">
            查看详情
          </el-button>
        </div>
      </div>

      <el-empty v-if="!loading && list.length === 0" description="您还没有报名任何活动" class="page-card">
        <el-button type="primary" @click="$router.push('/activities')">去看看活动</el-button>
      </el-empty>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, Location } from '@element-plus/icons-vue'
import { mySignups, cancelSignup } from '@/api/signup'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const cancelingId = ref(null)

const query = reactive({
  status: null,
  current: 1,
  size: 10,
})

async function loadData() {
  loading.value = true
  try {
    const res = await mySignups(query)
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

/** 签到按钮文案（按签到方式区分） */
function checkinButtonText(s) {
  if (Number(s.checkinMode) === 2) return '输入签到码'
  if (Number(s.checkinMode) === 3) return '扫码签到'
  return '立即签到'
}

/** 未签到时的签到状态提示 */
function checkinHint(s) {
  if (s.checkinStatus === 1) return null
  if (s.status !== 1) return null
  if (!s.checkinMode) return { text: '负责人尚未发起签到', type: 'info' }
  if (s.checkinWindowStatus === '未开始') return { text: '签到尚未开始', type: 'warning' }
  if (s.checkinWindowStatus === '已结束') return { text: '签到已结束，如需补签请联系负责人', type: 'danger' }
  if (s.checkinWindowStatus === '进行中') {
    const t = { 1: '无条件签到进行中', 2: '签到码签到进行中', 3: '二维码签到进行中' }
    return { text: t[Number(s.checkinMode)] || '签到进行中', type: 'success' }
  }
  return null
}

async function handleCancel(s) {
  await ElMessageBox.confirm('确定要取消报名吗？取消后名额将释放给候补同学。', '提示', {
    type: 'warning',
    confirmButtonText: '确定取消',
    cancelButtonText: '再想想',
  })
  cancelingId.value = s.id
  try {
    await cancelSignup(s.id)
    ElMessage.success('已取消报名')
    await loadData()
  } finally {
    cancelingId.value = null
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
}

.filter-label {
  font-size: 14px;
  color: #606266;
}

.signup-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 160px;
}

.signup-item {
  display: flex;
  gap: 16px;
  align-items: center;
}

.item-cover {
  width: 130px;
  height: 88px;
  border-radius: 8px;
  overflow: hidden;
  flex-shrink: 0;
  cursor: pointer;
}

.item-main {
  flex: 1;
  min-width: 0;
}

.item-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.item-title {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d3d;
  cursor: pointer;
}

.item-title:hover {
  color: #409eff;
}

.item-meta {
  display: flex;
  gap: 20px;
  font-size: 13px;
  color: #909399;
  margin-bottom: 6px;
  flex-wrap: wrap;
}

.item-meta span {
  display: flex;
  align-items: center;
  gap: 4px;
}

.item-checkin-hint {
  margin-top: 4px;
}

.item-remark {
  font-size: 12px;
  color: #e6a23c;
  background: #fdf6ec;
  padding: 4px 10px;
  border-radius: 4px;
  display: inline-block;
}

.item-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-end;
  flex-shrink: 0;
}

.item-actions .el-button {
  margin-left: 0 !important;
}
</style>

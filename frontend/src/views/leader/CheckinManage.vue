<template>
  <div class="page-container">
    <el-page-header class="back-bar" @back="$router.push('/leader/checkin')">
      <template #content><span class="page-title">发起签到</span></template>
    </el-page-header>

    <el-row :gutter="16">
      <el-col :xs="24" :md="10">
        <!-- 签到会话设置 -->
        <div v-loading="codeLoading" class="page-card session-card">
          <div class="card-head">
            <h3 class="card-title">签到设置</h3>
            <el-tag v-if="session" :type="windowTagType" size="small" effect="plain">
              {{ session.windowStatus || '未发起' }}
            </el-tag>
          </div>
          <p class="card-sub">{{ activity?.title || session?.title || '' }}</p>

          <el-form label-width="92px" label-position="left" class="session-form">
            <el-form-item label="签到方式">
              <el-select v-model="form.mode" placeholder="请选择签到方式" style="width: 100%">
                <el-option
                  v-for="(item, key) in CHECKIN_MODE"
                  :key="key"
                  :label="item.text"
                  :value="Number(key)"
                >
                  <span class="opt-text">{{ item.text }}</span>
                  <span class="opt-desc">{{ item.desc }}</span>
                </el-option>
              </el-select>
            </el-form-item>

            <el-form-item v-if="form.mode === 2" label="签到码">
              <el-input
                v-model="form.code"
                maxlength="64"
                placeholder="留空则由系统自动生成"
                clearable
              />
            </el-form-item>

            <el-form-item label="持续时长">
              <div class="duration-row">
                <el-input-number
                  v-model="form.durationMinutes"
                  :min="1"
                  :max="10080"
                  :step="5"
                  controls-position="right"
                  style="width: 140px"
                />
                <span class="unit">分钟</span>
                <span class="tip">签到将在 {{ durationPreview }} 自动结束</span>
              </div>
            </el-form-item>
          </el-form>

          <div class="mode-tip">
            <el-icon><InfoFilled /></el-icon>
            <span>{{ currentModeDesc }}</span>
          </div>

          <div class="session-actions">
            <el-button type="primary" :loading="starting" @click="handleStart">
              {{ session?.active ? '重新发起签到' : '发起签到' }}
            </el-button>
            <el-button
              v-if="session?.active && session?.inWindow"
              type="danger"
              plain
              :loading="stopping"
              @click="handleStop"
            >
              结束签到
            </el-button>
          </div>
        </div>

        <!-- 当前签到凭证 -->
        <div v-if="session?.active" v-loading="codeLoading" class="page-card credential-card">
          <h3 class="card-title">当前签到凭证</h3>

          <template v-if="session.checkinMode === 3">
            <div class="qr-wrap">
              <img v-if="session.qrBase64" :src="session.qrBase64" class="qr-img" alt="签到二维码" />
              <el-empty v-else description="暂无二维码" :image-size="70" />
            </div>
            <p class="qr-hint">学生用小程序扫描上方二维码即可完成签到</p>
          </template>

          <template v-else-if="session.checkinMode === 2">
            <div class="code-text">
              <span class="code-label">签到码</span>
              <span class="code-value">{{ session.code || '-' }}</span>
              <el-button v-if="session.code" link type="primary" size="small" @click="copyCode">
                复制
              </el-button>
            </div>
            <p class="qr-hint">把签到码告诉学生，学生在 Web 端或小程序输入后完成签到</p>
          </template>

          <template v-else>
            <div class="free-box">
              <el-icon class="free-icon"><CircleCheckFilled /></el-icon>
              <div>
                <p class="free-title">无条件签到</p>
                <p class="free-desc">学生进入活动详情页点击「立即签到」即可完成，无需任何凭证。</p>
              </div>
            </div>
          </template>

          <el-alert type="info" :closable="false" show-icon class="mt-12">
            <template #title>
              签到有效时间：{{ session.openTime || '-' }} ~ {{ session.closeTime || '-' }}
            </template>
            共 <b>{{ session.shouldCheckinCount ?? 0 }}</b> 人报名通过，已签到
            <b>{{ session.checkedInCount ?? 0 }}</b> 人。
          </el-alert>

          <div class="qr-stats">
            <div class="qs"><b>{{ session.checkedInCount ?? 0 }}</b><span>已签到</span></div>
            <div class="qs"><b>{{ session.shouldCheckinCount ?? 0 }}</b><span>应签到</span></div>
            <div class="qs"><b>{{ checkinRate }}%</b><span>签到率</span></div>
          </div>

          <el-button class="full-btn" :loading="codeLoading" @click="loadSession">刷新状态</el-button>
        </div>
      </el-col>

      <el-col :xs="24" :md="14">
        <div class="page-card">
          <el-tabs v-model="activeTab">
            <el-tab-pane label="签到记录" name="checked">
              <el-table v-loading="loading" :data="checkins" stripe style="width: 100%">
                <el-table-column type="index" label="#" width="55" align="center" />
                <el-table-column prop="realName" label="姓名" width="100" />
                <el-table-column prop="studentNo" label="学号" width="130" />
                <el-table-column prop="checkinTime" label="签到时间" width="170" align="center" />
                <el-table-column label="方式" width="110" align="center">
                  <template #default="{ row }">
                    <el-tag :type="typeTag(row.checkinType)" size="small" effect="plain">
                      {{ CHECKIN_TYPE[row.checkinType] || '未知' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag :type="row.status === 1 ? 'success' : 'warning'" size="small">
                      {{ row.status === 1 ? '正常' : '异常' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.remark || '-' }}</template>
                </el-table-column>
              </el-table>
              <div class="pagination-wrap">
                <el-pagination
                  v-model:current-page="query.current"
                  v-model:page-size="query.size"
                  :page-sizes="[10, 20, 50]"
                  :total="total"
                  layout="total, sizes, prev, pager, next"
                  background
                  small
                  @size-change="loadCheckins"
                  @current-change="loadCheckins"
                />
              </div>
            </el-tab-pane>

            <el-tab-pane :label="`未签到 (${unchecked.length})`" name="unchecked">
              <el-table v-loading="uncheckedLoading" :data="unchecked" stripe style="width: 100%">
                <el-table-column type="index" label="#" width="55" align="center" />
                <el-table-column prop="realName" label="姓名" width="110" />
                <el-table-column prop="studentNo" label="学号" width="140" />
                <el-table-column prop="phone" label="手机号" width="130">
                  <template #default="{ row }">{{ row.phone || '-' }}</template>
                </el-table-column>
                <el-table-column label="操作" width="110" align="center">
                  <template #default="{ row }">
                    <el-button link type="warning" size="small" @click="handleManual(row)">补签</el-button>
                  </template>
                </el-table-column>
              </el-table>
              <el-empty v-if="!uncheckedLoading && unchecked.length === 0" description="全部已签到" :image-size="70" />
            </el-tab-pane>
          </el-tabs>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled, CircleCheckFilled } from '@element-plus/icons-vue'
import { getActivity } from '@/api/activity'
import {
  getCheckinCode,
  startCheckin,
  stopCheckin,
  activityCheckins,
  uncheckedList,
  manualCheckin,
} from '@/api/checkin'
import { CHECKIN_MODE, CHECKIN_TYPE } from '@/utils/dict'

const route = useRoute()

const activityId = computed(() => route.params.id)
const activity = ref(null)
const session = ref(null)
const codeLoading = ref(false)
const starting = ref(false)
const stopping = ref(false)
const activeTab = ref('checked')

const form = reactive({ mode: 1, durationMinutes: 30, code: '' })

const checkins = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ current: 1, size: 10 })

const unchecked = ref([])
const uncheckedLoading = ref(false)

const checkinRate = computed(() => {
  const should = Number(session.value?.shouldCheckinCount) || 0
  const checked = Number(session.value?.checkedInCount) || 0
  if (should <= 0) return 0
  return Math.round((checked / should) * 100)
})

const windowTagType = computed(() => {
  const map = { 进行中: 'success', 未开始: 'warning', 已结束: 'info', 未发起: 'info' }
  return map[session.value?.windowStatus] || 'info'
})

const currentModeDesc = computed(() => CHECKIN_MODE[form.mode]?.desc || '')

const durationPreview = computed(() => {
  const d = new Date(Date.now() + (Number(form.durationMinutes) || 0) * 60000)
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}`
})

function typeTag(type) {
  if (type === 1) return 'success'
  if (type === 2) return 'warning'
  if (type === 3) return 'primary'
  return 'info'
}

async function loadActivity() {
  const res = await getActivity(activityId.value)
  activity.value = res.data
}

async function loadSession() {
  codeLoading.value = true
  try {
    const res = await getCheckinCode(activityId.value)
    session.value = res.data
    // 用已有会话回填表单，方便负责人调参后「重新发起」
    if (res.data?.checkinMode) {
      form.mode = res.data.checkinMode
    }
    if (res.data?.active && res.data?.startTime && res.data?.endTime) {
      const mins = Math.round(
        (new Date(res.data.endTime).getTime() - new Date(res.data.startTime).getTime()) / 60000,
      )
      if (mins > 0) form.durationMinutes = mins
    }
  } catch (e) {
    session.value = null
  } finally {
    codeLoading.value = false
  }
}

async function handleStart() {
  if (!form.mode) {
    ElMessage.warning('请选择签到方式')
    return
  }
  starting.value = true
  try {
    const payload = { mode: form.mode, durationMinutes: Number(form.durationMinutes) || 30 }
    if (form.mode === 2 && form.code) payload.code = form.code.trim()
    const res = await startCheckin(activityId.value, payload)
    session.value = res.data
    ElMessage.success(session.value?.active ? '签到已发起' : '签到已更新')
    await loadCheckins()
  } finally {
    starting.value = false
  }
}

async function handleStop() {
  await ElMessageBox.confirm('结束后学生将无法继续签到，确定结束本次签到吗？', '结束签到', {
    confirmButtonText: '结束签到',
    cancelButtonText: '取消',
    type: 'warning',
  }).catch(() => 'cancel')
  stopping.value = true
  try {
    const res = await stopCheckin(activityId.value)
    session.value = res.data
    ElMessage.success('签到已结束')
  } finally {
    stopping.value = false
  }
}

async function loadCheckins() {
  loading.value = true
  try {
    const res = await activityCheckins(activityId.value, query)
    checkins.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function loadUnchecked() {
  uncheckedLoading.value = true
  try {
    const res = await uncheckedList(activityId.value)
    unchecked.value = res.data || []
  } finally {
    uncheckedLoading.value = false
  }
}

async function handleManual(row) {
  const { value } = await ElMessageBox.prompt(
    `为「${row.realName || '该同学'}」补签，请填写补签原因`,
    '人工补签',
    {
      confirmButtonText: '确认补签',
      cancelButtonText: '取消',
      inputValue: '现场已核验，负责人手动补签',
    },
  ).catch(() => ({ value: null }))
  if (value === null) return
  await manualCheckin(row.id, value)
  ElMessage.success('补签成功')
  await Promise.all([loadSession(), loadCheckins(), loadUnchecked()])
}

async function copyCode() {
  const code = session.value?.code
  if (!code) return
  try {
    await navigator.clipboard.writeText(code)
    ElMessage.success('签到码已复制')
  } catch (e) {
    ElMessage.warning('复制失败，请手动选择复制')
  }
}

onMounted(() => {
  loadActivity()
  loadSession()
  loadCheckins()
  loadUnchecked()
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

.page-card + .page-card {
  margin-top: 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.card-title {
  font-size: 16px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 0 0 6px;
}

.card-sub {
  font-size: 13px;
  color: #909399;
  margin: 0 0 16px;
}

.session-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.opt-text {
  margin-right: 10px;
}

.opt-desc {
  color: #a8abb2;
  font-size: 12px;
}

.duration-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.unit {
  color: #606266;
  font-size: 13px;
}

.tip {
  color: #a8abb2;
  font-size: 12px;
}

.mode-tip {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  background: #f4f8ff;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 13px;
  color: #5a6b7c;
  line-height: 1.6;
  margin-bottom: 16px;
}

.session-actions {
  display: flex;
  gap: 10px;
}

.session-actions .el-button {
  flex: 1;
}

.qr-wrap {
  display: flex;
  justify-content: center;
  padding: 12px;
  background: #fafbfc;
  border-radius: 10px;
  margin-bottom: 10px;
}

.qr-img {
  width: 220px;
  height: 220px;
  display: block;
}

.qr-hint {
  text-align: center;
  font-size: 12px;
  color: #909399;
  margin: 0 0 4px;
}

.code-text {
  display: flex;
  align-items: center;
  gap: 8px;
  background: #f4f8ff;
  border-radius: 8px;
  padding: 14px;
}

.code-label {
  font-size: 13px;
  color: #909399;
}

.code-value {
  font-family: Consolas, Monaco, monospace;
  font-size: 16px;
  font-weight: 700;
  color: #409eff;
  letter-spacing: 1px;
  flex: 1;
  word-break: break-all;
}

.free-box {
  display: flex;
  gap: 12px;
  background: #f0f9eb;
  border-radius: 10px;
  padding: 16px;
}

.free-icon {
  font-size: 28px;
  color: #67c23a;
  flex-shrink: 0;
}

.free-title {
  font-size: 15px;
  font-weight: 700;
  color: #2f5d1f;
  margin: 0 0 6px;
}

.free-desc {
  font-size: 13px;
  color: #5e7a4d;
  margin: 0;
  line-height: 1.6;
}

.mt-12 {
  margin-top: 12px;
}

.qr-stats {
  display: flex;
  justify-content: space-around;
  margin: 16px 0;
  padding: 14px 0;
  border-top: 1px solid #f0f2f5;
  border-bottom: 1px solid #f0f2f5;
}

.qs {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}

.qs b {
  font-size: 20px;
  color: #409eff;
}

.qs span {
  font-size: 12px;
  color: #909399;
}

.full-btn {
  width: 100%;
}
</style>

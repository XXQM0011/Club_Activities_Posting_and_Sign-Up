<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">我的活动</h2>
        <p class="page-sub">
          {{ isAdmin ? '管理员可查看并删除全平台的活动' : '管理您负责社团发布的活动，可勾选多条批量删除' }}
        </p>
      </div>
      <el-button type="primary" :icon="Plus" @click="$router.push('/leader/activities/create')">
        创建活动
      </el-button>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <span class="filter-label">活动状态</span>
        <el-radio-group v-model="query.status" @change="handleSearch">
          <el-radio-button :value="null">全部</el-radio-button>
          <el-radio-button :value="0">草稿</el-radio-button>
          <el-radio-button :value="1">待审核</el-radio-button>
          <el-radio-button :value="2">已驳回</el-radio-button>
          <el-radio-button :value="3">报名中</el-radio-button>
          <el-radio-button :value="4">进行中</el-radio-button>
          <el-radio-button :value="5">已结束</el-radio-button>
          <el-radio-button :value="7">审核不通过</el-radio-button>
          <el-radio-button :value="6">已取消</el-radio-button>
        </el-radio-group>
        <el-input
          v-model="query.keyword"
          placeholder="搜索活动标题"
          clearable
          style="width: 220px; margin-left: auto"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-button :icon="Search" @click="handleSearch">搜索</el-button>
      </div>
    </div>

    <div class="page-card">
      <!-- 选中若干条时才出现的批量操作条，避免平时占地方 -->
      <div v-if="selection.length > 0" class="batch-bar">
        <span class="batch-text">
          已选择 <b>{{ selection.length }}</b> 个活动
        </span>
        <el-button size="small" @click="clearSelection">取消选择</el-button>
        <el-button size="small" type="danger" plain :icon="Delete" @click="handleBatchDelete">
          批量删除
        </el-button>
      </div>

      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="list"
        row-key="id"
        stripe
        style="width: 100%"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="46" :selectable="canSelect" reserve-selection />
        <el-table-column label="活动" min-width="280">
          <template #default="{ row }">
            <div class="cell-activity">
              <div class="cell-cover">
                <img v-if="row.cover" :src="row.cover" class="cover-img" :alt="row.title" />
                <div v-else class="cover-placeholder">{{ (row.title || '活').slice(0, 1) }}</div>
              </div>
              <div class="cell-info">
                <div class="cell-title ellipsis">{{ row.title }}</div>
                <div class="cell-sub ellipsis">{{ row.clubName }} · {{ row.categoryName }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="活动时间" width="200">
          <template #default="{ row }">
            <div class="time-cell">
              <div>{{ row.startTime }}</div>
              <div class="time-end">至 {{ row.endTime }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="报名情况" width="150" align="center">
          <template #default="{ row }">
            <div class="enroll-cell">
              <b>{{ row.enrolledCount || 0 }}</b> / {{ row.capacity || 0 }}
              <el-progress
                :percentage="row.capacity ? Math.min(100, Math.round((row.enrolledCount / row.capacity) * 100)) : 0"
                :show-text="false"
                :stroke-width="4"
                style="margin-top: 4px"
              />
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status" kind="activity" />
            <el-popover
              v-if="(row.status === 2 || row.status === 7) && row.auditRemark"
              placement="bottom"
              :width="300"
              trigger="click"
            >
              <template #reference>
                <div class="reject-tip" :class="{ 'reject-tip-denied': row.status === 7 }">
                  {{ row.status === 7 ? '查看不通过理由' : '查看驳回原因' }}
                </div>
              </template>
              <div class="reject-detail">
                <div class="reject-detail-title" :class="{ 'is-denied': row.status === 7 }">
                  {{ row.status === 7 ? '审核不通过' : '驳回' }}
                </div>
                <div class="reject-detail-body">{{ row.auditRemark }}</div>
                <div class="reject-detail-meta">
                  {{ row.auditUserName || '管理员' }}
                  <span v-if="row.auditTime"> · {{ row.auditTime }}</span>
                </div>
                <div class="reject-detail-hint">
                  {{ row.status === 7
                    ? '该活动已作废，不能修改也不能重新提交，请另建活动'
                    : '修改后可重新提交审核' }}
                </div>
              </div>
            </el-popover>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" align="center" />
        <el-table-column label="操作" width="300" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 0 || row.status === 2"
              link
              type="primary"
              size="small"
              @click="handleSubmit(row)"
            >
              提交审核
            </el-button>
            <el-button
              v-if="row.status === 0 || row.status === 2"
              link
              type="primary"
              size="small"
              @click="$router.push(`/leader/activities/${row.id}/edit`)"
            >
              编辑
            </el-button>
            <el-button
              v-if="row.status === 3 || row.status === 4 || row.status === 5"
              link
              type="primary"
              size="small"
              @click="$router.push(`/leader/signups/${row.id}`)"
            >
              报名名单
            </el-button>
            <el-button
              v-if="row.status === 3 || row.status === 4"
              link
              type="success"
              size="small"
              @click="$router.push(`/leader/checkin/${row.id}`)"
            >
              发起签到
            </el-button>
            <el-button link type="primary" size="small" @click="$router.push(`/activities/${row.id}`)">
              预览
            </el-button>
            <el-button
              v-if="row.status !== 4"
              link
              type="danger"
              size="small"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Delete } from '@element-plus/icons-vue'
import { myActivities, submitActivity, deleteActivity, batchDeleteActivities } from '@/api/activity'
import { useUserStore } from '@/stores/user'
import StatusTag from '@/components/StatusTag.vue'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)

const loading = ref(false)
const list = ref([])
const total = ref(0)
const tableRef = ref(null)
const selection = ref([])

const query = reactive({
  keyword: '',
  status: null,
  mine: true,
  current: 1,
  size: 10,
})

// 进行中的活动不能删，复选框直接禁掉，省得选了才发现删不掉
function canSelect(row) {
  return row.status !== 4
}

function handleSelectionChange(rows) {
  selection.value = rows
}

function clearSelection() {
  tableRef.value?.clearSelection()
  selection.value = []
}

async function loadData() {
  loading.value = true
  try {
    const res = await myActivities(query)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.current = 1
  clearSelection()
  loadData()
}

async function handleSubmit(row) {
  await ElMessageBox.confirm('提交后活动将进入审核流程，审核期间不可编辑，确定提交吗？', '提交审核', {
    type: 'info',
  })
  await submitActivity(row.id)
  ElMessage.success('已提交审核，请等待管理员审核')
  await loadData()
}

async function handleDelete(row) {
  // 有报名的活动删掉后学生那边就查不到了，标题里把报名数摆出来让人确认一眼
  const enroll = row.enrolledCount || 0
  const extra = enroll > 0 ? `该活动已有 ${enroll} 人报名，删除后这些报名记录会一并清除。` : ''
  await ElMessageBox.confirm(
    `确定删除活动「${row.title}」吗？${extra}删除后不可恢复。`,
    '删除活动',
    { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' },
  )
  await deleteActivity(row.id)
  ElMessage.success('已删除')
  clearSelection()
  // 删掉当前页最后一条时回退一页，避免停在空页
  if (list.value.length === 1 && query.current > 1) query.current -= 1
  await loadData()
}

async function handleBatchDelete() {
  const rows = selection.value
  if (rows.length === 0) return
  const totalEnroll = rows.reduce((sum, r) => sum + (r.enrolledCount || 0), 0)
  const enrollTip = totalEnroll > 0 ? `这些活动共有 ${totalEnroll} 人次报名，相关报名、签到与评价记录会一并清除。` : ''
  try {
    await ElMessageBox.confirm(
      `确定删除选中的 ${rows.length} 个活动吗？${enrollTip}删除后不可恢复。`,
      '批量删除活动',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' },
    )
  } catch (e) {
    return
  }
  const res = await batchDeleteActivities(rows.map((r) => r.id))
  const data = res.data || {}
  const skipped = data.skipped || []
  if (skipped.length === 0) {
    ElMessage.success(`已删除 ${data.deletedCount || 0} 个活动`)
  } else {
    // 有跳过的要把原因摊开，否则用户不知道哪几条没删
    const reasons = skipped.map((s) => `${s.title}：${s.reason}`).join('；')
    ElMessageBox.alert(reasons, `已删除 ${data.deletedCount || 0} 个，跳过 ${skipped.length} 个`, {
      type: 'warning',
      confirmButtonText: '知道了',
    })
  }
  clearSelection()
  if (list.value.length === rows.length && query.current > 1) query.current -= 1
  await loadData()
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
  gap: 10px;
  flex-wrap: wrap;
}

.filter-label {
  font-size: 14px;
  color: #606266;
}

.batch-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 14px;
  margin-bottom: 12px;
  background: #f4f8ff;
  border: 1px solid #d9ecff;
  border-radius: 6px;
}

.batch-text {
  font-size: 13px;
  color: #606266;
}

.batch-text b {
  color: #409eff;
}

.cell-activity {
  display: flex;
  gap: 10px;
  align-items: center;
}

.cell-cover {
  width: 64px;
  height: 46px;
  border-radius: 6px;
  overflow: hidden;
  flex-shrink: 0;
}

.cell-info {
  min-width: 0;
  flex: 1;
}

.cell-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.cell-sub {
  font-size: 12px;
  color: #909399;
  margin-top: 3px;
}

.time-cell {
  font-size: 12px;
  color: #303133;
  line-height: 1.6;
}

.time-end {
  color: #909399;
}

.enroll-cell {
  font-size: 13px;
  color: #909399;
}

.enroll-cell b {
  color: #409eff;
  font-size: 15px;
}

.reject-tip {
  font-size: 12px;
  color: #e6a23c;
  cursor: pointer;
  margin-top: 4px;
  text-decoration: underline;
  text-underline-offset: 2px;
}

.reject-tip-denied {
  color: #f56c6c;
}

.reject-detail-title {
  font-weight: 600;
  color: #e6a23c;
  margin-bottom: 6px;
}

.reject-detail-title.is-denied {
  color: #f56c6c;
}

.reject-detail-body {
  color: #303133;
  line-height: 1.6;
  word-break: break-word;
}

.reject-detail-meta {
  margin-top: 8px;
  font-size: 12px;
  color: #909399;
}

.reject-detail-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #e6a23c;
}
</style>

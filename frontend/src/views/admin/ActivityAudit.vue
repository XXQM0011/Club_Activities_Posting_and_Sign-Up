<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">活动审核</h2>
        <p class="page-sub">审核社团提交的活动申请，可通过；不宜举办的活动可直接「审核不通过」并写明理由，负责人端会看到该理由</p>
      </div>
      <el-button :icon="Refresh" @click="loadData">刷新</el-button>
    </div>

    <div class="page-card">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="待审核" name="pending" />
        <el-tab-pane label="全部活动" name="all" />
      </el-tabs>

      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索活动标题"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select
          v-if="activeTab === 'all'"
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option
            v-for="(v, k) in ACTIVITY_STATUS"
            :key="k"
            :label="v.text"
            :value="Number(k)"
          />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      </div>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="活动信息" min-width="300">
          <template #default="{ row }">
            <div class="activity-cell">
              <img v-if="row.cover" :src="row.cover" class="cell-cover" />
              <div v-else class="cell-cover cell-cover-ph">{{ (row.title || '活')[0] }}</div>
              <div class="cell-info">
                <div class="cell-title ellipsis">{{ row.title }}</div>
                <div class="cell-sub">
                  <span>{{ row.clubName }}</span>
                  <el-divider direction="vertical" />
                  <span>{{ row.categoryName }}</span>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="leaderName" label="负责人" width="100" />
        <el-table-column label="活动时间" width="170" align="center">
          <template #default="{ row }">
            <div class="time-cell">{{ formatDate(row.startTime) }}</div>
            <div class="time-cell sub">{{ formatDate(row.endTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="人数" width="100" align="center">
          <template #default="{ row }">
            <span class="count-text">{{ row.enrolledCount }}/{{ row.capacity }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status" kind="activity" size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="165" align="center" />
        <el-table-column label="操作" width="260" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <template v-if="row.status === 1">
              <el-button link type="success" size="small" @click="handleAudit(row, 1)">通过</el-button>
              <el-button link type="danger" size="small" @click="handleAudit(row, 2)">审核不通过</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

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

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="活动详情" size="640px" destroy-on-close>
      <div v-if="detail" class="detail-wrap">
        <h3 class="detail-title">{{ detail.title }}</h3>
        <div class="detail-meta">
          <StatusTag :value="detail.status" kind="activity" />
          <span>{{ detail.clubName }}</span>
          <span>{{ detail.categoryName }}</span>
          <span>负责人：{{ detail.leaderName }}</span>
        </div>
        <el-descriptions :column="2" border size="small" class="detail-desc">
          <el-descriptions-item label="活动地点">{{ detail.location || '-' }}</el-descriptions-item>
          <el-descriptions-item label="人数上限">{{ detail.capacity }} 人</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ detail.startTime }}</el-descriptions-item>
          <el-descriptions-item label="结束时间">{{ detail.endTime }}</el-descriptions-item>
          <el-descriptions-item label="报名开始">{{ detail.signupStartTime }}</el-descriptions-item>
          <el-descriptions-item label="报名截止">{{ detail.signupEndTime }}</el-descriptions-item>
          <el-descriptions-item label="是否需要审核">
            {{ detail.needAudit === 1 ? '需要' : '不需要' }}
          </el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ detail.createTime }}</el-descriptions-item>
        </el-descriptions>
        <div v-if="detail.auditRemark" class="audit-remark">
          <el-alert
            :title="`审核意见：${detail.auditRemark}`"
            :type="detail.status === 2 ? 'error' : 'info'"
            :closable="false"
            show-icon
          />
        </div>
        <h4 class="section-title">活动简介</h4>
        <p class="detail-text">{{ detail.summary || '无' }}</p>
        <h4 class="section-title">活动详情</h4>
        <div class="rich-content" v-html="detail.content || '<p>无</p>'"></div>
        <div v-if="detail.status === 1" class="drawer-footer">
          <el-button type="danger" plain @click="handleAudit(detail, 2)">审核不通过</el-button>
          <el-button type="success" @click="handleAudit(detail, 1)">审核通过</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 审核弹窗 -->
    <el-dialog v-model="auditVisible" :title="auditForm.result === 1 ? '审核通过' : '审核不通过'" width="480px">
      <el-form :model="auditForm" label-width="90px">
        <el-form-item label="活动名称">
          <span class="audit-target">{{ auditForm.title }}</span>
        </el-form-item>
        <el-form-item label="审核结果">
          <el-tag :type="auditForm.result === 1 ? 'success' : 'danger'" effect="dark">
            {{ auditForm.result === 1 ? '通过，活动进入报名中' : '不通过，退回负责人修改' }}
          </el-tag>
        </el-form-item>
        <el-form-item label="审核意见" :required="auditForm.result === 2">
          <el-input
            v-model="auditForm.remark"
            type="textarea"
            :rows="3"
            maxlength="255"
            show-word-limit
            :placeholder="auditForm.result === 1 ? '可填写备注（选填）' : '请写明不通过的原因，例如：活动内容与校规不符 / 场地未经批准 / 存在安全风险'"
          />
          <div v-if="auditForm.result === 2" class="audit-hint">
            该原因会显示在负责人的「我的活动」列表与编辑页，请写清楚便于其修改。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button
          :type="auditForm.result === 1 ? 'success' : 'danger'"
          :loading="auditing"
          @click="submitAudit"
        >
          确认{{ auditForm.result === 1 ? '通过' : '不通过' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import { pageActivities, auditActivity, getActivity } from '@/api/activity'
import { ACTIVITY_STATUS } from '@/utils/dict'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const auditing = ref(false)
const list = ref([])
const total = ref(0)
const activeTab = ref('pending')
const detailVisible = ref(false)
const detail = ref(null)
const auditVisible = ref(false)

const query = reactive({
  keyword: '',
  status: 1,
  current: 1,
  size: 10,
})

const auditForm = reactive({
  id: null,
  title: '',
  result: 1,
  remark: '',
})

function formatDate(v) {
  return v ? String(v).slice(0, 16) : '-'
}

async function loadData() {
  loading.value = true
  try {
    const params = { ...query }
    if (activeTab.value === 'pending') params.status = 1
    const res = await pageActivities(params)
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

function handleTabChange() {
  query.current = 1
  if (activeTab.value === 'pending') query.status = 1
  else query.status = null
  loadData()
}

async function openDetail(row) {
  detailVisible.value = true
  const res = await getActivity(row.id)
  detail.value = res.data
}

function handleAudit(row, result) {
  Object.assign(auditForm, {
    id: row.id,
    title: row.title,
    result,
    remark: '',
  })
  auditVisible.value = true
}

async function submitAudit() {
  if (auditForm.result === 2 && !auditForm.remark.trim()) {
    ElMessage.warning('驳回必须填写审核意见')
    return
  }
  auditing.value = true
  try {
    await auditActivity(auditForm.id, { result: auditForm.result, remark: auditForm.remark })
    ElMessage.success(auditForm.result === 1 ? '审核通过，活动已发布' : '已驳回')
    auditVisible.value = false
    detailVisible.value = false
    await loadData()
  } finally {
    auditing.value = false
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

.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.activity-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.cell-cover {
  width: 66px;
  height: 46px;
  border-radius: 6px;
  object-fit: cover;
  flex-shrink: 0;
}

.cell-cover-ph {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e0eaff, #c6e2ff);
  color: #409eff;
  font-weight: 700;
  font-size: 18px;
}

.cell-info {
  min-width: 0;
  flex: 1;
}

.cell-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  margin-bottom: 4px;
}

.cell-sub {
  font-size: 12px;
  color: #909399;
  display: flex;
  align-items: center;
}

.time-cell {
  font-size: 12px;
  color: #303133;
}

.time-cell.sub {
  color: #909399;
}

.count-text {
  font-size: 13px;
  color: #606266;
}

.detail-wrap {
  padding-right: 6px;
}

.detail-title {
  font-size: 18px;
  margin: 0 0 10px;
  color: #1f2d3d;
}

.detail-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #909399;
  margin-bottom: 14px;
}

.detail-desc {
  margin-bottom: 14px;
}

.audit-remark {
  margin-bottom: 14px;
}

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 16px 0 8px;
  padding-left: 8px;
  border-left: 3px solid #409eff;
}

.detail-text {
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
  margin: 0;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}

.audit-target {
  font-size: 13px;
  color: #303133;
  font-weight: 500;
}

.audit-hint {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.5;
  color: #e6a23c;
}
</style>

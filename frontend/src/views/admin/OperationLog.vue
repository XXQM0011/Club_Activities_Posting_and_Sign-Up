<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">操作日志</h2>
        <p class="page-sub">记录系统关键操作，便于审计与问题追踪</p>
      </div>
      <el-button type="danger" plain :icon="Delete" @click="handleClean">清理旧日志</el-button>
    </div>

    <div class="page-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索操作人 / 操作内容"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-input
          v-model="query.module"
          placeholder="模块名"
          clearable
          style="width: 150px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select v-model="query.success" placeholder="全部结果" clearable style="width: 130px" @change="handleSearch">
          <el-option label="成功" :value="1" />
          <el-option label="失败" :value="0" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 360px"
          @change="handleDateChange"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="list" stripe size="small">
        <el-table-column prop="id" label="ID" width="80" align="center" />
        <el-table-column label="操作人" width="120">
          <template #default="{ row }">{{ row.username || row.userId || '-' }}</template>
        </el-table-column>
        <el-table-column prop="module" label="模块" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.module || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="operation" label="操作" min-width="160" show-overflow-tooltip />
        <el-table-column prop="method" label="方法" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="mono">{{ row.method }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="requestUri" label="请求地址" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="mono">{{ row.requestUri }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" width="130" align="center" />
        <el-table-column label="耗时" width="90" align="center">
          <template #default="{ row }">
            <span :class="row.costTime > 500 ? 'slow' : ''">{{ row.costTime }}ms</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.success === 1 ? 'success' : 'danger'" size="small" effect="plain">
              {{ row.success === 1 ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="操作时间" width="165" align="center" />
        <el-table-column label="详情" width="80" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.current"
          v-model:page-size="query.size"
          :page-sizes="[20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="日志详情" size="560px">
      <el-descriptions v-if="detail" :column="1" border size="small">
        <el-descriptions-item label="操作人">{{ detail.username }}</el-descriptions-item>
        <el-descriptions-item label="模块">{{ detail.module }}</el-descriptions-item>
        <el-descriptions-item label="操作">{{ detail.operation }}</el-descriptions-item>
        <el-descriptions-item label="方法"><span class="mono">{{ detail.method }}</span></el-descriptions-item>
        <el-descriptions-item label="请求地址"><span class="mono">{{ detail.requestUri }}</span></el-descriptions-item>
        <el-descriptions-item label="IP 地址">{{ detail.ip }}</el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail.costTime }} ms</el-descriptions-item>
        <el-descriptions-item label="结果">
          <el-tag :type="detail.success === 1 ? 'success' : 'danger'" size="small">
            {{ detail.success === 1 ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ detail.createTime }}</el-descriptions-item>
        <el-descriptions-item v-if="detail.params" label="请求参数">
          <pre class="param-pre">{{ detail.params }}</pre>
        </el-descriptions-item>
        <el-descriptions-item v-if="detail.errorMsg" label="异常信息">
          <pre class="param-pre error-pre">{{ detail.errorMsg }}</pre>
        </el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, Delete } from '@element-plus/icons-vue'
import { pageLogs, cleanLogs } from '@/api/stat'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const dateRange = ref([])
const detailVisible = ref(false)
const detail = ref(null)

const query = reactive({
  keyword: '',
  module: '',
  success: null,
  start: null,
  end: null,
  current: 1,
  size: 20,
})

async function loadData() {
  loading.value = true
  try {
    const res = await pageLogs(query)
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

function handleDateChange(val) {
  query.start = val?.[0] || null
  query.end = val?.[1] || null
  handleSearch()
}

function resetQuery() {
  Object.assign(query, {
    keyword: '', module: '', success: null, start: null, end: null, current: 1,
  })
  dateRange.value = []
  loadData()
}

function openDetail(row) {
  detail.value = row
  detailVisible.value = true
}

async function handleClean() {
  const { value } = await ElMessageBox.prompt(
    '将删除指定天数之前的操作日志，请输入保留天数',
    '清理旧日志',
    {
      inputValue: '30',
      inputPattern: /^\d+$/,
      inputErrorMessage: '请输入正整数',
      type: 'warning',
    }
  )
  const days = Number(value)
  if (!days || days <= 0) {
    ElMessage.warning('天数必须大于 0')
    return
  }
  await cleanLogs(days)
  ElMessage.success(`已清理 ${days} 天前的日志`)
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

.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: #606266;
}

.slow {
  color: #e6a23c;
  font-weight: 600;
}

.param-pre {
  margin: 0;
  padding: 8px 10px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 12px;
  color: #606266;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 260px;
  overflow: auto;
  font-family: Consolas, Monaco, monospace;
}

.error-pre {
  background: #fef0f0;
  color: #f56c6c;
}
</style>

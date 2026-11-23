<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">我的签到</h2>
        <p class="page-sub">查看历史签到记录与签到方式</p>
      </div>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="list" stripe style="width: 100%">
        <el-table-column type="index" label="#" width="60" align="center" />
        <el-table-column prop="activityTitle" label="活动名称" min-width="220" show-overflow-tooltip />
        <el-table-column prop="checkinTime" label="签到时间" width="180" align="center" />
        <el-table-column label="签到方式" width="130" align="center">
          <template #default="{ row }">
            <el-tag :type="checkinTypeTag(row.checkinType)" size="small" effect="plain">
              {{ row.checkinTypeText || CHECKIN_TYPE[row.checkinType] || '签到' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'warning'" size="small">
              {{ row.status === 1 ? '正常' : '异常' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="$router.push(`/activities/${row.activityId}`)">
              查看活动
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
import { ref, reactive, onMounted } from 'vue'
import { myCheckins } from '@/api/checkin'
import { CHECKIN_TYPE } from '@/utils/dict'

const loading = ref(false)
const list = ref([])
const total = ref(0)

const query = reactive({ current: 1, size: 10 })

/** 签到方式标签颜色：1二维码 2人工补签 3无条件 4签到码 */
function checkinTypeTag(type) {
  const map = { 1: 'warning', 2: 'info', 3: 'success', 4: 'primary' }
  return map[Number(type)] || 'info'
}

async function loadData() {
  loading.value = true
  try {
    const res = await myCheckins(query)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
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
</style>

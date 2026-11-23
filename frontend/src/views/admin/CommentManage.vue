<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">评价管理</h2>
        <p class="page-sub">查看与审核学生对活动的评价内容</p>
      </div>
      <el-button :icon="Refresh" @click="loadData">刷新</el-button>
    </div>

    <div class="page-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索评价内容或学生"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.score" placeholder="全部评分" clearable style="width: 130px" @change="handleSearch">
          <el-option v-for="s in [5, 4, 3, 2, 1]" :key="s" :label="`${s} 星`" :value="s" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      </div>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="活动" min-width="200">
          <template #default="{ row }">
            <span class="ellipsis activity-name">{{ row.activityTitle || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="评价人" width="140">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="28" :src="row.avatar">{{ (row.userName || '匿')[0] }}</el-avatar>
              <span class="user-name ellipsis">{{ row.userName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="150" align="center">
          <template #default="{ row }">
            <el-rate :model-value="Number(row.score) || 0" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价内容" min-width="280">
          <template #default="{ row }">
            <div class="comment-text ellipsis-2">{{ row.content }}</div>
            <div v-if="row.replyContent" class="reply-box">
              <span class="reply-label">官方回复：</span>{{ row.replyContent }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="匿名" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.anonymous === 1" type="info" size="small" effect="plain">匿名</el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="评价时间" width="165" align="center" />
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openReply(row)">回复</el-button>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="replyVisible" title="回复评价" width="520px">
      <div class="reply-target">
        <div class="target-label">学生评价</div>
        <div class="target-content">{{ current?.content }}</div>
      </div>
      <el-input
        v-model="replyContent"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="请输入回复内容"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="replying" @click="submitReply">提交回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import { pageAllComments, replyComment, deleteComment } from '@/api/comment'

const loading = ref(false)
const replying = ref(false)
const list = ref([])
const total = ref(0)
const replyVisible = ref(false)
const current = ref(null)
const replyContent = ref('')

const query = reactive({
  keyword: '',
  score: null,
  current: 1,
  size: 10,
})

async function loadData() {
  loading.value = true
  try {
    const res = await pageAllComments(query)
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

function openReply(row) {
  current.value = row
  replyContent.value = row.replyContent || ''
  replyVisible.value = true
}

async function submitReply() {
  if (!replyContent.value.trim()) {
    ElMessage.warning('回复内容不能为空')
    return
  }
  replying.value = true
  try {
    await replyComment(current.value.id, { replyContent: replyContent.value })
    ElMessage.success('回复成功')
    replyVisible.value = false
    await loadData()
  } finally {
    replying.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm('确定删除该条评价吗？删除后将重新计算活动评分。', '提示', {
    type: 'warning',
  })
  await deleteComment(row.id)
  ElMessage.success('已删除')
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

.activity-name {
  font-size: 13px;
  color: #303133;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-name {
  font-size: 13px;
  color: #303133;
}

.comment-text {
  font-size: 13px;
  color: #606266;
  line-height: 1.6;
}

.reply-box {
  margin-top: 6px;
  padding: 6px 10px;
  background: #f5f9ff;
  border-left: 3px solid #409eff;
  border-radius: 4px;
  font-size: 12px;
  color: #606266;
  line-height: 1.6;
}

.reply-label {
  color: #409eff;
  font-weight: 500;
}

.muted {
  color: #c0c4cc;
}

.reply-target {
  margin-bottom: 14px;
  padding: 12px;
  background: #fafafa;
  border-radius: 8px;
}

.target-label {
  font-size: 12px;
  color: #909399;
  margin-bottom: 6px;
}

.target-content {
  font-size: 13px;
  color: #303133;
  line-height: 1.6;
}
</style>

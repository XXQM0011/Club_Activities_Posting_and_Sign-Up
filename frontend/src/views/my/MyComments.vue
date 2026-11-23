<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">我的评价</h2>
        <p class="page-sub">您参与活动后留下的评价记录</p>
      </div>
    </div>

    <div v-loading="loading" class="comment-list">
      <div v-for="c in list" :key="c.id" class="page-card comment-card">
        <div class="comment-head">
          <span class="comment-title" @click="$router.push(`/activities/${c.activityId}`)">
            {{ c.activityTitle || '活动' }}
          </span>
          <el-rate :model-value="c.score" disabled size="small" />
          <span class="comment-time">{{ c.createTime }}</span>
        </div>
        <p class="comment-content">{{ c.content }}</p>
        <div v-if="c.replyContent" class="comment-reply">
          <span class="reply-label">负责人回复：</span>{{ c.replyContent }}
          <span class="reply-time">{{ c.replyTime }}</span>
        </div>
        <div class="comment-foot">
          <el-tag v-if="c.anonymous === 1" size="small" type="info" effect="plain">匿名</el-tag>
          <el-button link type="danger" size="small" @click="handleDelete(c)">删除评价</el-button>
        </div>
      </div>

      <el-empty v-if="!loading && list.length === 0" description="您还没有发表过评价" class="page-card">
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
import { myComments, deleteComment } from '@/api/comment'

const loading = ref(false)
const list = ref([])
const total = ref(0)

const query = reactive({ current: 1, size: 10 })

async function loadData() {
  loading.value = true
  try {
    const res = await myComments(query)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function handleDelete(c) {
  await ElMessageBox.confirm('确定删除该条评价吗？', '提示', { type: 'warning' })
  await deleteComment(c.id)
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

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 160px;
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
  flex-wrap: wrap;
}

.comment-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  cursor: pointer;
}

.comment-title:hover {
  color: #409eff;
}

.comment-time {
  margin-left: auto;
  font-size: 12px;
  color: #c0c4cc;
}

.comment-content {
  margin: 0 0 10px;
  font-size: 14px;
  line-height: 1.7;
  color: #606266;
}

.comment-reply {
  background: #f4f8ff;
  border-left: 3px solid #409eff;
  padding: 8px 12px;
  border-radius: 4px;
  font-size: 13px;
  color: #606266;
  line-height: 1.6;
  margin-bottom: 8px;
}

.reply-label {
  color: #409eff;
  font-weight: 600;
}

.reply-time {
  margin-left: 10px;
  color: #c0c4cc;
  font-size: 12px;
}

.comment-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  justify-content: flex-end;
}
</style>

<template>
  <div class="activity-card" @click="$router.push(`/activities/${activity.id}`)">
    <div class="cover-wrap">
      <img v-if="activity.cover" :src="activity.cover" class="cover-img" :alt="activity.title" />
      <div v-else class="cover-placeholder">
        {{ (activity.title || '活').slice(0, 1) }}
      </div>
      <div class="cover-badges">
        <StatusTag :value="activity.status" kind="activity" size="small" />
        <el-tag v-if="activity.needAudit === 1" type="warning" size="small" effect="dark">需审核</el-tag>
      </div>
      <div v-if="isFull" class="full-mask">名额已满</div>
    </div>

    <div class="card-body">
      <h3 class="card-title ellipsis">{{ activity.title }}</h3>
      <p class="card-summary ellipsis-2">{{ activity.summary || '暂无活动简介' }}</p>

      <div class="card-meta">
        <div class="meta-row">
          <el-icon><Clock /></el-icon>
          <span>{{ (activity.startTime || '').slice(5, 16) }}</span>
        </div>
        <div class="meta-row">
          <el-icon><Location /></el-icon>
          <span class="ellipsis">{{ activity.location || '地点待定' }}</span>
        </div>
      </div>

      <div class="card-footer">
        <div class="progress-box">
          <el-progress
            :percentage="percent"
            :stroke-width="6"
            :show-text="false"
            :color="percent >= 100 ? '#f56c6c' : '#409eff'"
          />
          <span class="progress-text">
            {{ activity.enrolledCount || 0 }} / {{ activity.capacity || 0 }} 人
          </span>
        </div>
        <div class="score-box">
          <el-rate
            v-if="activity.commentCount > 0"
            :model-value="Number(activity.scoreAvg) || 0"
            disabled
            size="small"
            allow-half
          />
          <span v-else class="no-score">暂无评价</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import StatusTag from './StatusTag.vue'

const props = defineProps({
  activity: { type: Object, required: true },
})

const percent = computed(() => {
  const cap = Number(props.activity?.capacity) || 0
  const enrolled = Number(props.activity?.enrolledCount) || 0
  if (cap <= 0) return 0
  return Math.min(100, Math.round((enrolled / cap) * 100))
})

const isFull = computed(() => percent.value >= 100)
</script>

<style scoped>
.activity-card {
  background: #fff;
  border-radius: 10px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
  cursor: pointer;
  transition: transform 0.2s, box-shadow 0.2s;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.activity-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
}

.cover-wrap {
  position: relative;
  height: 150px;
  overflow: hidden;
  background: #f0f2f5;
}

.cover-badges {
  position: absolute;
  top: 8px;
  left: 8px;
  display: flex;
  gap: 6px;
}

.full-mask {
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 2px;
}

.card-body {
  padding: 12px 14px 14px;
  display: flex;
  flex-direction: column;
  flex: 1;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  margin: 0 0 6px;
  color: #1f2d3d;
}

.card-summary {
  font-size: 12px;
  color: #909399;
  line-height: 1.6;
  margin: 0 0 10px;
  min-height: 38px;
}

.card-meta {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-bottom: 10px;
}

.meta-row {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: #606266;
  min-width: 0;
}

.card-footer {
  margin-top: auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.progress-box {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
}

.progress-box :deep(.el-progress) {
  flex: 1;
}

.progress-text {
  font-size: 11px;
  color: #909399;
  white-space: nowrap;
}

.score-box {
  display: flex;
  align-items: center;
}

.score-box :deep(.el-rate) {
  height: 18px;
}

.no-score {
  font-size: 11px;
  color: #c0c4cc;
}
</style>

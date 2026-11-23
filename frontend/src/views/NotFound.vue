<template>
  <div class="result-page">
    <el-result icon="info" title="404" sub-title="您访问的页面不存在或已被移除">
      <template #extra>
        <el-button type="primary" @click="router.replace('/activities')">返回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<style scoped>
.result-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}
</style>

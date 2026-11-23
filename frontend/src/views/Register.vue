<template>
  <div class="simple-page">
    <el-result icon="success" title="注册成功" sub-title="请返回登录页使用新账号登录">
      <template #extra>
        <el-button type="primary" @click="router.replace('/login')">去登录</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<style scoped>
.simple-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
}
</style>

<template>
  <div class="login-page">
    <div class="login-bg">
      <div class="bg-circle c1"></div>
      <div class="bg-circle c2"></div>
      <div class="bg-circle c3"></div>
    </div>

    <div class="login-box">
      <!-- 左侧品牌区 -->
      <div class="brand">
        <div class="brand-logo">
          <el-icon :size="46" color="#fff"><School /></el-icon>
        </div>
        <h1 class="brand-title">高校社团活动发布与报名平台</h1>
        <p class="brand-sub">Club Activity Publishing &amp; Registration Platform</p>
        <ul class="brand-features">
          <li><el-icon><Check /></el-icon> 活动全流程闭环：创建 · 审核 · 报名 · 签到 · 评价</li>
          <li><el-icon><Check /></el-icon> 名额安全：原子更新 + 唯一索引 + 候补自动转正</li>
          <li><el-icon><Check /></el-icon> 扫码签到：小程序扫一扫，时间窗校验防代签</li>
          <li><el-icon><Check /></el-icon> 数据可视：报名趋势、签到率、社团排行一目了然</li>
        </ul>
      </div>

      <!-- 右侧表单区 -->
      <div class="form-area">
        <div class="form-head">
          <h2>{{ tab === 'login' ? '欢迎回来' : '注册新账号' }}</h2>
          <p class="form-tip">{{ tab === 'login' ? '请使用学号 / 账号登录系统' : '注册后即可浏览并报名社团活动' }}</p>
        </div>

        <el-tabs v-model="tab" class="form-tabs">
          <el-tab-pane label="账号登录" name="login">
            <el-form ref="loginFormRef" :model="loginForm" :rules="loginRules" size="large" @keyup.enter="submitLogin">
              <el-form-item prop="username">
                <el-input v-model="loginForm.username" placeholder="请输入用户名 / 学号" clearable>
                  <template #prefix><el-icon><User /></el-icon></template>
                </el-input>
              </el-form-item>
              <el-form-item prop="password">
                <el-input v-model="loginForm.password" type="password" placeholder="请输入密码" show-password clearable>
                  <template #prefix><el-icon><Lock /></el-icon></template>
                </el-input>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" class="submit-btn" :loading="loading" @click="submitLogin">
                  登 录
                </el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>

          <el-tab-pane label="注册账号" name="register">
            <el-form ref="regFormRef" :model="regForm" :rules="regRules" size="large" label-position="top">
              <el-row :gutter="12">
                <el-col :span="12">
                  <el-form-item label="用户名" prop="username">
                    <el-input v-model="regForm.username" placeholder="字母开头 4-20 位" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="真实姓名" prop="realName">
                    <el-input v-model="regForm.realName" placeholder="请输入姓名" />
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item label="学号" prop="studentNo">
                <el-input v-model="regForm.studentNo" placeholder="请输入学号" />
              </el-form-item>
              <el-row :gutter="12">
                <el-col :span="12">
                  <el-form-item label="密码" prop="password">
                    <el-input v-model="regForm.password" type="password" show-password placeholder="6-20 位" />
                  </el-form-item>
                </el-col>
                <el-col :span="12">
                  <el-form-item label="确认密码" prop="confirmPassword">
                    <el-input v-model="regForm.confirmPassword" type="password" show-password placeholder="再次输入" />
                  </el-form-item>
                </el-col>
              </el-row>
              <el-form-item label="手机号" prop="phone">
                <el-input v-model="regForm.phone" placeholder="选填" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" class="submit-btn" :loading="regLoading" @click="submitRegister">
                  注 册
                </el-button>
              </el-form-item>
            </el-form>
          </el-tab-pane>
        </el-tabs>

        <div class="demo-accounts">
          <span class="demo-label">演示账号（密码均 123456）：</span>
          <el-tag
            v-for="acc in demoAccounts"
            :key="acc.username"
            :type="acc.type"
            size="small"
            effect="plain"
            class="demo-tag"
            @click="fillAccount(acc.username)"
          >
            {{ acc.label }}
          </el-tag>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { register } from '@/api/auth'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const tab = ref('login')
const loading = ref(false)
const regLoading = ref(false)

const demoAccounts = [
  { username: 'admin', label: 'admin 管理员', type: 'danger' },
  { username: 'leader1', label: 'leader1 负责人', type: 'warning' },
  { username: 'student1', label: 'student1 学生', type: 'success' },
]

function fillAccount(username) {
  tab.value = 'login'
  loginForm.username = username
  loginForm.password = '123456'
}

// ==================== 登录 ====================
const loginFormRef = ref()
const loginForm = reactive({ username: '', password: '' })
const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submitLogin() {
  const valid = await loginFormRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await userStore.login({ ...loginForm })
    ElMessage.success('登录成功，欢迎回来！')
    const redirect = route.query.redirect || '/activities'
    router.replace(redirect)
  } finally {
    loading.value = false
  }
}

// ==================== 注册 ====================
const regFormRef = ref()
const regForm = reactive({
  username: '',
  realName: '',
  studentNo: '',
  password: '',
  confirmPassword: '',
  phone: '',
})
const regRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z][a-zA-Z0-9_]{3,19}$/, message: '字母开头，4-20 位字母数字下划线', trigger: 'blur' },
  ],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6-20 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== regForm.password) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
}

async function submitRegister() {
  const valid = await regFormRef.value.validate().catch(() => false)
  if (!valid) return
  regLoading.value = true
  try {
    await register({
      username: regForm.username,
      realName: regForm.realName,
      studentNo: regForm.studentNo,
      password: regForm.password,
      phone: regForm.phone || null,
    })
    ElMessage.success('注册成功，请登录')
    loginForm.username = regForm.username
    loginForm.password = ''
    tab.value = 'login'
  } finally {
    regLoading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1f3a93 0%, #2c5fb8 45%, #4a90e2 100%);
  position: relative;
  overflow: hidden;
  padding: 20px;
}

.login-bg .bg-circle {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.07);
}

.c1 {
  width: 420px;
  height: 420px;
  top: -140px;
  left: -120px;
}

.c2 {
  width: 320px;
  height: 320px;
  bottom: -100px;
  right: -80px;
}

.c3 {
  width: 200px;
  height: 200px;
  top: 40%;
  left: 46%;
}

.login-box {
  position: relative;
  z-index: 2;
  display: flex;
  width: 980px;
  max-width: 100%;
  min-height: 580px;
  background: #fff;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.22);
}

.brand {
  width: 44%;
  background: linear-gradient(160deg, #1f3a93 0%, #2c5fb8 100%);
  color: #fff;
  padding: 46px 38px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.brand-logo {
  width: 72px;
  height: 72px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 24px;
}

.brand-title {
  font-size: 25px;
  line-height: 1.4;
  margin: 0 0 10px;
  font-weight: 700;
}

.brand-sub {
  font-size: 12px;
  opacity: 0.72;
  margin: 0 0 32px;
  letter-spacing: 0.4px;
}

.brand-features {
  list-style: none;
  padding: 0;
  margin: 0;
}

.brand-features li {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 13px;
  line-height: 1.7;
  margin-bottom: 12px;
  opacity: 0.92;
}

.form-area {
  flex: 1;
  padding: 40px 44px;
  display: flex;
  flex-direction: column;
}

.form-head h2 {
  margin: 0 0 6px;
  font-size: 24px;
  color: #1f2d3d;
}

.form-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: #909399;
}

.form-tabs :deep(.el-tabs__header) {
  margin-bottom: 20px;
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  letter-spacing: 4px;
  border-radius: 8px;
}

.demo-accounts {
  margin-top: auto;
  padding-top: 16px;
  border-top: 1px dashed #ebeef5;
}

.demo-label {
  font-size: 12px;
  color: #909399;
  margin-right: 6px;
}

.demo-tag {
  cursor: pointer;
  margin-right: 6px;
}

.demo-tag:hover {
  opacity: 0.8;
}

@media (max-width: 860px) {
  .brand {
    display: none;
  }

  .login-box {
    width: 100%;
    min-height: auto;
  }

  .form-area {
    padding: 30px 24px;
  }
}
</style>

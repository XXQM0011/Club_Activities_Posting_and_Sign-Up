<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">个人中心</h2>
        <p class="page-sub">维护您的个人资料与账号安全</p>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :md="8">
        <div class="page-card profile-card">
          <el-avatar :size="88" :src="userInfo?.avatar || ''" class="profile-avatar">
            {{ (userInfo?.realName || userInfo?.username || '?').slice(0, 1) }}
          </el-avatar>
          <h3 class="profile-name">{{ userInfo?.realName || userInfo?.username }}</h3>
          <p class="profile-account">@{{ userInfo?.username }}</p>
          <div class="profile-tags">
            <el-tag v-for="r in userInfo?.roleNames || []" :key="r" type="primary" effect="plain" size="small">
              {{ r }}
            </el-tag>
          </div>
          <el-divider />
          <div class="profile-info">
            <div class="info-row"><span>学号</span><b>{{ userInfo?.studentNo || '-' }}</b></div>
            <div class="info-row"><span>学院</span><b>{{ userInfo?.college || '-' }}</b></div>
            <div class="info-row"><span>专业</span><b>{{ userInfo?.major || '-' }}</b></div>
            <div class="info-row"><span>班级</span><b>{{ userInfo?.className || '-' }}</b></div>
            <div class="info-row"><span>注册时间</span><b>{{ userInfo?.createTime || '-' }}</b></div>
            <div class="info-row"><span>最近登录</span><b>{{ userInfo?.lastLoginTime || '-' }}</b></div>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :md="16">
        <div class="page-card">
          <el-tabs v-model="activeTab">
            <el-tab-pane label="基本资料" name="profile">
              <el-form ref="profileRef" :model="profileForm" :rules="profileRules" label-width="90px" class="form-box">
                <el-form-item label="真实姓名" prop="realName">
                  <el-input v-model="profileForm.realName" placeholder="请输入真实姓名" />
                </el-form-item>
                <el-form-item label="性别">
                  <el-radio-group v-model="profileForm.gender">
                    <el-radio :value="1">男</el-radio>
                    <el-radio :value="2">女</el-radio>
                    <el-radio :value="0">保密</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="手机号" prop="phone">
                  <el-input v-model="profileForm.phone" placeholder="请输入手机号" maxlength="11" />
                </el-form-item>
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="profileForm.email" placeholder="请输入邮箱" />
                </el-form-item>
                <el-form-item label="学院">
                  <el-input v-model="profileForm.college" placeholder="如：信息工程学院" />
                </el-form-item>
                <el-form-item label="专业">
                  <el-input v-model="profileForm.major" placeholder="如：计算机科学与技术" />
                </el-form-item>
                <el-form-item label="班级">
                  <el-input v-model="profileForm.className" placeholder="如：计科2021-1" />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="saveLoading" @click="handleSaveProfile">保存修改</el-button>
                  <el-button @click="resetProfile">重置</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>

            <el-tab-pane label="修改密码" name="password">
              <el-form ref="pwdRef" :model="pwdForm" :rules="pwdRules" label-width="100px" class="form-box">
                <el-form-item label="原密码" prop="oldPassword">
                  <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
                </el-form-item>
                <el-form-item label="新密码" prop="newPassword">
                  <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位新密码" />
                </el-form-item>
                <el-form-item label="确认新密码" prop="confirmPassword">
                  <el-input
                    v-model="pwdForm.confirmPassword"
                    type="password"
                    show-password
                    placeholder="请再次输入新密码"
                  />
                </el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="pwdLoading" @click="handleChangePassword">确认修改</el-button>
                </el-form-item>
              </el-form>
              <el-alert type="info" :closable="false" show-icon>
                修改密码成功后需要重新登录。
              </el-alert>
            </el-tab-pane>
          </el-tabs>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMe, updateProfile, changePassword } from '@/api/auth'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()

const userInfo = computed(() => userStore.userInfo)
const activeTab = ref('profile')
const saveLoading = ref(false)
const pwdLoading = ref(false)

const profileRef = ref()
const pwdRef = ref()

const profileForm = reactive({
  realName: '',
  gender: 0,
  phone: '',
  email: '',
  college: '',
  major: '',
  className: '',
})

const profileRules = {
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
}

const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度为 6-20 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

function fillForm() {
  const u = userStore.userInfo || {}
  profileForm.realName = u.realName || ''
  profileForm.gender = u.gender ?? 0
  profileForm.phone = u.phone || ''
  profileForm.email = u.email || ''
  profileForm.college = u.college || ''
  profileForm.major = u.major || ''
  profileForm.className = u.className || ''
}

async function loadMe() {
  const res = await getMe()
  if (res.data) {
    userStore.userInfo = { ...userStore.userInfo, ...res.data }
    localStorage.setItem('club_user', JSON.stringify(userStore.userInfo))
  }
  fillForm()
}

async function handleSaveProfile() {
  await profileRef.value.validate()
  saveLoading.value = true
  try {
    await updateProfile(profileForm)
    ElMessage.success('资料已更新')
    await loadMe()
  } finally {
    saveLoading.value = false
  }
}

function resetProfile() {
  fillForm()
  ElMessage.info('已重置为当前资料')
}

async function handleChangePassword() {
  await pwdRef.value.validate()
  pwdLoading.value = true
  try {
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirmPassword = ''
    setTimeout(() => {
      userStore.clear()
      router.push('/login')
    }, 800)
  } finally {
    pwdLoading.value = false
  }
}

onMounted(loadMe)
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.profile-card {
  text-align: center;
}

.profile-avatar {
  background: #409eff;
  font-size: 32px;
  font-weight: 600;
}

.profile-name {
  font-size: 18px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 14px 0 4px;
}

.profile-account {
  font-size: 13px;
  color: #909399;
  margin: 0 0 12px;
}

.profile-tags {
  display: flex;
  gap: 6px;
  justify-content: center;
  flex-wrap: wrap;
}

.profile-info {
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.info-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}

.info-row span {
  color: #909399;
}

.info-row b {
  color: #303133;
  font-weight: 500;
  text-align: right;
  max-width: 60%;
  word-break: break-all;
}

.form-box {
  max-width: 520px;
  padding-top: 8px;
}
</style>

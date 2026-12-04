<template>
  <el-container class="layout">
    <!-- 侧边栏 -->
    <el-aside :width="collapse ? '64px' : '220px'" class="sidebar">
      <div class="logo">
        <el-icon :size="26" color="#409eff"><School /></el-icon>
        <span v-show="!collapse" class="logo-text">社团活动平台</span>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapse"
          :collapse-transition="false"
          background-color="#1f2d3d"
          text-color="#bfcbd9"
          active-text-color="#409eff"
          router
          unique-opened
        >
          <template v-for="group in menus" :key="group.title">
            <el-sub-menu v-if="group.children.length > 0" :index="group.title">
              <template #title>
                <el-icon><component :is="group.icon" /></el-icon>
                <span>{{ group.title }}</span>
              </template>
              <el-menu-item v-for="item in group.children" :key="item.path" :index="item.path">
                <el-icon><component :is="item.icon" /></el-icon>
                <template #title>{{ item.title }}</template>
              </el-menu-item>
            </el-sub-menu>
          </template>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <!-- 顶部栏 -->
      <el-header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" :size="20" @click="collapse = !collapse">
            <Fold v-if="!collapse" />
            <Expand v-else />
          </el-icon>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/activities' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="route.meta.title">{{ route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-tag v-if="userStore.isAdmin" type="danger" effect="plain" size="small">管理员</el-tag>
          <el-tag v-else-if="userStore.isLeader" type="warning" effect="plain" size="small">社团负责人</el-tag>
          <el-tag v-else type="success" effect="plain" size="small">学生</el-tag>

          <!-- 通知铃铛：未读数 > 99 显示 99+ -->
          <el-badge
            :value="noticeStore.unread.total"
            :max="99"
            :hidden="noticeStore.unread.total === 0"
            class="notice-bell"
          >
            <el-icon :size="19" class="bell-icon" @click="router.push('/notices/center')">
              <Bell />
            </el-icon>
          </el-badge>

          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-box">
              <el-avatar :size="30" :src="userStore.userInfo?.avatar || ''">
                {{ (userStore.displayName || 'U').slice(0, 1) }}
              </el-avatar>
              <span class="user-name">{{ userStore.displayName }}</span>
              <el-icon><CaretBottom /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon> 个人中心
                </el-dropdown-item>
                <el-dropdown-item command="password">
                  <el-icon><Lock /></el-icon> 修改密码
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon> 退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <!-- 内容区 -->
      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>

    <!-- 修改密码弹窗 -->
    <el-dialog v-model="pwdVisible" title="修改密码" width="420px" @closed="resetPwdForm">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="submitPwd">确定</el-button>
      </template>
    </el-dialog>

    <!-- 首页/进入系统后的一次性未读通知提醒弹窗 -->
    <NoticePopup ref="noticePopupRef" />
  </el-container>
</template>

<script setup>
import { ref, computed, reactive, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useNoticeStore } from '@/stores/notice'
import { changePassword } from '@/api/auth'
import NoticePopup from '@/components/NoticePopup.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const noticeStore = useNoticeStore()

const collapse = ref(false)
const noticePopupRef = ref()
const activeMenu = computed(() => route.path)

// ==================== 通知轮询与首页弹窗 ====================
onMounted(() => {
  // 未读数轮询（60 秒）
  noticeStore.poll()
  // 进入系统后自动弹一次未读提醒（组件内部用 sessionStorage 按天去重）
  noticePopupRef.value?.openOnce()
})

onBeforeUnmount(() => {
  noticeStore.stopPoll()
})

// ==================== 菜单（按角色过滤） ====================
const menus = computed(() => {
  const groups = [
    {
      title: '活动中心',
      icon: 'Calendar',
      children: [
        { path: '/activities', title: '活动广场', icon: 'Search' },
        { path: '/clubs', title: '社团风采', icon: 'OfficeBuilding' },
        { path: '/notices', title: '公告通知', icon: 'Bell' },
      ],
    },
    {
      title: '我的',
      icon: 'User',
      children: [
        { path: '/my/clubs', title: '我的社团', icon: 'OfficeBuilding' },
        { path: '/my/signups', title: '我的报名', icon: 'Tickets' },
        { path: '/my/checkins', title: '我的签到', icon: 'Location' },
        { path: '/my/comments', title: '我的评价', icon: 'ChatDotRound' },
        { path: '/my/profile', title: '个人中心', icon: 'Setting' },
      ],
    },
    {
      title: '社团管理',
      icon: 'Management',
      children: userStore.hasRole('LEADER', 'ADMIN')
        ? [
            // 「我负责的社团」只对非管理员的负责人展示，管理员统一走系统管理下的社团管理
            ...(userStore.isLeader && !userStore.isAdmin
              ? [{ path: '/leader/clubs', title: '我负责的社团', icon: 'OfficeBuilding' }]
              : []),
            { path: '/leader/activities', title: '我的活动', icon: 'List' },
            { path: '/leader/activities/create', title: '发布活动', icon: 'Plus' },
            { path: '/leader/checkin', title: '签到管理', icon: 'Location' },
            { path: '/leader/statistics', title: '活动统计', icon: 'DataAnalysis' },
          ]
        : [],
    },
    {
      // 独立一级模块：通知公告（通知中心全角色可见；公告管理仅管理员）
      title: '通知公告',
      icon: 'Bell',
      children: [
        { path: '/notices/center', title: '通知中心', icon: 'BellFilled' },
        ...(userStore.isAdmin
          ? [{ path: '/admin/notices', title: '公告管理', icon: 'Notification' }]
          : []),
      ],
    },
    {
      title: '系统管理',
      icon: 'Setting',
      children: userStore.isAdmin
        ? [
            { path: '/admin/dashboard', title: '数据看板', icon: 'Odometer' },
            { path: '/admin/audit', title: '活动审核', icon: 'Stamp' },
            { path: '/admin/users', title: '用户管理', icon: 'UserFilled' },
            { path: '/admin/roles', title: '角色权限', icon: 'Key' },
            { path: '/admin/clubs', title: '社团管理', icon: 'OfficeBuilding' },
            { path: '/admin/club-categories', title: '社团类型', icon: 'Files' },
            { path: '/admin/activity-categories', title: '活动分类', icon: 'Collection' },
            { path: '/admin/comments', title: '评价管理', icon: 'ChatLineSquare' },
            { path: '/admin/logs', title: '操作日志', icon: 'Document' },
            { path: '/admin/statistics', title: '统计分析', icon: 'TrendCharts' },
          ]
        : [],
    },
  ]
  return groups.filter((g) => g.children.length > 0)
})

// ==================== 用户操作 ====================
function handleCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/my/profile')
  } else if (cmd === 'password') {
    pwdVisible.value = true
  } else if (cmd === 'logout') {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消',
    })
      .then(async () => {
        await userStore.logout()
        ElMessage.success('已退出登录')
        router.replace('/login')
      })
      .catch(() => {})
  }
}

// ==================== 修改密码 ====================
const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdFormRef = ref()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 20, message: '密码长度 6-20 位', trigger: 'blur' },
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

function resetPwdForm() {
  pwdFormRef.value?.resetFields()
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
}

async function submitPwd() {
  const valid = await pwdFormRef.value.validate().catch(() => false)
  if (!valid) return
  pwdLoading.value = true
  try {
    await changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword,
    })
    ElMessage.success('密码修改成功，请重新登录')
    pwdVisible.value = false
    await userStore.logout()
    router.replace('/login')
  } finally {
    pwdLoading.value = false
  }
}
</script>

<style scoped>
.layout {
  height: 100vh;
}

.sidebar {
  background: #1f2d3d;
  transition: width 0.25s;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.logo {
  height: 60px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  flex-shrink: 0;
}

.logo-text {
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
}

.menu-scroll {
  flex: 1;
}

.sidebar :deep(.el-menu) {
  border-right: none;
}

.sidebar :deep(.el-menu-item),
.sidebar :deep(.el-sub-menu__title) {
  height: 48px;
  line-height: 48px;
}

.sidebar :deep(.el-menu-item.is-active) {
  background-color: rgba(64, 158, 255, 0.12);
  border-left: 3px solid #409eff;
}

.header {
  height: 60px;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);
  z-index: 10;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.collapse-btn {
  cursor: pointer;
  color: #5a5e66;
}

.collapse-btn:hover {
  color: #409eff;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.user-box {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 4px;
}

.user-box:hover {
  background: #f5f7fa;
}

/* 顶栏通知铃铛 */
.notice-bell {
  display: flex;
  align-items: center;
  cursor: pointer;
}

.notice-bell :deep(.el-badge__content) {
  border: none;
}

.bell-icon {
  color: #5a5e66;
  cursor: pointer;
  transition: color 0.2s;
}

.bell-icon:hover {
  color: #409eff;
}

.user-name {
  font-size: 14px;
  color: #303133;
  max-width: 100px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.main {
  background: #f5f7fa;
  padding: 0;
  overflow-y: auto;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.18s;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>

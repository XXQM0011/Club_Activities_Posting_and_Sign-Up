<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">用户管理</h2>
        <p class="page-sub">平台账号、角色与状态管理</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openDialog()">新增用户</el-button>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索账号/姓名/学号"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.roleCode" placeholder="全部角色" clearable style="width: 150px" @change="handleSearch">
          <el-option label="管理员" value="ADMIN" />
          <el-option label="社团负责人" value="LEADER" />
          <el-option label="学生" value="STUDENT" />
        </el-select>
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="handleSearch">
          <el-option label="启用" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="list" stripe style="width: 100%">
        <el-table-column label="用户" min-width="190">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="34" :src="row.avatar || ''">{{ (row.realName || row.username).slice(0, 1) }}</el-avatar>
              <div class="user-info">
                <div class="user-name">{{ row.realName || row.username }}</div>
                <div class="user-account">@{{ row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="studentNo" label="学号" width="140">
          <template #default="{ row }">{{ row.studentNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="学院/班级" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ [row.college, row.className].filter(Boolean).join(' / ') || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" width="150">
          <template #default="{ row }">
            <el-tag
              v-for="r in row.roleNames || row.roles || []"
              :key="r"
              size="small"
              :type="roleType(r)"
              effect="plain"
              class="mr-4"
            >
              {{ roleText(r) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              :disabled="row.id === userStore.userInfo?.userId"
              @change="(v) => handleStatus(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="lastLoginTime" label="最近登录" width="170" align="center">
          <template #default="{ row }">{{ row.lastLoginTime || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDialog(row)">编辑</el-button>
            <el-button link type="warning" size="small" @click="handleResetPwd(row)">重置密码</el-button>
            <el-button
              link
              type="danger"
              size="small"
              :disabled="row.id === userStore.userInfo?.userId"
              @click="handleDelete(row)"
            >
              删除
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑用户' : '新增用户'" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="账号" prop="username">
              <el-input v-model="form.username" placeholder="登录账号" :disabled="isEdit" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="真实姓名" prop="realName">
              <el-input v-model="form.realName" placeholder="真实姓名" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="学号">
              <el-input v-model="form.studentNo" placeholder="学号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="密码">
              <el-input
                v-model="form.password"
                :placeholder="isEdit ? '留空则不修改' : '默认 123456'"
                show-password
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender">
                <el-radio :value="1">男</el-radio>
                <el-radio :value="2">女</el-radio>
                <el-radio :value="0">保密</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号">
              <el-input v-model="form.phone" placeholder="手机号" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" placeholder="邮箱" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="学院">
              <el-input v-model="form.college" placeholder="如：信息工程学院" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="班级">
              <el-input v-model="form.className" placeholder="如：计科2021-1" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="专业">
          <el-input v-model="form.major" placeholder="如：计算机科学与技术" />
        </el-form-item>
        <el-form-item label="角色" prop="roles">
          <el-checkbox-group v-model="form.roles">
            <el-checkbox value="ADMIN">管理员</el-checkbox>
            <el-checkbox value="LEADER">社团负责人</el-checkbox>
            <el-checkbox value="STUDENT">学生</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import { pageUsers, saveUser, deleteUser, updateUserStatus, resetUserPassword } from '@/api/user'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  keyword: '',
  roleCode: null,
  status: null,
  current: 1,
  size: 10,
})

const form = reactive({
  id: null,
  username: '',
  password: '',
  realName: '',
  studentNo: '',
  gender: 0,
  phone: '',
  email: '',
  college: '',
  major: '',
  className: '',
  roles: ['STUDENT'],
  status: 1,
})

const isEdit = computed(() => !!form.id)

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  roles: [{ required: true, type: 'array', min: 1, message: '请至少选择一个角色', trigger: 'change' }],
}

function roleText(r) {
  return { ADMIN: '管理员', LEADER: '负责人', STUDENT: '学生' }[r] || r
}

function roleType(r) {
  return { ADMIN: 'danger', LEADER: 'warning', STUDENT: 'info' }[r] || 'info'
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageUsers(query)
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

function handleReset() {
  query.keyword = ''
  query.roleCode = null
  query.status = null
  handleSearch()
}

function openDialog(row) {
  dialogVisible.value = true
  if (row) {
    Object.assign(form, {
      id: row.id,
      username: row.username,
      password: '',
      realName: row.realName || '',
      studentNo: row.studentNo || '',
      gender: row.gender ?? 0,
      phone: row.phone || '',
      email: row.email || '',
      college: row.college || '',
      major: row.major || '',
      className: row.className || '',
      roles: [...(row.roles || [])],
      status: row.status ?? 1,
    })
  } else {
    Object.assign(form, {
      id: null,
      username: '',
      password: '',
      realName: '',
      studentNo: '',
      gender: 0,
      phone: '',
      email: '',
      college: '',
      major: '',
      className: '',
      roles: ['STUDENT'],
      status: 1,
    })
  }
}

async function handleSave() {
  await formRef.value.validate()
  saving.value = true
  try {
    await saveUser({ ...form })
    ElMessage.success(isEdit.value ? '已保存' : '用户已创建，初始密码为 123456')
    dialogVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function handleStatus(row, val) {
  const status = val ? 1 : 0
  await updateUserStatus(row.id, status)
  ElMessage.success(status === 1 ? '已启用' : '已禁用')
  await loadData()
}

async function handleResetPwd(row) {
  await ElMessageBox.confirm(`确定重置「${row.realName || row.username}」的密码吗？`, '重置密码', {
    type: 'warning',
  })
  const res = await resetUserPassword(row.id)
  ElMessageBox.alert(`新密码为：${res.data || '123456'}`, '重置成功', { type: 'success' })
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除用户「${row.realName || row.username}」吗？`, '提示', { type: 'warning' })
  await deleteUser(row.id)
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

.filter-card {
  padding: 16px 20px;
  margin-bottom: 16px;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-info {
  min-width: 0;
}

.user-name {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.user-account {
  font-size: 12px;
  color: #909399;
}

.mr-4 {
  margin-right: 4px;
}
</style>

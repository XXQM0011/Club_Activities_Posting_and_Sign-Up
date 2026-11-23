<template>
  <div v-loading="loading" class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">角色权限</h2>
        <p class="page-sub">维护系统角色与功能权限分配</p>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :md="7">
        <div class="page-card">
          <h3 class="card-title">角色列表</h3>
          <div class="role-list">
            <div
              v-for="r in roles"
              :key="r.id"
              class="role-item"
              :class="{ active: currentRole?.id === r.id }"
              @click="selectRole(r)"
            >
              <div class="role-icon" :class="r.roleCode.toLowerCase()">
                <el-icon><component :is="roleIcon(r.roleCode)" /></el-icon>
              </div>
              <div class="role-main">
                <div class="role-name">{{ r.roleName }}</div>
                <div class="role-code">{{ r.roleCode }}</div>
              </div>
              <el-tag size="small" effect="plain">{{ (r.permissionIds || []).length }} 权限</el-tag>
            </div>
          </div>
        </div>
      </el-col>

      <el-col :xs="24" :md="17">
        <div class="page-card">
          <div class="perm-header">
            <div>
              <h3 class="card-title">权限分配 - {{ currentRole?.roleName || '请选择角色' }}</h3>
              <p class="card-sub">
                {{ currentRole?.description || '为选中角色勾选可访问的功能权限' }}
              </p>
            </div>
            <div class="perm-actions">
              <el-checkbox
                v-model="checkAll"
                :indeterminate="isIndeterminate"
                :disabled="isAdminRole"
                @change="handleCheckAll"
              >
                全选
              </el-checkbox>
              <el-button
                type="primary"
                :loading="saving"
                :disabled="isAdminRole || !currentRole"
                @click="handleSave"
              >
                保存权限
              </el-button>
            </div>
          </div>

          <el-alert v-if="isAdminRole" type="info" :closable="false" show-icon class="mb-14">
            管理员角色默认拥有全部权限，不可修改。
          </el-alert>

          <div v-for="group in permGroups" :key="group.parentId" class="perm-group">
            <div class="group-title">
              <el-icon><Menu /></el-icon>
              {{ group.parentName }}
            </div>
            <el-checkbox-group v-model="selectedPerms" :disabled="isAdminRole" class="perm-items">
              <el-checkbox v-for="p in group.children" :key="p.id" :value="p.id" class="perm-item">
                <span class="perm-name">{{ p.permName }}</span>
                <span class="perm-code">{{ p.permCode }}</span>
              </el-checkbox>
            </el-checkbox-group>
          </div>

          <el-empty v-if="permGroups.length === 0" description="暂无权限数据" :image-size="70" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Menu, User, UserFilled, Star } from '@element-plus/icons-vue'
import { listRoles, listPermissions, updateRolePermissions } from '@/api/user'

const loading = ref(false)
const saving = ref(false)
const roles = ref([])
const permissions = ref([])
const currentRole = ref(null)
const selectedPerms = ref([])
const checkAll = ref(false)

const isAdminRole = computed(() => currentRole.value?.roleCode === 'ADMIN')

const isIndeterminate = computed(() => {
  const total = permissions.value.length
  const checked = selectedPerms.value.length
  return checked > 0 && checked < total
})

const permGroups = computed(() => {
  const list = permissions.value
  // 无父子层级（全部 parentId 为 0）时，按「功能」平铺展示，避免整块空白
  const hasHierarchy = list.some((p) => p.parentId && p.parentId !== 0)
  if (!hasHierarchy) {
    return [{
      parentId: 0,
      parentName: '功能权限',
      children: list.filter((p) => p.permType !== 1),
    }]
  }
  const tops = list.filter((p) => !p.parentId || p.parentId === 0)
  return tops.map((t) => ({
    parentId: t.id,
    parentName: t.permName,
    children: list.filter((p) => p.parentId === t.id),
  })).filter((g) => g.children.length > 0)
})

function roleIcon(code) {
  if (code === 'ADMIN') return Star
  if (code === 'LEADER') return UserFilled
  return User
}

function selectRole(r) {
  currentRole.value = r
  selectedPerms.value = [...(r.permissionIds || [])]
}

watch(selectedPerms, () => {
  checkAll.value = permissions.value.length > 0 && selectedPerms.value.length === permissions.value.length
})

function handleCheckAll(val) {
  selectedPerms.value = val ? permissions.value.map((p) => p.id) : []
}

async function loadAll() {
  loading.value = true
  try {
    const [roleRes, permRes] = await Promise.all([listRoles(), listPermissions()])
    roles.value = roleRes.data || []
    permissions.value = permRes.data || []
    if (roles.value.length > 0 && !currentRole.value) {
      selectRole(roles.value[0])
    }
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  if (!currentRole.value) return
  saving.value = true
  try {
    await updateRolePermissions(currentRole.value.id, selectedPerms.value)
    ElMessage.success('权限已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  margin: 0 0 6px;
}

.card-sub {
  font-size: 13px;
  color: #909399;
  margin: 0;
}

.role-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 14px;
}

.role-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 8px;
  border: 1px solid #ebeef5;
  cursor: pointer;
  transition: all 0.2s;
}

.role-item:hover {
  border-color: #c6e2ff;
  background: #f5f9ff;
}

.role-item.active {
  border-color: #409eff;
  background: #ecf5ff;
}

.role-icon {
  width: 38px;
  height: 38px;
  border-radius: 9px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  flex-shrink: 0;
  background: #f4f4f5;
  color: #909399;
}

.role-icon.admin {
  background: #fef0f0;
  color: #f56c6c;
}

.role-icon.leader {
  background: #fdf6ec;
  color: #e6a23c;
}

.role-icon.student {
  background: #ecf5ff;
  color: #409eff;
}

.role-main {
  flex: 1;
  min-width: 0;
}

.role-name {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.role-code {
  font-size: 12px;
  color: #c0c4cc;
}

.perm-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f0f2f5;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.perm-actions {
  display: flex;
  align-items: center;
  gap: 16px;
}

.mb-14 {
  margin-bottom: 14px;
}

.perm-group {
  margin-bottom: 20px;
}

.group-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 10px;
  padding-left: 2px;
}

.perm-items {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 10px;
  padding-left: 12px;
}

.perm-item {
  margin-right: 0;
  height: auto;
  display: flex;
  align-items: center;
}

.perm-name {
  font-size: 13px;
  color: #303133;
  margin-right: 6px;
}

.perm-code {
  font-size: 11px;
  color: #c0c4cc;
  font-family: Consolas, Monaco, monospace;
}
</style>

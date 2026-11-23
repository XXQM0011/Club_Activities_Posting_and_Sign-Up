<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">社团管理</h2>
        <p class="page-sub">维护社团档案、负责人与成员，共 {{ total }} 个社团</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openDialog()">新增社团</el-button>
    </div>

    <div class="page-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索社团名称"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select
          v-model="query.categoryId"
          placeholder="全部类型"
          clearable
          style="width: 160px"
          @change="handleSearch"
        >
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-select
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 130px"
          @change="handleSearch"
        >
          <el-option label="正常" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
        <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
      </div>

      <el-table v-loading="loading" :data="list" stripe>
        <el-table-column label="社团" min-width="260">
          <template #default="{ row }">
            <div class="club-cell">
              <img v-if="row.logo" :src="row.logo" class="club-logo" />
              <div v-else class="club-logo club-logo-ph">{{ (row.name || '社')[0] }}</div>
              <div class="club-info">
                <div class="club-name ellipsis">{{ row.name }}</div>
                <div class="club-intro ellipsis">{{ row.intro || '暂无简介' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="类型" width="120" align="center" />
        <el-table-column prop="presidentName" label="负责人" width="110" align="center">
          <template #default="{ row }">{{ row.presidentName || '未指定' }}</template>
        </el-table-column>
        <el-table-column prop="memberCount" label="成员" width="90" align="center" />
        <el-table-column prop="activityCount" label="活动" width="90" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="plain">
              {{ row.status === 1 ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="165" align="center" />
        <el-table-column label="操作" width="220" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openMembers(row)">成员</el-button>
            <el-button link type="primary" size="small" @click="openDialog(row)">编辑</el-button>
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

    <!-- 新增/编辑 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑社团' : '新增社团'" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="社团名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入社团名称" maxlength="100" show-word-limit />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="社团类型" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="请选择" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">正常</el-radio>
                <el-radio :value="0">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="负责人">
          <el-select
            v-model="form.presidentId"
            placeholder="请选择负责人（将自动授予社团负责人角色）"
            filterable
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="u in users"
              :key="u.id"
              :label="`${u.realName || u.username}（${u.username}）`"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="社团 Logo">
          <div class="upload-row">
            <el-upload
              :show-file-list="false"
              :http-request="handleLogoUpload"
              accept="image/*"
            >
              <img v-if="form.logo" :src="form.logo" class="logo-preview" />
              <div v-else class="logo-uploader">
                <el-icon><Plus /></el-icon>
              </div>
            </el-upload>
            <span class="upload-tip">支持 jpg/png/webp，建议正方形</span>
          </div>
        </el-form-item>
        <el-form-item label="社团简介">
          <el-input
            v-model="form.intro"
            type="textarea"
            :rows="4"
            maxlength="2000"
            show-word-limit
            placeholder="请输入社团简介"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 成员抽屉 -->
    <el-drawer v-model="memberVisible" :title="`${currentClub?.name || ''} - 成员列表`" size="560px">
      <el-table v-loading="memberLoading" :data="members" size="small">
        <el-table-column label="成员" min-width="180">
          <template #default="{ row }">
            <div class="member-cell">
              <el-avatar :size="30" :src="row.avatar">{{ (row.realName || 'U')[0] }}</el-avatar>
              <div>
                <div class="member-name">{{ row.realName || row.username }}</div>
                <div class="member-sub">{{ row.studentNo || row.username }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 2 ? 'warning' : 'info'" size="small" effect="plain">
              {{ row.role === 2 ? '负责人' : '成员' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="college" label="学院" width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button link type="danger" size="small" @click="handleRemoveMember(row)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import {
  pageClubs, getClub, createClub, updateClub, deleteClub,
  listClubCategories, listClubMembers, removeClubMember,
} from '@/api/club'
import { pageUsers } from '@/api/user'
import { uploadFile } from '@/api/stat'

const loading = ref(false)
const saving = ref(false)
const memberLoading = ref(false)
const list = ref([])
const total = ref(0)
const categories = ref([])
const users = ref([])
const dialogVisible = ref(false)
const memberVisible = ref(false)
const members = ref([])
const currentClub = ref(null)
const formRef = ref()

const query = reactive({
  keyword: '',
  categoryId: null,
  status: null,
  current: 1,
  size: 10,
})

const form = reactive({
  id: null,
  name: '',
  categoryId: null,
  logo: '',
  intro: '',
  presidentId: null,
  status: 1,
})

const isEdit = computed(() => !!form.id)

const rules = {
  name: [{ required: true, message: '请输入社团名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择社团类型', trigger: 'change' }],
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageClubs(query)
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

function resetQuery() {
  Object.assign(query, { keyword: '', categoryId: null, status: null, current: 1 })
  loadData()
}

async function openDialog(row) {
  dialogVisible.value = true
  if (row) {
    const res = await getClub(row.id)
    const d = res.data || {}
    Object.assign(form, {
      id: d.id,
      name: d.name,
      categoryId: d.categoryId,
      logo: d.logo || '',
      intro: d.intro || '',
      presidentId: d.presidentId || null,
      status: d.status ?? 1,
    })
  } else {
    Object.assign(form, {
      id: null, name: '', categoryId: null, logo: '', intro: '', presidentId: null, status: 1,
    })
  }
}

async function handleLogoUpload({ file }) {
  const res = await uploadFile(file, 'club')
  form.logo = res.data?.url || ''
  ElMessage.success('Logo 上传成功')
}

async function handleSave() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form }
    if (payload.id) await updateClub(payload)
    else await createClub(payload)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除社团「${row.name}」吗？该操作不可恢复。`, '提示', {
    type: 'warning',
  })
  await deleteClub(row.id)
  ElMessage.success('已删除')
  await loadData()
}

async function openMembers(row) {
  currentClub.value = row
  memberVisible.value = true
  memberLoading.value = true
  try {
    const res = await listClubMembers(row.id)
    members.value = res.data || []
  } finally {
    memberLoading.value = false
  }
}

async function handleRemoveMember(row) {
  await ElMessageBox.confirm(`确定将「${row.realName || row.username}」移出社团吗？`, '提示', {
    type: 'warning',
  })
  await removeClubMember(currentClub.value.id, row.userId)
  ElMessage.success('已移除')
  await openMembers(currentClub.value)
}

onMounted(async () => {
  const [catRes, userRes] = await Promise.all([
    listClubCategories(),
    pageUsers({ current: 1, size: 200 }).catch(() => ({ data: { records: [] } })),
  ])
  categories.value = catRes.data || []
  users.value = userRes.data?.records || []
  if (categories.value.length === 0) {
    ElMessage.warning('请先在「社团类型」中新增类型')
  }
  loadData()
})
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

.club-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.club-logo {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  object-fit: cover;
  flex-shrink: 0;
}

.club-logo-ph {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e0eaff, #c6e2ff);
  color: #409eff;
  font-weight: 700;
  font-size: 17px;
}

.club-info {
  min-width: 0;
  flex: 1;
}

.club-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  margin-bottom: 3px;
}

.club-intro {
  font-size: 12px;
  color: #909399;
}

.upload-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo-preview {
  width: 80px;
  height: 80px;
  border-radius: 10px;
  object-fit: cover;
  border: 1px solid #dcdfe6;
}

.logo-uploader {
  width: 80px;
  height: 80px;
  border-radius: 10px;
  border: 1px dashed #dcdfe6;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #8c939d;
  cursor: pointer;
  transition: border-color 0.2s;
}

.logo-uploader:hover {
  border-color: #409eff;
  color: #409eff;
}

.upload-tip {
  font-size: 12px;
  color: #909399;
}

.member-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.member-name {
  font-size: 13px;
  color: #303133;
}

.member-sub {
  font-size: 12px;
  color: #909399;
}
</style>

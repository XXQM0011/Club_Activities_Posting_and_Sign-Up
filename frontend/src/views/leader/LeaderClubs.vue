<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">{{ isAdmin ? '社团管理' : '我负责的社团' }}</h2>
        <p class="page-sub">
          {{
            isAdmin
              ? '管理员可查看并维护全部社团'
              : '这里只显示您担任负责人的社团，可维护社团资料与成员'
          }}，共 {{ total }} 个
        </p>
      </div>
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

      <el-table
        v-loading="loading"
        :data="list"
        stripe
        empty-text="您目前还不是任何社团的负责人"
      >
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
            <el-button link type="success" size="small" @click="$router.push(`/clubs/${row.id}`)">
              查看
            </el-button>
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

    <!-- 编辑社团（负责人只能改基础资料） -->
    <el-dialog v-model="dialogVisible" title="编辑社团资料" width="620px" destroy-on-close>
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
              <el-tag :type="form.status === 1 ? 'success' : 'info'" effect="plain">
                {{ form.status === 1 ? '正常' : '停用' }}
              </el-tag>
              <span class="form-tip">由管理员维护</span>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="负责人">
          <el-input :model-value="form.presidentName || '未指定'" disabled />
        </el-form-item>
        <el-form-item label="社团 Logo">
          <div class="upload-row">
            <el-upload :show-file-list="false" :http-request="handleLogoUpload" accept="image/*">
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

    <!-- 成员 / 入社申请抽屉 -->
    <el-drawer v-model="memberVisible" :title="`${currentClub?.name || ''} - 成员与申请`" size="620px">
      <el-tabs v-model="drawerTab" @tab-change="handleDrawerTabChange">
        <!-- 成员管理（原有表格） -->
        <el-tab-pane label="成员管理" name="members">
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
                <el-button
                  v-if="row.role !== 2"
                  link
                  type="danger"
                  size="small"
                  @click="handleRemoveMember(row)"
                >
                  移除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 入社申请（待审核列表） -->
        <el-tab-pane name="applies">
          <template #label>
            <span class="tab-with-badge">
              入社申请
              <el-badge v-if="pendingApplyCount > 0" :value="pendingApplyCount" :max="99" type="danger" />
            </span>
          </template>
          <el-table v-loading="applyLoading" :data="applies" size="small" empty-text="暂无待审核的入社申请">
            <el-table-column type="expand" width="34">
              <template #default="{ row }">
                <div class="apply-detail">
                  <p v-if="row.applyRemark"><b>申请理由：</b>{{ row.applyRemark }}</p>
                  <p v-else class="muted">未填写申请理由</p>
                  <p v-if="row.auditRemark"><b>审核意见：</b>{{ row.auditRemark }}</p>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="姓名" width="100">
              <template #default="{ row }">{{ row.realName || row.username }}</template>
            </el-table-column>
            <el-table-column prop="studentNo" label="学号" width="120" />
            <el-table-column prop="college" label="学院" min-width="130" show-overflow-tooltip />
            <el-table-column prop="createTime" label="申请时间" width="160" />
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="applyStatusType(row.status)" size="small" effect="plain">
                  {{ row.statusText || applyStatusText(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="120" align="center">
              <template #default="{ row }">
                <template v-if="row.status === 0">
                  <el-button link type="success" size="small" @click="handleAudit(row, 1)">通过</el-button>
                  <el-button link type="danger" size="small" @click="handleAudit(row, 2)">拒绝</el-button>
                </template>
                <span v-else class="done-text">已处理</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="drawer-pagination">
            <el-pagination
              v-model:current-page="applyQuery.current"
              v-model:page-size="applyQuery.size"
              :page-sizes="[10, 20, 50]"
              :total="applyTotal"
              layout="total, prev, pager, next"
              small
              background
              @size-change="loadApplies"
              @current-change="loadApplies"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import {
  pageClubs, getClub, updateClub,
  listClubCategories, listClubMembers, removeClubMember,
  applyPage, auditApply, clubApplyCount,
} from '@/api/club'
import { uploadFile } from '@/api/stat'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const isAdmin = computed(() => userStore.isAdmin)

const loading = ref(false)
const saving = ref(false)
const memberLoading = ref(false)
const list = ref([])
const total = ref(0)
const categories = ref([])
const dialogVisible = ref(false)
const memberVisible = ref(false)
const members = ref([])
const currentClub = ref(null)
const formRef = ref()

// ==================== 入社申请 ====================
const drawerTab = ref('members')
const applies = ref([])
const applyTotal = ref(0)
const applyLoading = ref(false)
const pendingApplyCount = ref(0)

const applyQuery = reactive({
  status: 0,
  current: 1,
  size: 10,
})

const query = reactive({
  keyword: '',
  categoryId: null,
  status: null,
  // 关键：只查自己负责的社团
  mine: true,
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
  presidentName: '',
  status: 1,
})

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
  const res = await getClub(row.id)
  const d = res.data || {}
  Object.assign(form, {
    id: d.id,
    name: d.name,
    categoryId: d.categoryId,
    logo: d.logo || '',
    intro: d.intro || '',
    presidentId: d.presidentId || null,
    presidentName: d.presidentName || '',
    status: d.status ?? 1,
  })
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
    // 不提交 presidentId / status，后端也只认基础资料
    await updateClub({
      id: form.id,
      name: form.name,
      categoryId: form.categoryId,
      logo: form.logo,
      intro: form.intro,
    })
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

// 打开抽屉：默认展示成员管理
async function openMembers(row, tab = 'members') {
  currentClub.value = row
  drawerTab.value = tab
  memberVisible.value = true
  await Promise.all([loadMembers(), loadPendingCount(), tab === 'applies' ? loadApplies() : Promise.resolve()])
}

async function loadMembers() {
  if (!currentClub.value) return
  memberLoading.value = true
  try {
    const res = await listClubMembers(currentClub.value.id)
    members.value = res.data || []
  } finally {
    memberLoading.value = false
  }
}

// 待审核申请数（tab 徽标）
async function loadPendingCount() {
  if (!currentClub.value) return
  try {
    const res = await clubApplyCount(currentClub.value.id, 0)
    pendingApplyCount.value = Number(res.data || 0)
  } catch {
    pendingApplyCount.value = 0
  }
}

// 入社申请列表
async function loadApplies() {
  if (!currentClub.value) return
  applyLoading.value = true
  try {
    const res = await applyPage({
      clubId: currentClub.value.id,
      status: applyQuery.status,
      current: applyQuery.current,
      size: applyQuery.size,
    })
    applies.value = res.data?.records || []
    applyTotal.value = res.data?.total || 0
  } catch {
    applies.value = []
    applyTotal.value = 0
  } finally {
    applyLoading.value = false
  }
}

function handleDrawerTabChange(name) {
  if (name === 'applies') {
    applyQuery.current = 1
    loadApplies()
    loadPendingCount()
  }
}

function applyStatusText(status) {
  return { 0: '待审核', 1: '已通过', 2: '已拒绝' }[status] || '未知'
}

function applyStatusType(status) {
  return { 0: 'warning', 1: 'success', 2: 'danger' }[status] || 'info'
}

// 审核：通过直接确认，拒绝必须填写原因
async function handleAudit(row, result) {
  let remark = ''
  if (result === 2) {
    try {
      const { value } = await ElMessageBox.prompt(
        `请填写拒绝「${row.realName || row.username}」的入社申请的原因`,
        '拒绝申请',
        {
          confirmButtonText: '确定拒绝',
          cancelButtonText: '取消',
          inputType: 'textarea',
          inputPlaceholder: '拒绝原因（必填）',
          inputValidator: (v) => (v && v.trim() ? true : '拒绝时必须填写原因'),
        },
      )
      remark = (value || '').trim()
      if (!remark) return
    } catch {
      // 用户取消
      return
    }
  } else {
    const ok = await ElMessageBox.confirm(
      `确定通过「${row.realName || row.username}」的入社申请吗？`,
      '通过申请',
      { type: 'warning' },
    ).catch(() => false)
    if (!ok) return
  }

  try {
    await auditApply(row.id, { result, remark })
    ElMessage.success(result === 1 ? '已通过' : '已拒绝')
    await Promise.all([loadApplies(), loadPendingCount(), loadMembers()])
    await loadData()
  } catch {
    // 错误提示已由 axios 拦截器统一处理
  }
}

async function handleRemoveMember(row) {
  await ElMessageBox.confirm(`确定将「${row.realName || row.username}」移出社团吗？`, '提示', {
    type: 'warning',
  })
  await removeClubMember(currentClub.value.id, row.userId)
  ElMessage.success('已移除')
  await loadMembers()
}

// 通知跳转：/leader/clubs?applyClubId={clubId} 自动打开抽屉并切到入社申请 tab
async function handleApplyJump() {
  const applyClubId = route.query.applyClubId
  if (!applyClubId) return
  let row = list.value.find((c) => String(c.id) === String(applyClubId))
  if (!row) {
    // 不在当前页时单独拉一次社团详情兜底
    try {
      const res = await getClub(applyClubId)
      row = res.data
    } catch {
      return
    }
  }
  if (!row) return
  // 清理 URL 参数，避免刷新重复打开
  router.replace({ path: '/leader/clubs' })
  await openMembers(row, 'applies')
}

// 抽屉之外的快捷入口：其他页面跳转带参数时也能响应
watch(
  () => route.query.applyClubId,
  () => handleApplyJump(),
)

onMounted(async () => {
  const catRes = await listClubCategories().catch(() => ({ data: [] }))
  categories.value = catRes.data || []
  await loadData()
  handleApplyJump()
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

.form-tip {
  margin-left: 10px;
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

/* 入社申请 tab */
.tab-with-badge {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.tab-with-badge :deep(.el-badge__content) {
  transform: scale(0.85);
}

.done-text {
  font-size: 12px;
  color: #c0c4cc;
}

.apply-detail {
  padding: 4px 12px 10px 46px;
  font-size: 13px;
  color: #606266;
  line-height: 1.8;
}

.apply-detail p {
  margin: 2px 0;
}

.apply-detail .muted {
  color: #a8abb2;
}

.drawer-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>

<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2 class="page-title">公告管理</h2>
        <p class="page-sub">发布与维护系统公告、社团通知</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openDialog()">发布公告</el-button>
    </div>

    <div class="page-card filter-card">
      <div class="filter-row">
        <el-input
          v-model="query.keyword"
          placeholder="搜索公告标题"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="query.type" placeholder="全部类型" clearable style="width: 150px" @change="handleSearch">
          <el-option label="系统公告" :value="1" />
          <el-option label="社团通知" :value="2" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">搜索</el-button>
      </div>
    </div>

    <div class="page-card">
      <el-table v-loading="loading" :data="list" stripe style="width: 100%">
        <el-table-column label="标题" min-width="280">
          <template #default="{ row }">
            <div class="title-cell">
              <el-tag v-if="row.isTop === 1" type="danger" size="small" effect="dark">置顶</el-tag>
              <span class="notice-title">{{ row.title }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'primary' : 'success'" size="small" effect="plain">
              {{ row.typeText || (row.type === 1 ? '系统公告' : '社团通知') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="clubName" label="所属社团" width="160">
          <template #default="{ row }">{{ row.clubName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="publisherName" label="发布人" width="120" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status" kind="notice" size="small" />
          </template>
        </el-table-column>
        <el-table-column prop="viewCount" label="浏览" width="90" align="center" />
        <el-table-column prop="publishTime" label="发布时间" width="170" align="center">
          <template #default="{ row }">{{ row.publishTime || row.createTime }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDialog(row)">编辑</el-button>
            <el-button link type="primary" size="small" @click="$router.push(`/notices/${row.id}`)">查看</el-button>
            <el-button link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑公告' : '发布公告'" width="760px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="公告标题" prop="title">
          <el-input v-model="form.title" placeholder="请输入公告标题" maxlength="150" show-word-limit />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="公告类型" prop="type">
              <el-radio-group v-model="form.type">
                <el-radio :value="1">系统公告</el-radio>
                <el-radio :value="2">社团通知</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否置顶">
              <el-switch v-model="form.isTopBool" active-text="置顶" inactive-text="普通" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item v-if="form.type === 2" label="所属社团" prop="clubId">
          <el-select v-model="form.clubId" placeholder="请选择社团" style="width: 100%">
            <el-option v-for="c in clubs" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容" prop="content">
          <RichEditor v-model="form.content" height="300px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">立即发布</el-radio>
            <el-radio :value="0">存为草稿</el-radio>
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
import { Plus, Search } from '@element-plus/icons-vue'
import { pageNotices, saveNotice, deleteNotice, getNotice } from '@/api/notice'
import { listClubs } from '@/api/club'
import RichEditor from '@/components/RichEditor.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const clubs = ref([])
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  keyword: '',
  type: null,
  current: 1,
  size: 10,
})

const form = reactive({
  id: null,
  title: '',
  content: '',
  type: 1,
  clubId: null,
  isTopBool: false,
  status: 1,
})

const isEdit = computed(() => !!form.id)

const rules = {
  title: [{ required: true, message: '请输入公告标题', trigger: 'blur' }],
  type: [{ required: true, message: '请选择公告类型', trigger: 'change' }],
  content: [{ required: true, message: '请输入公告内容', trigger: 'blur' }],
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageNotices(query)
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

async function openDialog(row) {
  dialogVisible.value = true
  if (row) {
    const res = await getNotice(row.id)
    const d = res.data || {}
    Object.assign(form, {
      id: d.id,
      title: d.title,
      content: d.content || '',
      type: d.type ?? 1,
      clubId: d.clubId || null,
      isTopBool: d.isTop === 1,
      status: d.status ?? 1,
    })
  } else {
    Object.assign(form, {
      id: null,
      title: '',
      content: '',
      type: 1,
      clubId: null,
      isTopBool: false,
      status: 1,
    })
  }
}

async function handleSave() {
  await formRef.value.validate()
  if (form.type === 2 && !form.clubId) {
    ElMessage.warning('社团通知必须选择所属社团')
    return
  }
  saving.value = true
  try {
    await saveNotice({
      id: form.id,
      title: form.title,
      content: form.content,
      type: form.type,
      clubId: form.type === 2 ? form.clubId : null,
      isTop: form.isTopBool ? 1 : 0,
      status: form.status,
    })
    // 系统公告发布时后端会群发校级通知，这里给用户一个明确提示
    if (form.type === 1 && form.status === 1) {
      ElMessage.success('已保存，已同步推送为校级通知')
    } else {
      ElMessage.success('已保存')
    }
    dialogVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除公告「${row.title}」吗？`, '提示', { type: 'warning' })
  await deleteNotice(row.id)
  ElMessage.success('已删除')
  await loadData()
}

onMounted(async () => {
  const res = await listClubs()
  clubs.value = res.data || []
  loadData()
})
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

.title-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.notice-title {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
}
</style>

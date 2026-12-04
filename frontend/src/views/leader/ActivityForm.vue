<template>
  <div v-loading="loading" class="page-container">
    <el-page-header class="back-bar" @back="$router.push('/leader/activities')">
      <template #content>
        <span class="page-title">{{ isEdit ? '编辑活动' : '创建活动' }}</span>
      </template>
    </el-page-header>

    <div class="page-card">
      <el-alert v-if="isEdit && form.status === 2 && rejectRemark" type="warning" :closable="false" show-icon class="mb-16">
        <template #title>该活动被驳回，原因：{{ rejectRemark }}</template>
        <div v-if="auditMeta" class="reject-meta">{{ auditMeta }}</div>
        修改后可重新提交审核。
      </el-alert>

      <el-alert v-if="isEdit && isDenied" type="error" :closable="false" show-icon class="mb-16">
        <template #title>该活动已被审核不通过：{{ rejectRemark }}</template>
        <div v-if="auditMeta" class="reject-meta">{{ auditMeta }}</div>
        审核不通过是终态，不能再修改或重新提交，如需办活动请另行创建。
      </el-alert>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="activity-form">
        <el-divider content-position="left">基本信息</el-divider>

        <el-form-item label="活动标题" prop="title">
          <el-input v-model="form.title" placeholder="请输入活动标题（不超过 150 字）" maxlength="150" show-word-limit />
        </el-form-item>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="主办社团" prop="clubId">
              <el-select v-model="form.clubId" placeholder="请选择主办社团" style="width: 100%" :disabled="isEdit">
                <el-option v-for="c in clubOptions" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="活动分类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="请选择活动分类" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="活动封面">
          <el-upload
            class="cover-uploader"
            :show-file-list="false"
            :http-request="handleCoverUpload"
            accept="image/*"
          >
            <img v-if="form.cover" :src="form.cover" class="cover-preview" alt="封面" />
            <div v-else class="cover-upload-btn">
              <el-icon><Plus /></el-icon>
              <span>上传封面</span>
            </div>
          </el-upload>
          <div class="upload-tip">建议尺寸 750×400，支持 jpg/png，不超过 10MB</div>
        </el-form-item>

        <el-form-item label="活动地点">
          <el-input v-model="form.location" placeholder="如：图书馆三楼报告厅" maxlength="200" />
        </el-form-item>

        <el-form-item label="活动摘要">
          <el-input
            v-model="form.summary"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="一句话概括活动亮点，展示在列表卡片中"
          />
        </el-form-item>

        <el-divider content-position="left">时间安排</el-divider>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="报名开始" prop="signupStartTime">
              <el-date-picker
                v-model="form.signupStartTime"
                type="datetime"
                placeholder="选择报名开始时间"
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报名截止" prop="signupEndTime">
              <el-date-picker
                v-model="form.signupEndTime"
                type="datetime"
                placeholder="选择报名截止时间"
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="活动开始" prop="startTime">
              <el-date-picker
                v-model="form.startTime"
                type="datetime"
                placeholder="选择活动开始时间"
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="活动结束" prop="endTime">
              <el-date-picker
                v-model="form.endTime"
                type="datetime"
                placeholder="选择活动结束时间"
                format="YYYY-MM-DD HH:mm:ss"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">报名设置</el-divider>

        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="人数上限" prop="capacity">
              <el-input-number v-model="form.capacity" :min="1" :max="100000" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="报名审核">
              <el-radio-group v-model="form.needAudit">
                <el-radio :value="0">无需审核</el-radio>
                <el-radio :value="1">需要审核</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="活动详情">
          <RichEditor v-model="form.content" height="380px" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" :disabled="isDenied" @click="handleSave(true)">保存并提交审核</el-button>
          <el-button :loading="saving" :disabled="isDenied" @click="handleSave(false)">保存草稿</el-button>
          <el-button @click="$router.push('/leader/activities')">取消</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getActivity, createActivity, updateActivity, listActivityCategories } from '@/api/activity'
import { myClubs } from '@/api/club'
import { uploadFile } from '@/api/stat'
import RichEditor from '@/components/RichEditor.vue'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const submitting = ref(false)
const categories = ref([])
const clubOptions = ref([])
const rejectRemark = ref('')
const auditMeta = ref('')
const formRef = ref()

const isEdit = computed(() => !!route.params.id)
// 审核不通过（status=7）是终态：禁止编辑与重新提交
const isDenied = computed(() => isEdit.value && form.status === 7)

const form = reactive({
  id: null,
  title: '',
  cover: '',
  categoryId: null,
  clubId: null,
  summary: '',
  content: '',
  location: '',
  startTime: '',
  endTime: '',
  signupStartTime: '',
  signupEndTime: '',
  capacity: 50,
  needAudit: 0,
  status: null,
})

const rules = {
  title: [{ required: true, message: '请输入活动标题', trigger: 'blur' }],
  clubId: [{ required: true, message: '请选择主办社团', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择活动分类', trigger: 'change' }],
  capacity: [{ required: true, message: '请填写人数上限', trigger: 'blur' }],
  signupStartTime: [{ required: true, message: '请选择报名开始时间', trigger: 'change' }],
  signupEndTime: [{ required: true, message: '请选择报名截止时间', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择活动开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择活动结束时间', trigger: 'change' }],
}

function validateTime() {
  const { signupStartTime, signupEndTime, startTime, endTime } = form
  const toMs = (s) => (s ? new Date(s.replace(/-/g, '/')).getTime() : 0)
  if (toMs(startTime) >= toMs(endTime)) {
    ElMessage.warning('活动开始时间必须早于结束时间')
    return false
  }
  if (toMs(signupStartTime) >= toMs(signupEndTime)) {
    ElMessage.warning('报名开始时间必须早于报名截止时间')
    return false
  }
  if (toMs(signupEndTime) > toMs(startTime)) {
    ElMessage.warning('报名截止时间不能晚于活动开始时间')
    return false
  }
  return true
}

async function handleCoverUpload({ file }) {
  try {
    const res = await uploadFile(file, 'activity')
    if (res.data?.url) {
      form.cover = res.data.url
      ElMessage.success('封面已上传')
    }
  } catch (e) {
    ElMessage.error('封面上传失败')
  }
}

async function loadOptions() {
  const [catRes, clubRes] = await Promise.all([listActivityCategories(), myClubs()])
  categories.value = catRes.data || []
  clubOptions.value = clubRes.data || []
  if (clubOptions.value.length === 1 && !form.clubId) {
    form.clubId = clubOptions.value[0].id
  }
}

async function loadDetail() {
  if (!isEdit.value) return
  loading.value = true
  try {
    const res = await getActivity(route.params.id)
    const d = res.data || {}
    Object.assign(form, {
      id: d.id,
      title: d.title,
      cover: d.cover,
      categoryId: d.categoryId,
      clubId: d.clubId,
      summary: d.summary,
      content: d.content,
      location: d.location,
      startTime: d.startTime,
      endTime: d.endTime,
      signupStartTime: d.signupStartTime,
      signupEndTime: d.signupEndTime,
      capacity: d.capacity,
      needAudit: d.needAudit ?? 0,
      status: d.status,
    })
    rejectRemark.value = d.auditRemark || ''
    auditMeta.value = d.auditTime
      ? `${d.auditUserName || '管理员'} · ${d.auditTime}`
      : ''
  } finally {
    loading.value = false
  }
}

async function handleSave(needSubmit) {
  if (isDenied.value) {
    ElMessage.warning('该活动已被审核不通过，不能修改或重新提交')
    return
  }
  await formRef.value.validate()
  if (!validateTime()) return

  if (needSubmit) submitting.value = true
  else saving.value = true

  try {
    const payload = { ...form, submit: needSubmit }
    if (isEdit.value) {
      await updateActivity(payload)
      ElMessage.success(needSubmit ? '已保存并提交审核' : '已保存')
    } else {
      await createActivity(payload)
      ElMessage.success(needSubmit ? '活动已创建并提交审核' : '草稿已保存')
    }
    router.push('/leader/activities')
  } finally {
    submitting.value = false
    saving.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  await loadDetail()
})
</script>

<style scoped>
.back-bar {
  background: #fff;
  padding: 14px 20px;
  border-radius: 8px;
  margin-bottom: 16px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}

.mb-16 {
  margin-bottom: 16px;
}

.reject-meta {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
}

.activity-form {
  max-width: 1000px;
  padding-top: 6px;
}

.cover-uploader :deep(.el-upload) {
  border: 1px dashed #dcdfe6;
  border-radius: 8px;
  cursor: pointer;
  overflow: hidden;
  transition: border-color 0.2s;
}

.cover-uploader :deep(.el-upload:hover) {
  border-color: #409eff;
}

.cover-preview {
  width: 240px;
  height: 128px;
  object-fit: cover;
  display: block;
}

.cover-upload-btn {
  width: 240px;
  height: 128px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #909399;
  font-size: 13px;
  background: #fafafa;
}

.cover-upload-btn .el-icon {
  font-size: 24px;
}

.upload-tip {
  font-size: 12px;
  color: #a8abb2;
  margin-top: 6px;
}
</style>

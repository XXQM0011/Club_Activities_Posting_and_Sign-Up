<template>
  <div v-loading="loading" class="page-container">
    <template v-if="detail">
      <!-- 返回栏 -->
      <el-page-header class="back-bar" @back="$router.back()">
        <template #content>
          <span class="page-title">{{ detail.title }}</span>
          <StatusTag :value="detail.status" kind="activity" class="ml-8" />
        </template>
      </el-page-header>

      <el-row :gutter="16">
        <!-- 左：主体信息 -->
        <el-col :xs="24" :md="17">
          <div class="page-card">
            <div class="detail-cover">
              <img v-if="detail.cover" :src="detail.cover" class="cover-img" :alt="detail.title" />
              <div v-else class="cover-placeholder">{{ (detail.title || '活').slice(0, 1) }}</div>
            </div>

            <h1 class="detail-title">{{ detail.title }}</h1>

            <div class="detail-meta">
              <div class="meta-item">
                <el-icon><OfficeBuilding /></el-icon>
                <span>{{ detail.clubName || '未知社团' }}</span>
              </div>
              <div class="meta-item">
                <el-icon><Collection /></el-icon>
                <span>{{ detail.categoryName || '未分类' }}</span>
              </div>
              <div class="meta-item">
                <el-icon><User /></el-icon>
                <span>负责人：{{ detail.leaderName || '-' }}</span>
              </div>
              <div class="meta-item">
                <el-icon><View /></el-icon>
                <span>{{ detail.viewCount || 0 }} 次浏览</span>
              </div>
            </div>

            <el-divider />

            <div class="info-grid">
              <div class="info-item">
                <label>活动时间</label>
                <span>{{ detail.startTime }} ~ {{ detail.endTime }}</span>
              </div>
              <div class="info-item">
                <label>报名时间</label>
                <span>{{ detail.signupStartTime }} ~ {{ detail.signupEndTime }}</span>
              </div>
              <div class="info-item">
                <label>活动地点</label>
                <span>{{ detail.location || '待定' }}</span>
              </div>
              <div class="info-item">
                <label>报名审核</label>
                <span>{{ detail.needAudit === 1 ? '需要负责人审核' : '报名即通过' }}</span>
              </div>
            </div>

            <el-divider content-position="left">活动详情</el-divider>
            <div v-if="detail.content" class="rich-content" v-html="detail.content"></div>
            <el-empty v-else description="暂无活动详情" :image-size="70" />

            <!-- 评价区 -->
            <el-divider content-position="left">
              活动评价
              <span class="comment-count">（{{ commentTotal }} 条）</span>
            </el-divider>

            <div v-if="canComment" class="comment-form">
              <el-alert type="success" :closable="false" show-icon class="mb-12">
                您已参与并签到该活动，欢迎留下您的真实评价
              </el-alert>
              <el-form :model="commentForm" label-position="top">
                <el-form-item label="评分">
                  <el-rate v-model="commentForm.score" show-text :texts="['很差', '较差', '一般', '满意', '非常满意']" />
                </el-form-item>
                <el-form-item label="评价内容">
                  <el-input
                    v-model="commentForm.content"
                    type="textarea"
                    :rows="3"
                    maxlength="500"
                    show-word-limit
                    placeholder="说说您的活动体验..."
                  />
                </el-form-item>
                <el-form-item>
                  <el-checkbox v-model="commentForm.anonymousBool">匿名评价</el-checkbox>
                  <el-button type="primary" :loading="commentLoading" class="ml-auto" @click="submitComment">
                    提交评价
                  </el-button>
                </el-form-item>
              </el-form>
              <el-divider />
            </div>

            <div v-loading="commentLoading" class="comment-list">
              <div v-for="c in comments" :key="c.id" class="comment-item">
                <el-avatar :size="38" :src="c.avatar || ''">
                  {{ (c.userName || '匿').slice(0, 1) }}
                </el-avatar>
                <div class="comment-main">
                  <div class="comment-head">
                    <span class="comment-user">{{ c.userName || '匿名同学' }}</span>
                    <el-rate :model-value="c.score" disabled size="small" />
                    <span class="comment-time">{{ c.createTime }}</span>
                  </div>
                  <p class="comment-content">{{ c.content }}</p>

                  <div v-if="c.replyContent" class="comment-reply">
                    <span class="reply-label">负责人回复：</span>{{ c.replyContent }}
                  </div>

                  <div class="comment-actions">
                    <el-button
                      v-if="c.canReply && !c.replyContent"
                      link
                      type="primary"
                      size="small"
                      @click="openReply(c)"
                    >
                      回复
                    </el-button>
                    <el-button
                      v-if="c.userId === userStore.userInfo?.userId || userStore.isAdmin"
                      link
                      type="danger"
                      size="small"
                      @click="handleDeleteComment(c)"
                    >
                      删除
                    </el-button>
                  </div>
                </div>
              </div>

              <el-empty v-if="comments.length === 0" description="暂无评价，快来做第一个评价的人" :image-size="70" />

              <div v-if="commentTotal > comments.length" class="load-more">
                <el-button link type="primary" @click="loadMoreComments">加载更多</el-button>
              </div>
            </div>
          </div>
        </el-col>

        <!-- 右：报名卡片 -->
        <el-col :xs="24" :md="7">
          <div class="page-card sticky-card">
            <div class="signup-head">
              <span class="signup-num">{{ detail.enrolledCount || 0 }}</span>
              <span class="signup-total">/ {{ detail.capacity || 0 }} 人</span>
            </div>
            <el-progress
              :percentage="percent"
              :stroke-width="10"
              :color="percent >= 100 ? '#f56c6c' : '#409eff'"
            />
            <p class="remain-tip">
              <template v-if="remain > 0">剩余名额 <b>{{ remain }}</b> 个</template>
              <template v-else-if="detail.waitlistCount > 0">
                已满员，<b>{{ detail.waitlistCount }}</b> 人在排队候补
              </template>
              <template v-else>名额已满</template>
            </p>

            <!-- 我的报名状态 -->
            <el-alert
              v-if="detail.mySignupStatus !== null && detail.mySignupStatus !== undefined"
              :type="mySignupAlert.type"
              :title="mySignupAlert.text"
              :closable="false"
              show-icon
              class="mb-12"
            />

            <!-- 报名状态提示 -->
            <el-alert
              v-if="!inWindow && detail.status === 3"
              type="warning"
              :title="windowTip"
              :closable="false"
              show-icon
              class="mb-12"
            />

            <div class="signup-btns">
              <el-button
                v-if="canSignupNow"
                type="primary"
                size="large"
                class="full-btn"
                :loading="signupLoading"
                @click="handleSignup"
              >
                {{ detail.remainCount > 0 ? '立即报名' : '加入候补队列' }}
              </el-button>

              <el-button
                v-if="canCheckinNow"
                type="success"
                size="large"
                class="full-btn"
                @click="openCheckinDialog"
              >
                <el-icon><Scan /></el-icon> {{ checkinButtonText }}
              </el-button>

              <el-alert
                v-if="checkinNotice"
                :type="checkinNoticeType"
                :title="checkinNotice"
                :closable="false"
                show-icon
                class="mb-12"
              />

              <el-button
                v-if="detail.mySignupId && (detail.mySignupStatus === 0 || detail.mySignupStatus === 1 || detail.mySignupStatus === 3)"
                size="large"
                class="full-btn"
                :loading="cancelLoading"
                @click="handleCancelSignup"
              >
                取消报名
              </el-button>

              <el-button
                v-if="!canSignupNow && detail.status !== 3 && !detail.mySignupStatus"
                disabled
                size="large"
                class="full-btn"
              >
                {{ closedTip }}
              </el-button>
            </div>

            <el-divider />

            <div class="side-info">
              <div class="side-row">
                <span>报名开始</span><b>{{ detail.signupStartTime }}</b>
              </div>
              <div class="side-row">
                <span>报名截止</span><b>{{ detail.signupEndTime }}</b>
              </div>
              <div class="side-row">
                <span>签到状态</span>
                <b>{{ checkinSideText }}</b>
              </div>
            </div>

            <el-divider />

            <div class="club-card">
              <el-avatar :size="40">{{ (detail.clubName || '社').slice(0, 1) }}</el-avatar>
              <div class="club-info">
                <div class="club-name ellipsis">{{ detail.clubName || '未知社团' }}</div>
                <el-link type="primary" :underline="false" @click="$router.push(`/clubs/${detail.clubId}`)">
                  查看社团主页
                </el-link>
              </div>
            </div>
          </div>
        </el-col>
      </el-row>
    </template>

    <!-- 回复弹窗 -->
    <el-dialog v-model="replyVisible" title="回复评价" width="480px">
      <el-input
        v-model="replyContent"
        type="textarea"
        :rows="4"
        maxlength="1000"
        show-word-limit
        placeholder="请输入回复内容"
      />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="replyLoading" @click="submitReply">提交</el-button>
      </template>
    </el-dialog>

    <!-- 活动签到弹窗（按签到方式分支） -->
    <el-dialog v-model="checkinVisible" title="活动签到" width="460px">
      <template v-if="checkinMode === 1">
        <div class="ck-free">
          <el-icon class="ck-free-icon"><CircleCheckFilled /></el-icon>
          <p class="ck-free-title">无条件签到</p>
          <p class="ck-free-desc">负责人已发起签到，点击下方按钮即可完成签到。</p>
        </div>
      </template>

      <template v-else-if="checkinMode === 2">
        <el-alert type="info" :closable="false" show-icon class="mb-16">
          本次活动采用签到码签到，请向负责人索取签到码后输入。
        </el-alert>
        <el-input
          v-model="checkinCode"
          placeholder="请输入签到码"
          size="large"
          clearable
          @keyup.enter="submitCheckin"
        >
          <template #prefix><el-icon><Ticket /></el-icon></template>
        </el-input>
      </template>

      <template v-else>
        <el-alert type="warning" :closable="false" show-icon class="mb-16">
          本次活动采用二维码签到，{{ qrScanHint }}。
        </el-alert>

        <div v-if="allowImageScan" class="ck-qr-upload">
          <input
            ref="qrFileInput"
            type="file"
            accept="image/png,image/jpeg,image/gif,image/webp,image/bmp"
            class="ck-file-hidden"
            @change="onQrFileChange"
          />
          <el-button :loading="qrDecoding" @click="pickQrFile">
            <el-icon><UploadFilled /></el-icon> 上传二维码图片识别
          </el-button>
          <p class="ck-qr-upload-tip">从相册选择负责人出示的二维码截图，识别后自动完成签到</p>
        </div>

        <div v-if="allowCameraScan" class="ck-qr-tip">
          <el-icon class="ck-qr-icon"><FullScreen /></el-icon>
          <p>也可以点下方「打开摄像头扫码」，对准二维码即可</p>
          <el-button size="small" @click="openCameraScan">
            <el-icon><Camera /></el-icon> 打开摄像头扫码
          </el-button>
          <video v-show="cameraOn" ref="cameraVideo" class="ck-camera" muted playsinline></video>
          <p v-if="cameraError" class="ck-camera-error">{{ cameraError }}</p>
        </div>

        <el-divider>或手动输入二维码中的签到码</el-divider>
        <el-input
          v-model="checkinCode"
          placeholder="请输入签到码"
          size="large"
          clearable
          @keyup.enter="submitCheckin"
        >
          <template #prefix><el-icon><Ticket /></el-icon></template>
        </el-input>
      </template>

      <template #footer>
        <el-button @click="checkinVisible = false">取消</el-button>
        <el-button type="success" :loading="checkinLoading" @click="submitCheckin">
          {{ checkinMode === 1 ? '立即签到' : '确认签到' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 签到成功提示 -->
    <el-dialog v-model="checkinDoneVisible" title="签到成功" width="400px">
      <div class="ck-done">
        <el-icon class="ck-done-icon"><SuccessFilled /></el-icon>
        <p class="ck-done-title">签到成功</p>
        <p class="ck-done-time">签到时间：{{ checkinDoneTime }}</p>
      </div>
      <template #footer>
        <el-button type="primary" @click="checkinDoneVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getActivity } from '@/api/activity'
import { signup, cancelSignup } from '@/api/signup'
import { doCheckin, decodeCheckinQr, getCheckinSession } from '@/api/checkin'
import { pageComments, saveComment, replyComment, deleteComment } from '@/api/comment'
import { useUserStore } from '@/stores/user'
import { inSignupWindow, remainMs } from '@/utils'
import StatusTag from '@/components/StatusTag.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const detail = ref(null)
const signupLoading = ref(false)
const cancelLoading = ref(false)

const activityId = computed(() => route.params.id)

const percent = computed(() => {
  const cap = Number(detail.value?.capacity) || 0
  const enrolled = Number(detail.value?.enrolledCount) || 0
  if (cap <= 0) return 0
  return Math.min(100, Math.round((enrolled / cap) * 100))
})

const remain = computed(() => {
  const cap = Number(detail.value?.capacity) || 0
  const enrolled = Number(detail.value?.enrolledCount) || 0
  return Math.max(0, cap - enrolled)
})

const inWindow = computed(() => inSignupWindow(detail.value))

const windowTip = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (remainMs(d.signupStartTime) > 0) return `报名尚未开始，将于 ${d.signupStartTime} 开放`
  return `报名已于 ${d.signupEndTime} 截止`
})

const canSignupNow = computed(() => {
  const d = detail.value
  if (!d) return false
  if (d.status !== 3) return false
  if (!inWindow.value) return false
  if (d.mySignupStatus !== null && d.mySignupStatus !== undefined) return false
  return true
})

const canCheckinNow = computed(() => {
  const d = detail.value
  if (!d) return false
  if (d.mySignupStatus !== 1) return false
  if (d.myCheckinStatus === 1) return false
  if (d.status !== 3 && d.status !== 4) return false
  // 负责人已发起签到且处于签到窗口内
  return d.checkinWindowStatus === '进行中'
})

/** 活动当前签到方式：1无条件 2签到码 3二维码 */
const checkinMode = computed(() => Number(detail.value?.checkinMode) || 1)

/** 签到按钮文案 */
const checkinButtonText = computed(() => {
  if (checkinMode.value === 2) return '输入签到码签到'
  if (checkinMode.value === 3) return '扫码签到'
  return '立即签到'
})

/** 未到签到时间 / 已结束时的提示 */
const checkinNotice = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (d.mySignupStatus !== 1) return ''
  if (d.myCheckinStatus === 1) return ''
  if (!d.checkinMode) return '负责人尚未发起签到，请等待通知'
  if (d.checkinWindowStatus === '未开始') return '签到尚未开始，请等待负责人开启'
  if (d.checkinWindowStatus === '已结束') return '本次签到已结束，如需补签请联系负责人'
  return ''
})

const checkinNoticeType = computed(() => {
  const d = detail.value
  if (d?.checkinWindowStatus === '已结束') return 'error'
  return 'warning'
})

/** 侧栏签到状态文案 */
const checkinSideText = computed(() => {
  const d = detail.value
  if (!d) return '-'
  if (d.myCheckinStatus === 1) return `已签到 ${d.myCheckinTime || ''}`
  if (!d.checkinMode) return '负责人未发起签到'
  const modeText = { 1: '无条件签到', 2: '签到码签到', 3: '二维码签到' }[d.checkinMode] || '签到'
  if (d.checkinWindowStatus === '进行中') return `${modeText} 进行中`
  if (d.checkinWindowStatus === '未开始') return `${modeText} 未开始`
  if (d.checkinWindowStatus === '已结束') return `${modeText} 已结束`
  return modeText
})

const closedTip = computed(() => {
  const map = { 0: '活动尚未发布', 1: '活动待审核中', 2: '活动已被驳回', 4: '活动进行中，报名已截止', 5: '活动已结束', 6: '活动已取消' }
  return map[detail.value?.status] || '当前不可报名'
})

const mySignupAlert = computed(() => {
  const s = detail.value?.mySignupStatus
  if (s === 0) return { type: 'warning', text: '报名已提交，等待负责人审核' }
  if (s === 1) return { type: 'success', text: '报名已通过，请按时参加活动' }
  if (s === 2) return { type: 'info', text: '您已取消报名' }
  if (s === 3) return { type: 'warning', text: '名额已满，您已进入候补队列，有人取消将自动转正' }
  if (s === 4) return { type: 'error', text: '很抱歉，您的报名未通过审核' }
  return { type: 'info', text: '' }
})

// ==================== 数据加载 ====================
async function loadDetail() {
  loading.value = true
  try {
    const res = await getActivity(activityId.value)
    detail.value = res.data
  } finally {
    loading.value = false
  }
}

// ==================== 报名 ====================
async function handleSignup() {
  signupLoading.value = true
  try {
    const res = await signup(activityId.value)
    const st = res.data?.status
    if (st === 3) {
      ElMessage.success(`名额已满，您已进入候补队列（第 ${res.data.waitlistNo} 位）`)
    } else if (st === 0) {
      ElMessage.success('报名成功，等待负责人审核')
    } else {
      ElMessage.success('报名成功！')
    }
    await loadDetail()
  } finally {
    signupLoading.value = false
  }
}

async function handleCancelSignup() {
  await ElMessageBox.confirm('确定要取消报名吗？取消后名额将释放给候补同学。', '提示', {
    type: 'warning',
    confirmButtonText: '确定取消',
    cancelButtonText: '再想想',
  })
  cancelLoading.value = true
  try {
    await cancelSignup(detail.value.mySignupId)
    ElMessage.success('已取消报名')
    await loadDetail()
  } finally {
    cancelLoading.value = false
  }
}

// ==================== 签到 ====================
const checkinVisible = ref(false)
const checkinCode = ref('')
const checkinLoading = ref(false)
const checkinDoneVisible = ref(false)
const checkinDoneTime = ref('')

function openCheckinDialog() {
  checkinCode.value = ''
  checkinVisible.value = true
}

async function submitCheckin() {
  if (checkinMode.value !== 1 && !checkinCode.value.trim()) {
    ElMessage.warning(checkinMode.value === 2 ? '请输入签到码' : '请输入二维码中的签到码')
    return
  }
  checkinLoading.value = true
  try {
    const payload = { activityId: activityId.value }
    if (checkinMode.value !== 1) payload.code = checkinCode.value.trim()
    const res = await doCheckin(payload)
    checkinDoneTime.value = res.data?.checkinTime || new Date().toLocaleString('zh-CN')
    checkinVisible.value = false
    checkinDoneVisible.value = true
    await loadDetail()
  } finally {
    checkinLoading.value = false
  }
}

// ==================== 二维码签到：上传图片 / 摄像头 ====================
const qrFileInput = ref(null)
const qrDecoding = ref(false)
const cameraVideo = ref(null)
const cameraOn = ref(false)
const cameraError = ref('')
let cameraStream = null

/**
 * 扫码途径由后端配置（club.checkin.qr-scan-mode）决定，
 * 通过签到会话接口下发 allowImageScan / allowCameraScan，前端只负责按开关渲染。
 */
const scanMode = reactive({ allowImage: true, allowCamera: false })

const allowImageScan = computed(() => scanMode.allowImage)
const allowCameraScan = computed(() => scanMode.allowCamera)

const qrScanHint = computed(() => {
  if (allowImageScan.value && allowCameraScan.value) return '可上传二维码图片或打开摄像头扫码'
  if (allowCameraScan.value) return '请打开摄像头对准二维码完成签到'
  return '请上传负责人出示的二维码图片完成签到'
})

async function loadScanMode() {
  try {
    const res = await getCheckinSession(activityId.value)
    scanMode.allowImage = res.data?.allowImageScan !== false
    scanMode.allowCamera = res.data?.allowCameraScan === true
  } catch {
    // 接口异常时回退到「上传图片」，保证签到入口始终可用
    scanMode.allowImage = true
    scanMode.allowCamera = false
  }
}

function pickQrFile() {
  qrFileInput.value?.click()
}

async function onQrFileChange(e) {
  const file = e.target.files?.[0]
  // 允许同一张图重复选择
  e.target.value = ''
  if (!file) return
  if (!file.type.startsWith('image/')) {
    ElMessage.warning('请选择图片文件')
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('图片不能超过 10MB')
    return
  }
  qrDecoding.value = true
  try {
    const res = await decodeCheckinQr(file)
    const code = res.data?.code
    if (!code) {
      ElMessage.error('未识别出签到码，请换一张图片')
      return
    }
    // 识别成功后直接完成签到
    const done = await doCheckin({ activityId: activityId.value, code })
    checkinDoneTime.value = done.data?.checkinTime || new Date().toLocaleString('zh-CN')
    checkinVisible.value = false
    checkinDoneVisible.value = true
    await loadDetail()
  } finally {
    qrDecoding.value = false
  }
}

async function openCameraScan() {
  cameraError.value = ''
  if (!('BarcodeDetector' in window)) {
    cameraError.value = '当前浏览器不支持摄像头识别，请改用上传图片的方式'
    return
  }
  if (!navigator.mediaDevices?.getUserMedia) {
    cameraError.value = '当前环境无法调用摄像头（需 HTTPS 或 localhost）'
    return
  }
  try {
    cameraStream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: 'environment' },
    })
    cameraOn.value = true
    await new Promise((r) => setTimeout(r, 60))
    const video = cameraVideo.value
    if (!video) return
    video.srcObject = cameraStream
    await video.play()
    startDetectLoop(video)
  } catch (err) {
    cameraError.value = '打开摄像头失败：' + (err.message || err.name)
    stopCamera()
  }
}

function startDetectLoop(video) {
  const detector = new window.BarcodeDetector({ formats: ['qr_code'] })
  const tick = async () => {
    if (!cameraOn.value) return
    try {
      const codes = await detector.detect(video)
      if (codes.length) {
        const raw = codes[0].rawValue
        const parsed = JSON.parse(raw)
        if (parsed.type === 'club-checkin' && parsed.code) {
          stopCamera()
          const done = await doCheckin({ activityId: activityId.value, code: parsed.code })
          checkinDoneTime.value = done.data?.checkinTime || new Date().toLocaleString('zh-CN')
          checkinVisible.value = false
          checkinDoneVisible.value = true
          await loadDetail()
          return
        }
      }
    } catch {
      // 单帧失败忽略，继续下一帧
    }
    requestAnimationFrame(tick)
  }
  tick()
}

function stopCamera() {
  cameraOn.value = false
  cameraStream?.getTracks().forEach((t) => t.stop())
  cameraStream = null
  if (cameraVideo.value) cameraVideo.value.srcObject = null
}

// ==================== 评价 ====================
const comments = ref([])
const commentTotal = ref(0)
const commentCurrent = ref(1)
const commentLoading = ref(false)
const commentForm = reactive({ score: 5, content: '', anonymousBool: false })

const canComment = computed(() => {
  const d = detail.value
  return d?.mySignupStatus === 1 && d?.myCheckinStatus === 1 && d?.status === 5
})

async function loadComments(reset = true) {
  if (reset) commentCurrent.value = 1
  commentLoading.value = true
  try {
    const res = await pageComments(activityId.value, {
      current: commentCurrent.value,
      size: 10,
    })
    const records = res.data?.records || []
    comments.value = reset ? records : [...comments.value, ...records]
    commentTotal.value = res.data?.total || 0
  } finally {
    commentLoading.value = false
  }
}

function loadMoreComments() {
  commentCurrent.value += 1
  loadComments(false)
}

async function submitComment() {
  if (!commentForm.content.trim()) {
    ElMessage.warning('请输入评价内容')
    return
  }
  commentLoading.value = true
  try {
    await saveComment(activityId.value, {
      score: commentForm.score,
      content: commentForm.content.trim(),
      anonymous: commentForm.anonymousBool ? 1 : 0,
    })
    ElMessage.success('评价成功，感谢您的反馈')
    commentForm.content = ''
    commentForm.score = 5
    commentForm.anonymousBool = false
    await loadComments()
    await loadDetail()
  } finally {
    commentLoading.value = false
  }
}

const replyVisible = ref(false)
const replyLoading = ref(false)
const replyContent = ref('')
const replyTarget = ref(null)

function openReply(c) {
  replyTarget.value = c
  replyContent.value = ''
  replyVisible.value = true
}

async function submitReply() {
  if (!replyContent.value.trim()) {
    ElMessage.warning('请输入回复内容')
    return
  }
  replyLoading.value = true
  try {
    await replyComment(replyTarget.value.id, { replyContent: replyContent.value.trim() })
    ElMessage.success('回复成功')
    replyVisible.value = false
    await loadComments()
  } finally {
    replyLoading.value = false
  }
}

async function handleDeleteComment(c) {
  await ElMessageBox.confirm('确定删除该条评价吗？', '提示', { type: 'warning' })
  await deleteComment(c.id)
  ElMessage.success('已删除')
  await loadComments()
  await loadDetail()
}

onMounted(() => {
  loadDetail()
  loadComments()
  loadScanMode()
})

onUnmounted(() => {
  stopCamera()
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

.ml-8 {
  margin-left: 8px;
}

.detail-cover {
  height: 280px;
  border-radius: 10px;
  overflow: hidden;
  margin-bottom: 20px;
  background: #f0f2f5;
}

.detail-title {
  font-size: 22px;
  font-weight: 700;
  color: #1f2d3d;
  margin: 0 0 14px;
  line-height: 1.4;
}

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  color: #909399;
  font-size: 13px;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 5px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 14px;
}

.info-item {
  display: flex;
  gap: 10px;
  font-size: 14px;
}

.info-item label {
  color: #909399;
  min-width: 62px;
}

.info-item span {
  color: #303133;
  flex: 1;
}

.comment-count {
  font-size: 13px;
  color: #909399;
  font-weight: 400;
}

.comment-form {
  background: #f8f9fb;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 10px;
}

.mb-12 {
  margin-bottom: 12px;
}

.mb-16 {
  margin-bottom: 16px;
}

.ml-auto {
  margin-left: auto;
}

.comment-item {
  display: flex;
  gap: 12px;
  padding: 16px 0;
  border-bottom: 1px dashed #ebeef5;
}

.comment-main {
  flex: 1;
  min-width: 0;
}

.comment-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.comment-user {
  font-weight: 600;
  font-size: 14px;
  color: #303133;
}

.comment-time {
  font-size: 12px;
  color: #c0c4cc;
  margin-left: auto;
}

.comment-content {
  margin: 0 0 8px;
  font-size: 14px;
  line-height: 1.7;
  color: #606266;
  word-break: break-word;
}

.comment-reply {
  background: #f4f8ff;
  border-left: 3px solid #409eff;
  padding: 8px 12px;
  border-radius: 4px;
  font-size: 13px;
  color: #606266;
  line-height: 1.6;
  margin-bottom: 6px;
}

.reply-label {
  color: #409eff;
  font-weight: 600;
}

.comment-actions {
  display: flex;
  gap: 4px;
}

.load-more {
  text-align: center;
  padding: 12px 0;
}

.sticky-card {
  position: sticky;
  top: 16px;
}

.signup-head {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-bottom: 12px;
}

.signup-num {
  font-size: 34px;
  font-weight: 700;
  color: #409eff;
  line-height: 1;
}

.signup-total {
  font-size: 14px;
  color: #909399;
}

.remain-tip {
  font-size: 13px;
  color: #606266;
  margin: 14px 0 16px;
}

.remain-tip b {
  color: #f56c6c;
}

.signup-btns {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.full-btn {
  width: 100%;
  margin-left: 0 !important;
}

.side-info {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.side-row {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
  color: #909399;
}

.side-row b {
  color: #303133;
  font-weight: 500;
  text-align: right;
}

.club-card {
  display: flex;
  align-items: center;
  gap: 12px;
}

.club-info {
  min-width: 0;
  flex: 1;
}

.club-name {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 2px;
}

/* ===== 签到弹窗 ===== */
.ck-free {
  text-align: center;
  padding: 8px 0 4px;
}

.ck-free-icon {
  font-size: 54px;
  color: #67c23a;
}

.ck-free-title {
  font-size: 17px;
  font-weight: 700;
  color: #2f5d1f;
  margin: 10px 0 6px;
}

.ck-free-desc {
  font-size: 13px;
  color: #909399;
  margin: 0;
}

.ck-qr-tip {
  text-align: center;
  background: #fafbfc;
  border-radius: 10px;
  padding: 18px;
  margin-bottom: 4px;
}

.ck-qr-upload {
  text-align: center;
  background: #fafbfc;
  border-radius: 10px;
  padding: 18px;
  margin-bottom: 10px;
}

.ck-file-hidden {
  display: none;
}

.ck-qr-upload-tip {
  font-size: 12px;
  color: #909399;
  margin: 8px 0 0;
}

.ck-camera {
  width: 100%;
  max-height: 260px;
  border-radius: 8px;
  margin-top: 12px;
  background: #000;
  object-fit: cover;
}

.ck-camera-error {
  font-size: 12px;
  color: #f56c6c;
  margin: 8px 0 0;
}

.ck-qr-icon {
  font-size: 40px;
  color: #e6a23c;
}

.ck-qr-tip p {
  font-size: 13px;
  color: #909399;
  margin: 8px 0 0;
}

.ck-done {
  text-align: center;
  padding: 6px 0;
}

.ck-done-icon {
  font-size: 56px;
  color: #67c23a;
}

.ck-done-title {
  font-size: 18px;
  font-weight: 700;
  color: #303133;
  margin: 10px 0 6px;
}

.ck-done-time {
  font-size: 14px;
  color: #606266;
  margin: 0;
}
</style>

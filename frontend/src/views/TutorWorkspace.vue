<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheck, Clock, Plus, Tickets } from '@element-plus/icons-vue'
import { api, applicationTone, formatClock, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Application, Capability, CompletedService, Dashboard, GradeBand, LessonMode, OrderSummary, ServiceType, TutorProfile } from '../types'

const router = useRouter()
const route = useRoute()
type TutorTab = 'market' | 'applications' | 'services' | 'profile'
const tab = ref<TutorTab>('market')
const serviceFilter = ref<'ACTIVE' | 'COMPLETED' | 'CANCELLED'>('ACTIVE')
const loading = ref(true)
const dashboard = ref<Dashboard>({ totalOrders: 0, recruitingOrders: 0, activeOrders: 0, completedSessions: 0, pendingTutors: 0 })
const profile = ref<TutorProfile>()
const available = ref<OrderSummary[]>([])
const applications = ref<Application[]>([])
const activeOrders = ref<OrderSummary[]>([])
const completedServices = ref<CompletedService[]>([])
const applyDialog = ref(false)
const applyTarget = ref<OrderSummary>()
const applyMessage = ref('')
const saving = ref(false)
const uploadingPhoto = ref(false)
const photoInput = ref<HTMLInputElement>()
const profileForm = reactive({
  education: '',
  bio: '',
  capabilities: [] as Capability[]
})
const filteredServices = computed(() => activeOrders.value.filter((order) => order.status === serviceFilter.value))
const saveButtonText = computed(() =>
  profile.value?.approvalStatus === 'APPROVED' ? '保存资料' : '保存并提交审核'
)

async function load() {
  loading.value = true
  try {
    ;[dashboard.value, profile.value] = await Promise.all([
      api.get<any, Dashboard>('/tutor/dashboard'),
      api.get<any, TutorProfile>('/tutor/profile')
    ])
    profileForm.education = profile.value.education
    profileForm.bio = profile.value.bio
    profileForm.capabilities = profile.value.capabilities.map((item) => ({ ...item, id: undefined }))
    ;[available.value, applications.value, activeOrders.value, completedServices.value] = await Promise.all([
      profile.value.approvalStatus === 'APPROVED' ? api.get<any, OrderSummary[]>('/tutor/orders/available') : Promise.resolve([]),
      api.get<any, Application[]>('/tutor/applications'),
      api.get<any, OrderSummary[]>('/tutor/orders'),
      api.get<any, CompletedService[]>('/tutor/completed-services')
    ])
  } finally {
    loading.value = false
  }
}

function openApply(order: OrderSummary) {
  applyTarget.value = order
  applyMessage.value = '我可以胜任该订单，熟悉相应年级的学习特点，能够耐心沟通并持续记录成长变化。'
  applyDialog.value = true
}

async function submitApply() {
  if (!applyTarget.value || !applyMessage.value.trim()) return
  saving.value = true
  try {
    await api.post(`/tutor/orders/${applyTarget.value.id}/apply`, { message: applyMessage.value })
    ElMessage.success('报名已提交，等待管理员筛选')
    applyDialog.value = false
    await load()
    selectTab('applications')
  } finally {
    saving.value = false
  }
}

function addCapability() {
  profileForm.capabilities.push({
    serviceType: 'COMPANION',
    gradeBand: 'JUNIOR',
    lessonMode: 'OFFLINE'
  })
}

async function saveProfile() {
  if (!profileForm.education.trim() || !profileForm.bio.trim() || !profileForm.capabilities.length) {
    return ElMessage.warning('请完整填写教育背景、个人介绍和服务能力')
  }
  saving.value = true
  try {
    const saved = await api.put<any, TutorProfile>('/tutor/profile', profileForm)
    ElMessage.success(saved.approvalStatus === 'APPROVED' ? '个人资料已保存' : '资料已提交，等待管理员审核')
    await load()
  } finally {
    saving.value = false
  }
}

function choosePhoto() {
  photoInput.value?.click()
}

async function uploadPhoto(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (!['image/jpeg', 'image/png'].includes(file.type)) {
    ElMessage.warning('只支持 JPG 或 PNG 图片')
    input.value = ''
    return
  }
  if (file.size > 20 * 1024 * 1024) {
    ElMessage.warning('原图不能超过 20 MB')
    input.value = ''
    return
  }
  uploadingPhoto.value = true
  let optimized: File
  try {
    optimized = await compressProfilePhoto(file)
  } catch {
    ElMessage.error('图片无法处理，请更换一张 JPG 或 PNG 图片')
    uploadingPhoto.value = false
    input.value = ''
    return
  }
  if (optimized.size > 3 * 1024 * 1024) {
    ElMessage.warning('压缩后的图片仍然过大，请更换尺寸较小的照片')
    uploadingPhoto.value = false
    input.value = ''
    return
  }
  try {
    const formData = new FormData()
    formData.append('file', optimized)
    profile.value = await api.post<any, TutorProfile>('/tutor/profile/photo', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    ElMessage.success('个人照片已更新')
  } finally {
    uploadingPhoto.value = false
    input.value = ''
  }
}

async function compressProfilePhoto(file: File): Promise<File> {
  const bitmap = await createImageBitmap(file)
  const maxSide = 1200
  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height))
  const width = Math.max(1, Math.round(bitmap.width * scale))
  const height = Math.max(1, Math.round(bitmap.height * scale))
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d')
  if (!context) {
    bitmap.close()
    throw new Error('Canvas is unavailable')
  }
  context.fillStyle = '#ffffff'
  context.fillRect(0, 0, width, height)
  context.drawImage(bitmap, 0, 0, width, height)
  bitmap.close()
  const blob = await new Promise<Blob>((resolve, reject) => {
    canvas.toBlob((result) => result ? resolve(result) : reject(new Error('Image compression failed')), 'image/jpeg', 0.86)
  })
  return new File([blob], 'avatar.jpg', { type: 'image/jpeg', lastModified: Date.now() })
}

function tagType(status: string) {
  if (status === 'APPROVED' || status === 'ACTIVE') return 'success'
  if (status === 'PENDING' || status === 'SHORTLISTED') return 'warning'
  if (status === 'REJECTED') return 'danger'
  return 'info'
}

function selectTab(name: TutorTab, filter?: 'ACTIVE' | 'COMPLETED' | 'CANCELLED') {
  tab.value = name
  if (filter) serviceFilter.value = filter
  const query = name === 'market' ? {} : { tab: name, ...(filter ? { filter } : {}) }
  router.replace({ path: '/tutor', query })
}

function applyRouteTab() {
  const value = String(route.query.tab || 'market')
  tab.value = ['applications', 'services', 'profile'].includes(value)
    ? value as TutorTab
    : 'market'
  const filter = String(route.query.filter || 'ACTIVE')
  serviceFilter.value = ['ACTIVE', 'COMPLETED', 'CANCELLED'].includes(filter)
    ? filter as 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
    : 'ACTIVE'
}

function scrollToMarket() {
  document.getElementById('order-market')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

onMounted(load)
watch(() => [route.query.tab, route.query.filter], applyRouteTab, { immediate: true })
</script>

<template>
  <main class="page" v-loading="loading">
    <div v-if="tab === 'market'" class="tutor-hero">
      <div>
        <p class="eyebrow">陪伴师工作台</p>
        <h1 class="page-title">你好，{{ profile?.displayName || '陪伴师' }}</h1>
        <p class="page-subtitle">从接单、打卡到成长反馈，把每一次真实陪伴记录好。</p>
      </div>
      <el-tag v-if="profile" class="hero-tag" size="large" :type="tagType(profile.approvalStatus)">
        {{ profile.approvalStatus === 'APPROVED' ? '已认证陪伴师' : profile.approvalStatus === 'PENDING' ? '资料待审核' : '审核未通过' }}
      </el-tag>
    </div>

    <section v-if="tab === 'market'" class="grid grid-3 stats">
      <div class="card stat-card" @click="selectTab('services', 'ACTIVE')">
        <div class="stat-icon stat-icon--warm"><el-icon><Clock /></el-icon></div>
        <span class="soft-label">进行中的服务</span>
        <div class="value">{{ dashboard.activeOrders }}</div>
        <small>点击查看我的服务</small>
      </div>
      <div class="card stat-card" @click="selectTab('services', 'COMPLETED')">
        <div class="stat-icon"><el-icon><CircleCheck /></el-icon></div>
        <span class="soft-label">累计完成陪伴</span>
        <div class="value">{{ dashboard.completedSessions }}</div>
        <small>点击查看已完成服务</small>
      </div>
      <div class="card stat-card" @click="scrollToMarket">
        <div class="stat-icon"><el-icon><Tickets /></el-icon></div>
        <span class="soft-label">可报名订单</span>
        <div class="value">{{ available.length }}</div>
        <small>点击查看订单大厅</small>
      </div>
    </section>

    <el-tabs v-model="tab" class="workspace-tabs">
      <el-tab-pane label="订单大厅" name="market">
        <div id="order-market" class="section-head">
          <h2>订单大厅</h2>
          <span class="muted">{{ available.length }} 个可报名订单</span>
        </div>
        <div v-if="profile?.approvalStatus !== 'APPROVED'" class="card review-banner">
          <strong>完成资料审核后才能报名订单</strong>
          <p>请到“我的资料”完善教育背景、服务类型、年级和授课方式，提交后由管理员审核。</p>
          <el-button type="primary" @click="selectTab('profile')">去完善资料</el-button>
        </div>
        <div v-else-if="available.length" class="order-grid">
          <article v-for="order in available" :key="order.id" class="order-card">
            <div class="order-top">
              <span class="soft-label">订单 #{{ order.id }} · {{ formatDate(order.createdAt) }}</span>
              <el-tag type="success">招募中</el-tag>
            </div>
            <h3>{{ serviceText[order.serviceType] }}<template v-if="order.subject"> · {{ order.subject }}</template></h3>
            <div class="meta"><span>{{ gradeText[order.gradeBand] }}</span><span>{{ modeText[order.lessonMode] }}</span><span>{{ order.scheduleText }}</span><span>{{ order.totalSessions }} 次</span></div>
            <div class="card-actions">
              <el-button @click="router.push(`/tutor/orders/${order.id}`)">查看详情</el-button>
              <el-button type="primary" @click="openApply(order)">申请接单</el-button>
            </div>
          </article>
        </div>
        <div v-else class="card empty-state">
          <div class="empty-icon"><el-icon><Tickets /></el-icon></div>
          <div class="empty-title">暂时没有与你能力匹配的新订单</div>
          <p class="empty-desc">系统会根据你的服务偏好，自动推荐合适的订单。</p>
          <el-button type="primary" @click="selectTab('profile')">完善服务能力，提升匹配率</el-button>
        </div>
      </el-tab-pane>

      <el-tab-pane label="我的报名" name="applications">
        <div class="subpage-head">
          <div><span class="eyebrow">报名记录</span><h1 class="page-title">我的报名</h1><p class="page-subtitle">查看管理员是否已把您推荐给家长。</p></div>
          <el-tag type="info">{{ applications.length }} 条记录</el-tag>
        </div>
        <div v-if="applications.length" class="application-list">
          <article v-for="application in applications" :key="application.id" class="card application">
            <div>
              <div class="app-head"><strong>订单 #{{ application.orderId }}</strong><el-tag class="application-status" :class="applicationTone(application.status)">{{ statusText[application.status] }}</el-tag></div>
              <p>“{{ application.message }}”</p>
              <small>{{ formatDate(application.appliedAt) }}</small>
            </div>
            <el-button @click="router.push(`/tutor/orders/${application.orderId}`)">查看订单</el-button>
          </article>
        </div>
        <div v-else class="card empty">还没有报名记录。</div>
      </el-tab-pane>

      <el-tab-pane label="我的服务" name="services">
        <div class="subpage-head">
          <div><span class="eyebrow">服务管理</span><h1 class="page-title">我的服务</h1><p class="page-subtitle">按状态查看正在计划和已经结束的陪伴订单。</p></div>
        </div>
        <div class="service-tabs">
          <el-radio-group v-model="serviceFilter">
            <el-radio-button value="ACTIVE">服务计划 {{ activeOrders.filter(o => o.status === 'ACTIVE').length }}</el-radio-button>
            <el-radio-button value="COMPLETED">已完成 {{ completedServices.length }}</el-radio-button>
            <el-radio-button value="CANCELLED">已取消 {{ activeOrders.filter(o => o.status === 'CANCELLED').length }}</el-radio-button>
          </el-radio-group>
        </div>
        <template v-if="serviceFilter === 'COMPLETED'">
          <div v-if="completedServices.length" class="completed-service-list">
            <article v-for="service in completedServices" :key="service.appointmentId" class="completed-service-card" @click="router.push(`/tutor/orders/${service.orderId}`)">
              <div class="completed-head">
                <div>
                  <span class="soft-label">服务工单 #{{ service.appointmentId }}</span>
                  <h3>{{ formatDate(service.startAt) }} · {{ formatClock(service.startAt) }}–{{ formatClock(service.endAt) }}</h3>
                </div>
                <el-tag type="success">已完成</el-tag>
              </div>
              <div class="completed-title">{{ serviceText[service.serviceType] }}<template v-if="service.subject"> · {{ service.subject }}</template></div>
              <div class="completed-info-grid">
                <div><span>学生</span><strong>{{ service.childName }} · {{ gradeText[service.gradeBand] }}</strong></div>
                <div><span>家长</span><strong>{{ service.parentName }}</strong></div>
                <div><span>所属订单</span><strong>#{{ service.orderId }}</strong></div>
                <div><span>服务方式</span><strong>{{ service.lessonMode === 'ONLINE' ? '线上服务' : '线下服务' }}</strong></div>
              </div>
              <div v-if="service.address" class="completed-address"><span>服务地址</span><strong>{{ service.address }}</strong></div>
              <div class="completed-time-grid">
                <div><span>开始打卡</span><strong>{{ formatDate(service.checkInAt) }}</strong></div>
                <div><span>结束打卡</span><strong>{{ formatDate(service.checkOutAt) }}</strong></div>
              </div>
              <div v-if="service.studyCompletion" class="completed-report"><b>成长记录</b><p>{{ service.studyCompletion }}</p></div>
              <div class="completed-feedback" :class="{ pending: !service.parentFeedback }">
                <b>家长反馈</b><p>{{ service.parentFeedback || '家长暂未提交反馈' }}</p>
              </div>
            </article>
          </div>
          <div v-else class="card empty-state">
            <div class="empty-icon"><el-icon><CircleCheck /></el-icon></div>
            <div class="empty-title">还没有已完成的服务</div>
            <p class="empty-desc">每完成一次服务并提交成长记录，这里就会增加一条独立记录。</p>
          </div>
        </template>
        <template v-else>
          <div v-if="filteredServices.length" class="order-grid">
            <article v-for="order in filteredServices" :key="order.id" class="order-card" @click="router.push(`/tutor/orders/${order.id}`)">
              <div class="order-top"><span class="soft-label">订单 #{{ order.id }}</span><el-tag :type="tagType(order.status)">{{ statusText[order.status] }}</el-tag></div>
              <h3>{{ serviceText[order.serviceType] }}<template v-if="order.subject"> · {{ order.subject }}</template></h3>
              <div class="meta"><span>{{ order.childName }}</span><span>{{ gradeText[order.gradeBand] }}</span><span>{{ order.scheduleText }}</span></div>
              <div class="progress-line"><span>陪伴进度</span><el-progress :percentage="Math.round(order.completedSessions / order.totalSessions * 100)" /></div>
            </article>
          </div>
          <div v-else class="card empty">当前分类下还没有服务订单。</div>
        </template>
      </el-tab-pane>

      <el-tab-pane label="我的资料" name="profile">
        <div class="subpage-head">
          <div><span class="eyebrow">个人资料</span><h1 class="page-title">我的资料</h1><p class="page-subtitle">维护教学能力与个人介绍，认证后修改将直接保存。</p></div>
        </div>
        <div class="profile-layout">
          <section class="card profile-editor">
            <div class="section-head"><h2>陪伴师服务资料</h2><el-tag :type="tagType(profile?.approvalStatus || 'PENDING')">{{ statusText[profile?.approvalStatus || 'PENDING'] }}</el-tag></div>
            <p v-if="profile?.reviewNote" class="review-note">审核意见：{{ profile.reviewNote }}</p>
            <el-form label-position="top">
              <el-form-item label="教育背景"><el-input v-model="profileForm.education" placeholder="学校、专业或相关经历" /></el-form-item>
              <el-form-item label="个人介绍"><el-input v-model="profileForm.bio" type="textarea" :rows="5" placeholder="说明你的陪伴方式、擅长方向和沟通特点" /></el-form-item>
            </el-form>
            <div class="section-head capability-head"><h3>服务能力</h3><el-button :icon="Plus" @click="addCapability">添加能力</el-button></div>
            <div class="capability-list">
              <div v-for="(capability, index) in profileForm.capabilities" :key="index" class="capability-row">
                <el-select v-model="capability.serviceType">
                  <el-option label="日常陪读" value="COMPANION" /><el-option label="科目补课" value="SUBJECT" />
                </el-select>
                <el-input v-if="capability.serviceType === 'SUBJECT'" v-model="capability.subject" placeholder="科目" />
                <el-select v-model="capability.gradeBand"><el-option label="小学" value="PRIMARY" /><el-option label="初中" value="JUNIOR" /><el-option label="高中" value="SENIOR" /></el-select>
                <el-select v-model="capability.lessonMode"><el-option label="线下" value="OFFLINE" /><el-option label="线上" value="ONLINE" /></el-select>
                <el-button text type="danger" @click="profileForm.capabilities.splice(index, 1)">删除</el-button>
              </div>
            </div>
            <el-button type="primary" :loading="saving" @click="saveProfile">{{ saveButtonText }}</el-button>
          </section>

          <aside class="card profile-preview">
            <div class="preview-cover">
              <div class="preview-avatar">
                <img v-if="profile?.avatarUrl" :src="profile.avatarUrl" alt="陪伴师个人照片" />
                <span v-else>{{ profile?.displayName?.slice(0, 1) || '伴' }}</span>
              </div>
              <span class="preview-badge">{{ profile?.approvalStatus === 'APPROVED' ? '已认证陪伴师' : '资料待审核' }}</span>
            </div>
            <div class="preview-body">
              <h2>{{ profile?.displayName }}</h2>
              <p class="preview-education">{{ profileForm.education || '填写教育背景' }}</p>
              <p class="preview-bio">{{ profileForm.bio || '填写个人介绍，让家长和学生更了解你。' }}</p>
              <div class="preview-capabilities">
                <span v-for="(capability, index) in profileForm.capabilities" :key="index">
                  {{ serviceText[capability.serviceType] }} · {{ capability.subject || gradeText[capability.gradeBand] }}
                </span>
              </div>
              <input ref="photoInput" class="photo-input" type="file" accept="image/jpeg,image/png" @change="uploadPhoto" />
              <el-button class="photo-button" :loading="uploadingPhoto" @click="choosePhoto">
                {{ profile?.avatarUrl ? '更换个人照片' : '上传个人照片' }}
              </el-button>
              <small>支持 JPG、PNG，原图最大 20 MB，上传前自动压缩</small>
            </div>
          </aside>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="applyDialog" append-to-body title="申请接单" width="560px">
      <p class="muted">向管理员说明你为什么适合这个订单。家长最终只会看到入围候选人的说明。</p>
      <el-input v-model="applyMessage" type="textarea" :rows="5" />
      <template #footer><el-button @click="applyDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitApply">提交报名</el-button></template>
    </el-dialog>
  </main>
</template>

<style scoped>
.tutor-hero { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin: 8px 0 24px; }
.eyebrow { color: var(--brand); font-size: 12px; letter-spacing: 2px; font-weight: 700; margin: 0 0 8px; }
.hero-tag { background: rgba(255,255,255,.15); color: white; border-color: rgba(255,255,255,.22); padding: 9px 14px; }
.stats { margin-bottom: 20px; }
.stats .card { position: relative; overflow: hidden; }
.stat-card { cursor: pointer; transition: transform .18s ease, box-shadow .18s ease, border-color .18s ease; }
.stat-card:hover { transform: translateY(-3px); border-color: #a9cdbd; box-shadow: var(--shadow-hover); }
.stat-card small { display: block; color: var(--muted); font-size: 12px; margin-top: 8px; }
.stats .card::after { content: ""; position: absolute; width: 72px; height: 72px; border-radius: 50%; right: -22px; top: -24px; background: rgba(24,115,99,.07); }
.workspace-tabs { background: transparent; }
.workspace-tabs :deep(.el-tabs__header) { display: none; }
.workspace-tabs :deep(.el-tabs__content) { overflow: visible; }
.subpage-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 18px; margin: 2px 0 20px; }
.subpage-head .eyebrow { margin-bottom: 6px; }
.subpage-head .page-subtitle { margin-bottom: 0; }
#order-market { scroll-margin-top: 90px; }
.order-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); gap: 14px; }
.order-card { cursor: pointer; }
.order-top, .app-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }
.progress-line { display: grid; grid-template-columns: 80px 1fr; align-items: center; margin-top: 15px; color: var(--muted); font-size: 13px; }
.application-list { display: grid; gap: 10px; }
.application { display: flex; align-items: center; justify-content: space-between; gap: 18px; }
.application p { margin: 10px 0; color: var(--muted); }
.application small { color: var(--muted); }
.review-banner p { color: var(--muted); margin: 8px 0 16px; }
.profile-layout { display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(300px, .75fr); gap: 22px; align-items: start; }
.profile-editor { min-width: 0; }
.profile-preview { padding: 0; overflow: hidden; position: sticky; top: 92px; }
.preview-cover { height: 142px; position: relative; display: flex; align-items: flex-end; padding: 0 22px; background: radial-gradient(circle at 75% 20%, rgba(213,227,122,.38), transparent 9rem), linear-gradient(135deg, #0c4b34, #1f7a58); }
.preview-cover::after { content: ""; position: absolute; width: 150px; height: 150px; border: 28px solid rgba(255,255,255,.08); border-radius: 50%; right: -55px; top: -70px; }
.preview-avatar { width: 96px; height: 96px; border-radius: 28px; transform: translateY(34px); border: 5px solid white; overflow: hidden; display: grid; place-items: center; background: #dcefd8; color: var(--brand-dark); font-size: 34px; font-weight: 850; box-shadow: 0 12px 28px rgba(15,62,52,.18); z-index: 1; }
.preview-avatar img { width: 100%; height: 100%; object-fit: cover; display: block; }
.preview-badge { margin-left: auto; margin-bottom: 18px; padding: 6px 11px; border-radius: 999px; background: rgba(255,255,255,.14); border: 1px solid rgba(255,255,255,.2); color: white; font-size: 11px; backdrop-filter: blur(8px); z-index: 1; }
.preview-body { padding: 48px 22px 24px; text-align: center; }
.preview-body h2 { margin: 0 0 5px; font-size: 22px; }
.preview-education { margin: 0; color: var(--brand); font-size: 12px; font-weight: 650; }
.preview-bio { margin: 16px 0; color: var(--muted); font-size: 13px; line-height: 1.8; white-space: pre-wrap; }
.preview-capabilities { display: flex; flex-wrap: wrap; justify-content: center; gap: 6px; margin-bottom: 20px; }
.preview-capabilities span { padding: 5px 9px; border-radius: 999px; background: #edf6f2; color: var(--brand-dark); font-size: 11px; border: 1px solid #d8e9e2; }
.photo-input { display: none; }
.photo-button { width: 100%; margin-top: 4px; }
.preview-body small { display: block; color: var(--muted); font-size: 10px; margin-top: 8px; }
.review-note { background: #fff6e8; color: #8f6423; border-radius: 10px; padding: 12px; }
.capability-head { margin-top: 24px; }
.capability-list { display: grid; gap: 10px; margin-bottom: 20px; }
.capability-row { display: grid; grid-template-columns: 1fr 1fr 1fr 1fr auto; gap: 8px; }
.service-tabs { margin-bottom: 16px; }
.completed-service-list { display: grid; gap: 14px; }
.completed-service-card { background: white; border: 1px solid var(--line); border-radius: 18px; padding: 20px 22px; box-shadow: 0 9px 24px rgba(26,68,55,.055); cursor: pointer; transition: transform .18s ease, box-shadow .18s ease, border-color .18s ease; }
.completed-service-card:hover { transform: translateY(-2px); border-color: #a9cdbd; box-shadow: var(--shadow-hover); }
.completed-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 14px; }
.completed-head h3 { margin: 4px 0 0; font-size: 19px; }
.completed-title { margin: 14px 0 12px; padding-left: 12px; border-left: 3px solid var(--brand); font-size: 16px; font-weight: 750; }
.completed-info-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; }
.completed-info-grid > div, .completed-time-grid > div { padding: 10px 12px; border-radius: 11px; background: #f6f9f7; }
.completed-info-grid span, .completed-info-grid strong, .completed-time-grid span, .completed-time-grid strong, .completed-address span, .completed-address strong { display: block; }
.completed-info-grid span, .completed-time-grid span, .completed-address span { color: var(--muted); font-size: 11px; }
.completed-info-grid strong, .completed-time-grid strong, .completed-address strong { margin-top: 4px; font-size: 13px; }
.completed-address { margin-top: 11px; padding: 11px 13px; border-radius: 11px; background: #fff9f0; border: 1px solid #f2e2c8; }
.completed-time-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 11px; }
.completed-report, .completed-feedback { margin-top: 11px; padding: 12px 13px; border-radius: 11px; }
.completed-report { background: #f1f8f4; }
.completed-feedback { background: #fff5e9; border: 1px solid #f2dfc2; }
.completed-feedback.pending { background: #f6f7f6; border-color: var(--line); }
.completed-report b, .completed-feedback b { font-size: 12px; color: var(--brand-dark); }
.completed-feedback b { color: #a35b13; }
.completed-feedback.pending b { color: var(--muted); }
.completed-report p, .completed-feedback p { margin: 6px 0 0; color: var(--muted); font-size: 13px; line-height: 1.7; white-space: pre-wrap; }
@media (max-width: 960px) { .profile-layout { grid-template-columns: 1fr; } .profile-preview { position: static; max-width: 520px; } }
@media (max-width: 760px) { .tutor-hero { flex-direction: column; } .application { align-items: flex-start; flex-direction: column; } .capability-row { grid-template-columns: 1fr 1fr; } .completed-info-grid { grid-template-columns: 1fr 1fr; } }
@media (max-width: 520px) { .completed-info-grid, .completed-time-grid { grid-template-columns: 1fr; } .completed-head { flex-direction: column; } }
</style>


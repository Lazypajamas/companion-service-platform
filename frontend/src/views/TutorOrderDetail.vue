<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, formatClock, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Appointment, OrderDetail } from '../types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref<OrderDetail>()
const reportDialog = ref(false)
const planDialog = ref(false)
const activeAppointment = ref<Appointment>()
const saving = ref(false)
const reportForm = reactive({
  studyCompletion: '',
  homeworkCompletion: '',
  focusHabit: '',
  emotionState: '',
  highlights: '',
  problems: '',
  nextPlan: ''
})
const planForm = reactive({ overallGoal: '', phasePlan: '' })

const canViewActive = computed(() => detail.value?.summary.status === 'ACTIVE')

async function load() {
  loading.value = true
  try {
    detail.value = await api.get<any, OrderDetail>(`/tutor/orders/${route.params.id}`)
    planForm.overallGoal = detail.value.growthPlan?.overallGoal || ''
    planForm.phasePlan = detail.value.growthPlan?.phasePlan || ''
  } finally {
    loading.value = false
  }
}

async function checkIn(appointment: Appointment) {
  await ElMessageBox.confirm('确认已经到达服务地点并开始本次陪伴吗？', '开始打卡', { type: 'success' })
  await api.post(`/tutor/appointments/${appointment.id}/check-in`)
  ElMessage.success('开始打卡成功')
  await load()
}

async function requestCancel(appointment: Appointment) {
  const result = await ElMessageBox.prompt('请填写取消原因。距离服务开始不足 24 小时时，管理员会进行审核。', '申请取消服务', {
    confirmButtonText: '提交申请',
    cancelButtonText: '返回',
    inputValidator: (value) => Boolean(value?.trim()) || '请填写取消原因'
  })
  await api.post(`/tutor/appointments/${appointment.id}/cancel`, { reason: result.value })
  ElMessage.success('取消申请已提交')
  await load()
}

function openComplete(appointment: Appointment) {
  activeAppointment.value = appointment
  Object.assign(reportForm, {
    studyCompletion: '', homeworkCompletion: '', focusHabit: '', emotionState: '',
    highlights: '', problems: '', nextPlan: ''
  })
  reportDialog.value = true
}

async function complete() {
  if (!activeAppointment.value || !reportForm.studyCompletion.trim()) {
    return ElMessage.warning('请填写学习完成情况')
  }
  saving.value = true
  try {
    await api.post(`/tutor/appointments/${activeAppointment.value.id}/complete`, reportForm)
    ElMessage.success('结束打卡与成长记录已提交')
    reportDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function savePlan() {
  if (!planForm.overallGoal.trim() || !planForm.phasePlan.trim()) return ElMessage.warning('请填写成长目标和阶段计划')
  saving.value = true
  try {
    await api.put(`/tutor/orders/${route.params.id}/plan`, planForm)
    ElMessage.success('成长计划已保存')
    planDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <main class="page" v-loading="loading">
    <button class="back-link" @click="router.push('/tutor')">← 返回陪伴师工作台</button>
    <template v-if="detail">
      <div class="detail-head">
        <div>
          <span class="soft-label">服务订单 #{{ detail.summary.id }}</span>
          <h1 class="page-title">{{ serviceText[detail.summary.serviceType] }}<template v-if="detail.summary.subject"> · {{ detail.summary.subject }}</template></h1>
          <p class="page-subtitle">{{ detail.summary.childName }} · {{ gradeText[detail.summary.gradeBand] }} · {{ modeText[detail.summary.lessonMode] }}</p>
        </div>
        <el-tag size="large" type="success">{{ statusText[detail.summary.status] }}</el-tag>
      </div>

      <div class="detail-grid">
        <section class="card">
          <h2>服务需求</h2>
          <dl>
            <dt>成长目标</dt><dd>{{ detail.goal }}</dd>
            <dt>当前情况</dt><dd>{{ detail.currentSituation || '未填写' }}</dd>
            <dt>期望时间</dt><dd>{{ detail.summary.scheduleText }}</dd>
            <dt v-if="detail.address">服务地址</dt><dd v-if="detail.address">{{ detail.address }}</dd>
          </dl>
        </section>
        <section class="card">
          <span class="soft-label">陪伴进度</span>
          <div class="value">{{ detail.summary.completedSessions }} / {{ detail.summary.totalSessions }}</div>
          <el-progress :percentage="Math.round(detail.summary.completedSessions / detail.summary.totalSessions * 100)" />
          <p class="muted">每次结束打卡并提交成长记录后，系统自动累计一次。</p>
        </section>
      </div>

      <section v-if="detail.applications.length" class="card section-gap">
        <div class="section-head"><h2>我的报名说明</h2></div>
        <p class="preserve">{{ detail.applications[0].message }}</p>
      </section>

      <section v-if="canViewActive" class="card section-gap">
        <div class="section-head">
          <h2>成长计划</h2>
          <el-button type="primary" plain @click="planDialog = true">{{ detail.growthPlan ? '更新计划' : '制定计划' }}</el-button>
        </div>
        <template v-if="detail.growthPlan">
          <h3>{{ detail.growthPlan.overallGoal }}</h3>
          <p class="preserve">{{ detail.growthPlan.phasePlan }}</p>
        </template>
        <div v-else class="empty">先与家长明确阶段目标，再开始持续陪伴。</div>
      </section>

      <section v-if="canViewActive" class="section-gap">
        <div class="section-head"><h2>服务安排与打卡</h2><span class="muted">请在开始和结束时完成打卡</span></div>
        <div v-if="detail.appointments.length" class="appointment-list">
          <article v-for="appointment in detail.appointments" :key="appointment.id" class="card appointment">
            <div class="appointment-head">
              <div>
                <strong>{{ formatDate(appointment.startAt) }}</strong>
                <span class="muted"> 至 {{ formatDate(appointment.endAt) }}</span>
              </div>
              <el-tag :type="appointment.status === 'COMPLETED' ? 'success' : appointment.status === 'IN_PROGRESS' ? 'warning' : 'info'">
                {{ statusText[appointment.status] }}
              </el-tag>
            </div>
            <div class="time-row">
              <span>开始：{{ formatDate(appointment.checkInAt) }}</span>
              <span>结束：{{ formatDate(appointment.checkOutAt) }}</span>
            </div>
            <div class="actions">
              <el-button v-if="appointment.status === 'SCHEDULED'" type="primary" @click="checkIn(appointment)">
                {{ formatClock(appointment.startAt) }} 计划 · 开始打卡
              </el-button>
              <el-button v-if="appointment.status === 'SCHEDULED'" type="danger" plain @click="requestCancel(appointment)">申请取消</el-button>
              <el-button v-if="appointment.status === 'IN_PROGRESS'" type="success" @click="openComplete(appointment)">结束打卡并提交反馈</el-button>
            </div>
            <div v-if="appointment.cancellationReason" class="cancel-info">
              <b>取消原因：</b>{{ appointment.cancellationReason }}
              <template v-if="appointment.adminResolution"><br /><b>管理员处理：</b>{{ appointment.adminResolution }}</template>
            </div>
            <div v-if="appointment.report" class="submitted-report">
              <strong>成长记录已提交</strong>
              <p>{{ appointment.report.studyCompletion }}</p>
            </div>
            <div v-if="appointment.status === 'COMPLETED'" class="parent-feedback-card" :class="{ pending: !appointment.parentFeedback }">
              <div class="feedback-title"><strong>家长反馈</strong><span>{{ appointment.parentFeedback ? '已收到' : '等待家长反馈' }}</span></div>
              <p>{{ appointment.parentFeedback || '家长暂未提交反馈' }}</p>
            </div>
          </article>
        </div>
        <div v-else class="card empty">管理员尚未安排具体服务时间。</div>
      </section>
    </template>

    <el-dialog v-model="planDialog" append-to-body title="成长计划" width="680px">
      <el-form label-position="top">
        <el-form-item label="总体目标"><el-input v-model="planForm.overallGoal" placeholder="例如：建立稳定的作业节奏与英语阅读信心" /></el-form-item>
        <el-form-item label="阶段计划"><el-input v-model="planForm.phasePlan" type="textarea" :rows="8" placeholder="按阶段描述关注重点、练习方法和观察指标" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="planDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="savePlan">保存计划</el-button></template>
    </el-dialog>

    <el-dialog v-model="reportDialog" append-to-body title="结束打卡与成长记录" width="760px">
      <p class="muted">这些内容将以结构化记录呈现给家长，代替微信群中的长文本总结。</p>
      <el-form label-position="top" class="report-form">
        <el-form-item label="学习完成情况 *"><el-input v-model="reportForm.studyCompletion" type="textarea" :rows="3" placeholder="完成了哪些学习任务，正确率或表现如何" /></el-form-item>
        <el-form-item label="作业完成情况"><el-input v-model="reportForm.homeworkCompletion" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="专注与习惯"><el-input v-model="reportForm.focusHabit" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="情绪状态"><el-input v-model="reportForm.emotionState" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="本次亮点"><el-input v-model="reportForm.highlights" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="需要关注的问题"><el-input v-model="reportForm.problems" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="下次计划"><el-input v-model="reportForm.nextPlan" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="reportDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="complete">确认结束打卡</el-button></template>
    </el-dialog>
  </main>
</template>

<style scoped>
.back-link { border: 0; background: transparent; color: var(--brand); cursor: pointer; padding: 0 0 16px; }
.detail-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 22px; }
dl { margin: 0; }
dt { color: var(--muted); font-size: 12px; margin-top: 16px; }
dt:first-child { margin-top: 0; }
dd { margin: 7px 0 0; line-height: 1.7; white-space: pre-wrap; }
.section-gap { margin-top: 18px; }
.appointment-list { display: grid; gap: 12px; }
.appointment-head, .time-row { display: flex; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.time-row { color: var(--muted); font-size: 13px; margin: 10px 0; }
.actions { display: flex; gap: 8px; margin-top: 14px; }
.submitted-report { margin-top: 14px; padding: 12px; border-radius: 12px; background: #f3f8f4; }
.cancel-info { margin-top: 14px; padding: 11px 13px; border-radius: 10px; background: #fff7ed; color: #925c26; line-height: 1.7; }
.submitted-report p { color: var(--muted); margin: 5px 0 0; }
.parent-feedback-card { margin-top: 12px; padding: 13px 14px; border-radius: 12px; background: #fff8ed; border: 1px solid #f4dfbe; }
.parent-feedback-card.pending { background: #f7f8f7; border-color: var(--line); }
.feedback-title { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.feedback-title strong { color: #a35b13; }
.parent-feedback-card.pending .feedback-title strong { color: var(--muted); }
.feedback-title span { color: var(--muted); font-size: 11px; }
.parent-feedback-card p { margin: 8px 0 0; color: #596961; line-height: 1.7; white-space: pre-wrap; }
.report-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 16px; }
.report-form :deep(.el-form-item:first-child), .report-form :deep(.el-form-item:last-child) { grid-column: 1 / -1; }
.preserve { white-space: pre-wrap; line-height: 1.8; color: #52645c; }
@media (max-width: 700px) { .report-form { grid-template-columns: 1fr; } .report-form :deep(.el-form-item) { grid-column: 1; } }
</style>


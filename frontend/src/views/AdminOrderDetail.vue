<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, applicationTone, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Application, OrderDetail } from '../types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref<OrderDetail>()
const scheduleDialog = ref(false)
const saving = ref(false)
const weekdayOptions = [
  { value: 1, label: '周一' },
  { value: 2, label: '周二' },
  { value: 3, label: '周三' },
  { value: 4, label: '周四' },
  { value: 5, label: '周五' },
  { value: 6, label: '周六' },
  { value: 7, label: '周日' }
]
const scheduleForm = reactive({
  startDate: '',
  endDate: '',
  startTime: '19:00:00',
  endTime: '21:00:00',
  weekdays: [1, 2, 3, 4, 5] as number[]
})

const scheduledCount = computed(() => {
  if (!scheduleForm.startDate || !scheduleForm.endDate || !scheduleForm.weekdays.length) return 0
  const start = new Date(`${scheduleForm.startDate}T12:00:00`)
  const end = new Date(`${scheduleForm.endDate}T12:00:00`)
  if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime()) || end < start) return 0
  let count = 0
  const cursor = new Date(start)
  while (cursor <= end && count <= 400) {
    const weekday = cursor.getDay() === 0 ? 7 : cursor.getDay()
    if (scheduleForm.weekdays.includes(weekday)) count++
    cursor.setDate(cursor.getDate() + 1)
  }
  return count
})

const remainingToSchedule = computed(() => {
  if (!detail.value) return 0
  const occupied = detail.value.appointments.filter((item) =>
    ['SCHEDULED', 'IN_PROGRESS'].includes(item.status)
  ).length
  return Math.max(0, detail.value.summary.totalSessions - detail.value.summary.completedSessions - occupied)
})

function returnToPreviousPage() {
  const returnTo = typeof route.query.returnTo === 'string' ? route.query.returnTo : ''
  if (returnTo.startsWith('/admin') && !returnTo.startsWith('/admin/orders/')) {
    router.push(returnTo)
    return
  }
  router.push({ path: '/admin', query: { tab: 'orders' } })
}

const statusType = computed(() => {
  if (detail.value?.summary.status === 'ACTIVE') return 'success'
  if (detail.value?.summary.status === 'RECRUITING' || detail.value?.summary.status === 'PARENT_SELECTING') return 'warning'
  return 'info'
})

async function load() {
  loading.value = true
  try {
    detail.value = await api.get<any, OrderDetail>(`/admin/orders/${route.params.id}`)
  } finally {
    loading.value = false
  }
}

async function publish() {
  await ElMessageBox.confirm('审核通过后，订单会发布给能力匹配的陪伴师报名。', '发布订单')
  await api.post(`/admin/orders/${route.params.id}/publish`)
  ElMessage.success('订单已发布')
  await load()
}

async function pushCandidate(application: Application) {
  await ElMessageBox.confirm(
    `将 ${application.tutorName} 推送给家长后，订单仍会继续招募，其他老师仍可报名。`,
    '推送候选陪伴师'
  )
  await api.post(`/admin/orders/${route.params.id}/shortlist`, { applicationIds: [application.id] })
  ElMessage.success('候选人已推送给家长')
  await load()
}

function dateString(date: Date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function openScheduleDialog() {
  const start = new Date()
  start.setHours(12, 0, 0, 0)
  start.setDate(start.getDate() + 1)
  const end = new Date(start)
  end.setDate(end.getDate() + 6)
  Object.assign(scheduleForm, {
    startDate: dateString(start),
    endDate: dateString(end),
    startTime: '19:00:00',
    endTime: '21:00:00',
    weekdays: [1, 2, 3, 4, 5]
  })
  scheduleDialog.value = true
}

async function addAppointment() {
  if (!scheduleForm.startDate || !scheduleForm.endDate) return ElMessage.warning('请选择开始和结束日期')
  if (!scheduleForm.weekdays.length) return ElMessage.warning('请至少选择一个服务星期')
  if (scheduledCount.value === 0) return ElMessage.warning('所选日期内没有符合星期条件的服务日期')
  if (scheduledCount.value > remainingToSchedule.value) {
    return ElMessage.warning(`当前最多还能安排 ${remainingToSchedule.value} 次服务`)
  }
  saving.value = true
  try {
    const result = await api.post<any, { createdCount: number }>(
      `/admin/orders/${route.params.id}/appointments/batch`,
      scheduleForm
    )
    ElMessage.success(`已一次性安排 ${result.createdCount} 次服务`)
    scheduleDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function resolveCancellation(appointmentId: number) {
  const note = '同意取消，本次不计服务次数'
  await ElMessageBox.confirm(note + '。确认继续吗？', '处理取消申请', { type: 'warning' })
  await api.post(`/admin/appointments/${appointmentId}/resolve-cancel`, { action: 'CANCEL', note })
  ElMessage.success('取消申请已处理')
  await load()
}

async function adminCancelAppointment(appointmentId: number) {
  const result = await ElMessageBox.prompt('请填写取消本次服务的原因。取消后不会扣除服务次数。', '取消本次服务', {
    confirmButtonText: '确认取消',
    cancelButtonText: '返回',
    inputValidator: (value) => Boolean(value?.trim()) || '请填写取消原因'
  })
  await api.post(`/admin/appointments/${appointmentId}/cancel`, { reason: result.value })
  ElMessage.success('本次服务已取消，未扣减服务次数')
  await load()
}

async function cancelOrder() {
  const result = await ElMessageBox.prompt('请填写取消该服务订单的原因。', '取消服务订单', {
    confirmButtonText: '确认取消',
    cancelButtonText: '返回',
    inputValidator: (value) => Boolean(value?.trim()) || '请填写取消原因'
  })
  await api.post(`/admin/orders/${route.params.id}/cancel`, { reason: result.value })
  ElMessage.success('订单已取消')
  await load()
}

onMounted(load)
</script>

<template>
  <main class="page" v-loading="loading">
    <button class="back-link" @click="returnToPreviousPage">← 返回上一页</button>
    <template v-if="detail">
      <div class="detail-head">
        <div>
          <span class="soft-label">运营订单 #{{ detail.summary.id }}</span>
          <h1 class="page-title">{{ serviceText[detail.summary.serviceType] }}<template v-if="detail.summary.subject"> · {{ detail.summary.subject }}</template></h1>
          <p class="page-subtitle">{{ detail.summary.parentName }} 的订单 · {{ detail.summary.childName }} · {{ gradeText[detail.summary.gradeBand] }}</p>
        </div>
        <el-tag size="large" :type="statusType">{{ statusText[detail.summary.status] }}</el-tag>
      </div>

      <div class="action-bar card">
        <div><strong>当前状态：{{ statusText[detail.summary.status] }}</strong><p>{{ detail.summary.status === 'SUBMITTED' ? '审核需求后发布给陪伴师。' : detail.summary.status === 'RECRUITING' ? '可继续接收报名，并逐位推送候选人给家长。' : detail.summary.status === 'PARENT_SELECTING' ? '等待家长选择陪伴师。' : '服务已匹配，可以安排具体时间。' }}</p></div>
        <el-button v-if="detail.summary.status === 'SUBMITTED'" type="primary" @click="publish">审核并发布</el-button>
        <el-button v-if="detail.summary.status === 'ACTIVE'" type="primary" @click="openScheduleDialog">批量安排服务</el-button>
        <el-button
          v-if="!['COMPLETED', 'CANCELLED'].includes(detail.summary.status)"
          type="danger"
          plain
          @click="cancelOrder"
        >取消订单</el-button>
      </div>

      <div class="detail-grid section-gap">
        <section class="card">
          <h2>订单需求</h2>
          <dl>
            <dt>成长目标</dt><dd>{{ detail.goal }}</dd>
            <dt>当前情况</dt><dd>{{ detail.currentSituation || '未填写' }}</dd>
            <dt>期望时间</dt><dd>{{ detail.summary.scheduleText }}</dd>
            <dt>授课方式</dt><dd>{{ modeText[detail.summary.lessonMode] }}</dd>
            <dt v-if="detail.address">服务地址</dt><dd v-if="detail.address">{{ detail.address }}</dd>
            <dt>服务次数</dt><dd>{{ detail.summary.completedSessions }} / {{ detail.summary.totalSessions }}</dd>
            <dt>最终陪伴师</dt><dd>{{ detail.summary.tutorName || '尚未选择' }}</dd>
          </dl>
        </section>
        <section class="card">
          <h2>运营记录</h2>
          <p class="muted">订单由家长提交，经管理员发布后进入陪伴师报名池，再由管理员筛选候选人并提交家长选择。</p>
          <el-timeline>
            <el-timeline-item :timestamp="formatDate(detail.summary.createdAt)" color="#1f7a68">家长提交需求</el-timeline-item>
            <el-timeline-item v-if="detail.summary.status !== 'SUBMITTED'" color="#1f7a68">管理员发布订单</el-timeline-item>
            <el-timeline-item v-if="detail.applications.some(a => ['SHORTLISTED','SELECTED','REJECTED_BY_PARENT'].includes(a.status))" color="#1f7a68">管理员已推送候选人，招聘继续</el-timeline-item>
            <el-timeline-item v-if="['ACTIVE','COMPLETED'].includes(detail.summary.status)" color="#b8d96f">家长确认陪伴师</el-timeline-item>
          </el-timeline>
        </section>
      </div>

      <section class="card section-gap">
        <div class="section-head"><h2>陪伴师报名（{{ detail.applications.length }}）</h2><span class="muted">{{ detail.summary.status === 'RECRUITING' ? '可逐位推送，全部推送后仍可继续接收报名' : '' }}</span></div>
        <div v-if="detail.applications.length" class="applications">
          <article v-for="application in detail.applications" :key="application.id" class="application">
            <div class="app-body">
              <div class="app-title">
                <strong>{{ application.tutorName }}</strong>
                <div class="app-actions">
                  <el-tag class="application-status" :class="applicationTone(application.status)">{{ statusText[application.status] }}</el-tag>
                  <el-button
                    v-if="detail.summary.status === 'RECRUITING' && application.status === 'APPLIED'"
                    size="small"
                    type="primary"
                    @click="pushCandidate(application)"
                  >推送给家长</el-button>
                </div>
              </div>
              <p class="education">{{ application.education }}</p>
              <p>“{{ application.message }}”</p>
              <small>{{ formatDate(application.appliedAt) }}</small>
            </div>
          </article>
        </div>
        <div v-else class="empty">还没有陪伴师报名。</div>
      </section>

      <section v-if="detail.summary.status === 'ACTIVE' || detail.summary.status === 'COMPLETED'" class="section-gap">
        <div class="section-head"><h2>服务计划与打卡</h2></div>
        <div v-if="detail.appointments.length" class="appointment-list">
          <article v-for="appointment in detail.appointments" :key="appointment.id" class="card appointment">
            <div class="appointment-head">
              <strong>{{ formatDate(appointment.startAt) }} 至 {{ formatDate(appointment.endAt) }}</strong>
              <el-tag>{{ statusText[appointment.status] }}</el-tag>
            </div>
            <div class="time-row"><span>开始打卡：{{ formatDate(appointment.checkInAt) }}</span><span>结束打卡：{{ formatDate(appointment.checkOutAt) }}</span></div>
            <div v-if="appointment.cancellationReason" class="cancel-info"><b>取消原因：</b>{{ appointment.cancellationReason }}</div>
            <div v-if="appointment.status === 'CANCEL_REVIEW'" class="cancel-actions">
              <el-button type="primary" @click="resolveCancellation(appointment.id)">同意取消</el-button>
            </div>
            <div v-if="appointment.status === 'SCHEDULED'" class="cancel-actions">
              <el-button type="danger" plain @click="adminCancelAppointment(appointment.id)">取消本次服务</el-button>
            </div>
            <div v-if="appointment.report" class="report-summary"><b>成长记录</b><p>{{ appointment.report.studyCompletion }}</p></div>
            <div v-if="appointment.status === 'COMPLETED'" class="admin-feedback-card" :class="{ pending: !appointment.parentFeedback }">
              <strong>家长反馈</strong>
              <p>{{ appointment.parentFeedback || '家长暂未提交反馈' }}</p>
            </div>
          </article>
        </div>
        <div v-else class="card empty">尚未安排服务时间。</div>
      </section>
    </template>

    <el-dialog v-model="scheduleDialog" append-to-body title="批量安排服务时间" width="680px">
      <el-form label-position="top">
        <div class="schedule-date-grid">
          <el-form-item label="开始日期">
            <el-date-picker v-model="scheduleForm.startDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
          <el-form-item label="结束日期">
            <el-date-picker v-model="scheduleForm.endDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
          </el-form-item>
        </div>
        <el-form-item label="每周服务日">
          <el-checkbox-group v-model="scheduleForm.weekdays" class="weekday-group">
            <el-checkbox-button v-for="day in weekdayOptions" :key="day.value" :value="day.value">{{ day.label }}</el-checkbox-button>
          </el-checkbox-group>
        </el-form-item>
        <div class="schedule-date-grid">
          <el-form-item label="每天开始时间">
            <el-time-picker v-model="scheduleForm.startTime" value-format="HH:mm:ss" format="HH:mm" style="width:100%" />
          </el-form-item>
          <el-form-item label="每天结束时间">
            <el-time-picker v-model="scheduleForm.endTime" value-format="HH:mm:ss" format="HH:mm" style="width:100%" />
          </el-form-item>
        </div>
      </el-form>
      <div class="schedule-preview" :class="{ invalid: scheduledCount > remainingToSchedule }">
        <div><span>本次将生成</span><strong>{{ scheduledCount }} 次服务</strong></div>
        <div><span>当前还可安排</span><strong>{{ remainingToSchedule }} 次</strong></div>
      </div>
      <el-alert
        v-if="scheduledCount > remainingToSchedule"
        title="选择的日期超过订单剩余可安排次数，请缩短日期范围或减少服务日。"
        type="warning"
        :closable="false"
        show-icon
        class="schedule-warning"
      />
      <template #footer>
        <el-button @click="scheduleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="scheduledCount === 0 || scheduledCount > remainingToSchedule" @click="addAppointment">确认批量安排</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.back-link { border: 0; background: transparent; color: var(--brand); cursor: pointer; padding: 0 0 16px; }
.detail-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 22px; }
.action-bar { display: flex; align-items: center; justify-content: space-between; gap: 18px; }
.action-bar p { color: var(--muted); margin: 5px 0 0; }
.section-gap { margin-top: 18px; }
dl { margin: 0; }
dt { color: var(--muted); font-size: 12px; margin-top: 16px; }
dt:first-child { margin-top: 0; }
dd { margin: 7px 0 0; line-height: 1.7; white-space: pre-wrap; }
.applications { display: grid; gap: 10px; }
.application { display: flex; gap: 12px; padding: 14px; border: 1px solid var(--line); border-radius: 14px; }
.app-body { flex: 1; }
.app-actions { display: flex; align-items: center; gap: 8px; }
.app-title, .appointment-head, .time-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.application p { color: var(--muted); margin: 8px 0; line-height: 1.6; }
.application small, .time-row { color: var(--muted); font-size: 12px; }
.education { color: var(--brand) !important; font-size: 13px; }
.appointment-list { display: grid; gap: 10px; }
.report-summary { margin-top: 12px; background: #f5f9f5; padding: 12px; border-radius: 10px; }
.report-summary p { color: var(--muted); margin: 5px 0 0; }
.admin-feedback-card { margin-top: 12px; padding: 12px 14px; border-radius: 11px; background: #fff8ed; border: 1px solid #f4dfbe; }
.admin-feedback-card.pending { background: #f7f8f7; border-color: var(--line); }
.admin-feedback-card strong { color: #a35b13; font-size: 13px; }
.admin-feedback-card.pending strong { color: var(--muted); }
.admin-feedback-card p { margin: 6px 0 0; color: #596961; line-height: 1.7; white-space: pre-wrap; }
.cancel-info { margin-top: 12px; padding: 10px 12px; border-radius: 10px; background: #fff7ed; color: #925c26; }
.cancel-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }
.schedule-date-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.weekday-group { display: flex; flex-wrap: wrap; }
.schedule-preview { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-top: 4px; padding: 14px; border-radius: 13px; background: #f0f8f3; }
.schedule-preview > div { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.schedule-preview span { color: var(--muted); font-size: 12px; }
.schedule-preview strong { color: var(--brand-dark); font-size: 18px; }
.schedule-preview.invalid { background: #fff5e8; }
.schedule-preview.invalid strong { color: #c96a17; }
.schedule-warning { margin-top: 12px; }
@media (max-width: 700px) { .action-bar { align-items: flex-start; flex-direction: column; } }
@media (max-width: 600px) { .schedule-date-grid, .schedule-preview { grid-template-columns: 1fr; } }
</style>


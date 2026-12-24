<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Application, OrderDetail } from '../types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref<OrderDetail>()
const scheduleDialog = ref(false)
const saving = ref(false)
const scheduleForm = reactive({ startAt: '', endAt: '' })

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

async function addAppointment() {
  if (!scheduleForm.startAt || !scheduleForm.endAt) return ElMessage.warning('请选择服务开始与结束时间')
  saving.value = true
  try {
    await api.post(`/admin/orders/${route.params.id}/appointments`, scheduleForm)
    ElMessage.success('服务安排已创建')
    scheduleDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function resolveCancellation(appointmentId: number, action: 'CANCEL' | 'MARK_MISSED') {
  const note = action === 'CANCEL' ? '同意取消，本次不计次' : '按缺席处理，本次计入服务次数'
  await ElMessageBox.confirm(note + '。确认继续吗？', '处理取消申请', { type: 'warning' })
  await api.post(`/admin/appointments/${appointmentId}/resolve-cancel`, { action, note })
  ElMessage.success('取消申请已处理')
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

function applicationTag(status: string) {
  if (status === 'SELECTED') return 'success'
  if (status === 'SHORTLISTED') return 'warning'
  if (status === 'APPLIED') return ''
  return 'info'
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
        <el-button v-if="detail.summary.status === 'ACTIVE'" type="primary" @click="scheduleDialog = true">安排服务时间</el-button>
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
                  <el-tag :type="applicationTag(application.status)">{{ statusText[application.status] }}</el-tag>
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
              <el-button type="danger" plain @click="resolveCancellation(appointment.id, 'MARK_MISSED')">按缺席扣次</el-button>
              <el-button type="primary" @click="resolveCancellation(appointment.id, 'CANCEL')">同意取消</el-button>
            </div>
            <div v-if="appointment.report" class="report-summary"><b>成长记录</b><p>{{ appointment.report.studyCompletion }}</p></div>
          </article>
        </div>
        <div v-else class="card empty">尚未安排服务时间。</div>
      </section>
    </template>

    <el-dialog v-model="scheduleDialog" append-to-body title="安排服务时间" width="560px">
      <el-form label-position="top">
        <el-form-item label="开始时间"><el-date-picker v-model="scheduleForm.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width:100%" /></el-form-item>
        <el-form-item label="结束时间"><el-date-picker v-model="scheduleForm.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width:100%" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="scheduleDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="addAppointment">创建安排</el-button></template>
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
.cancel-info { margin-top: 12px; padding: 10px 12px; border-radius: 10px; background: #fff7ed; color: #925c26; }
.cancel-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }
@media (max-width: 700px) { .action-bar { align-items: flex-start; flex-direction: column; } }
</style>


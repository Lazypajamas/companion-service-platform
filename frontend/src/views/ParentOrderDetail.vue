<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Application, Appointment, OrderDetail } from '../types'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const detail = ref<OrderDetail>()
const feedbacks = ref<Record<number, string>>({})

function returnToOrders() {
  const returnTo = typeof route.query.returnTo === 'string' ? route.query.returnTo : ''
  router.push(returnTo.startsWith('/parent') ? returnTo : '/parent?tab=orders')
}

async function load() {
  loading.value = true
  try {
    detail.value = await api.get<any, OrderDetail>(`/parent/orders/${route.params.id}`)
  } finally {
    loading.value = false
  }
}

async function selectTutor(application: Application) {
  await ElMessageBox.confirm(`确认选择 ${application.tutorName} 作为本订单的陪伴师吗？`, '确认陪伴师', { type: 'warning' })
  await api.post(`/parent/orders/${route.params.id}/select-tutor`, { applicationId: application.id })
  ElMessage.success('已确认陪伴师')
  await load()
}

async function sendFeedback(appointment: Appointment) {
  const feedback = feedbacks.value[appointment.id]
  if (!feedback?.trim()) return ElMessage.warning('请填写反馈内容')
  await api.post(`/parent/appointments/${appointment.id}/feedback`, { feedback })
  ElMessage.success('反馈已提交')
  await load()
}

async function requestCancel(appointment: Appointment) {
  const result = await ElMessageBox.prompt('请填写取消原因。距离服务开始不足 24 小时时，管理员会进行审核。', '申请取消服务', {
    confirmButtonText: '提交申请',
    cancelButtonText: '返回',
    inputValidator: (value) => Boolean(value?.trim()) || '请填写取消原因'
  })
  await api.post(`/parent/appointments/${appointment.id}/cancel`, { reason: result.value })
  ElMessage.success('取消申请已提交')
  await load()
}

async function cancelOrder() {
  const result = await ElMessageBox.prompt('请填写取消整个服务需求的原因。', '取消服务订单', {
    confirmButtonText: '确认取消',
    cancelButtonText: '返回',
    inputValidator: (value) => Boolean(value?.trim()) || '请填写取消原因'
  })
  await api.post(`/parent/orders/${route.params.id}/cancel`, { reason: result.value })
  ElMessage.success('订单已取消')
  await load()
}

onMounted(load)
</script>

<template>
  <main class="page" v-loading="loading">
    <button class="back-link" @click="returnToOrders">← 返回我的订单</button>
    <template v-if="detail">
      <header class="detail-head">
        <div>
          <span class="soft-label">订单 #{{ detail.summary.id }}</span>
          <h1 class="page-title">{{ serviceText[detail.summary.serviceType] }}<template v-if="detail.summary.subject"> · {{ detail.summary.subject }}</template></h1>
          <p class="page-subtitle">{{ detail.summary.childName }} · {{ gradeText[detail.summary.gradeBand] }} · {{ modeText[detail.summary.lessonMode] }}</p>
        </div>
        <div class="head-actions">
          <el-button
            v-if="['SUBMITTED', 'RECRUITING', 'PARENT_SELECTING'].includes(detail.summary.status)"
            type="danger"
            plain
            @click="cancelOrder"
          >取消订单</el-button>
          <el-tag size="large" type="success">{{ statusText[detail.summary.status] }}</el-tag>
        </div>
      </header>

      <div class="detail-grid">
        <section class="card">
          <h2>服务需求</h2>
          <dl>
            <dt>成长目标</dt><dd>{{ detail.goal }}</dd>
            <dt>当前情况</dt><dd>{{ detail.currentSituation || '未填写' }}</dd>
            <dt>期望时间</dt><dd>{{ detail.summary.scheduleText }}</dd>
            <dt v-if="detail.address">服务地址</dt><dd v-if="detail.address">{{ detail.address }}</dd>
            <dt>服务进度</dt><dd>{{ detail.summary.completedSessions }} / {{ detail.summary.totalSessions }} 次</dd>
          </dl>
        </section>
        <section class="card progress-card">
          <span class="soft-label">本次服务进度</span>
          <el-progress
            type="dashboard"
            :percentage="Math.round(detail.summary.completedSessions / detail.summary.totalSessions * 100)"
            color="#1f7a68"
          />
          <p>{{ detail.summary.tutorName ? `陪伴师：${detail.summary.tutorName}` : '等待管理员推荐陪伴师' }}</p>
        </section>
      </div>

      <section
        v-if="detail.applications.length && ['RECRUITING', 'PARENT_SELECTING'].includes(detail.summary.status)"
        class="card section-gap"
      >
        <div class="section-head"><h2>管理员推荐的陪伴师</h2><span class="muted">招聘仍可能继续，你可以随时选择</span></div>
        <el-alert
          title="管理员仍可能继续推送新的候选人；在你最终确认前，其他老师也仍可报名。"
          type="info"
          :closable="false"
          show-icon
          class="candidate-tip"
        />
        <div class="candidate-grid">
          <article v-for="candidate in detail.applications" :key="candidate.id" class="candidate">
            <div class="candidate-avatar">
              <img v-if="candidate.tutorAvatarUrl" :src="candidate.tutorAvatarUrl" :alt="`${candidate.tutorName}的照片`" />
              <span v-else>{{ candidate.tutorName.slice(0, 1) }}</span>
            </div>
            <div class="candidate-main">
              <h3>{{ candidate.tutorName }}</h3>
              <p class="education">{{ candidate.education }}</p>
              <p>“{{ candidate.message }}”</p>
            </div>
            <el-button type="primary" @click="selectTutor(candidate)">选择这位陪伴师</el-button>
          </article>
        </div>
      </section>

      <section v-if="detail.growthPlan" class="card section-gap">
        <div class="section-head"><h2>成长计划</h2><span class="muted">{{ formatDate(detail.growthPlan.updatedAt) }}</span></div>
        <h3>{{ detail.growthPlan.overallGoal }}</h3>
        <p class="preserve">{{ detail.growthPlan.phasePlan }}</p>
      </section>

      <section class="section-gap">
        <div class="section-head"><h2>服务与成长反馈</h2></div>
        <div v-if="detail.appointments.length" class="appointment-list">
          <article v-for="appointment in detail.appointments" :key="appointment.id" class="card appointment">
            <div class="appointment-head">
              <div><strong>{{ formatDate(appointment.startAt) }}</strong><span class="muted"> 至 {{ formatDate(appointment.endAt) }}</span></div>
              <el-tag>{{ statusText[appointment.status] }}</el-tag>
            </div>
            <div class="time-row">
              <span>开始打卡：{{ formatDate(appointment.checkInAt) }}</span>
              <span>结束打卡：{{ formatDate(appointment.checkOutAt) }}</span>
            </div>
            <div v-if="appointment.cancellationReason" class="cancel-info">
              <b>取消原因：</b>{{ appointment.cancellationReason }}
              <template v-if="appointment.adminResolution"><br /><b>管理员处理：</b>{{ appointment.adminResolution }}</template>
            </div>
            <div v-if="appointment.report" class="report">
              <div><b>学习完成情况</b><p>{{ appointment.report.studyCompletion }}</p></div>
              <div><b>作业完成情况</b><p>{{ appointment.report.homeworkCompletion || '未填写' }}</p></div>
              <div><b>专注与习惯</b><p>{{ appointment.report.focusHabit || '未填写' }}</p></div>
              <div><b>情绪状态</b><p>{{ appointment.report.emotionState || '未填写' }}</p></div>
              <div><b>亮点</b><p>{{ appointment.report.highlights || '未填写' }}</p></div>
              <div><b>需要关注</b><p>{{ appointment.report.problems || '未填写' }}</p></div>
              <div><b>下次计划</b><p>{{ appointment.report.nextPlan || '未填写' }}</p></div>
            </div>
            <div v-if="appointment.status === 'SCHEDULED'" class="feedback-box">
              <span class="muted">如需取消，请提前提交申请。</span>
              <el-button type="danger" plain @click="requestCancel(appointment)">申请取消</el-button>
            </div>
            <div v-if="appointment.status === 'COMPLETED'" class="feedback-box">
              <p v-if="appointment.parentFeedback"><b>我的反馈：</b>{{ appointment.parentFeedback }}</p>
              <template v-else>
                <el-input v-model="feedbacks[appointment.id]" type="textarea" :rows="2" placeholder="记录你对本次陪伴的反馈" />
                <el-button type="primary" plain @click="sendFeedback(appointment)">提交反馈</el-button>
              </template>
            </div>
          </article>
        </div>
        <div v-else class="card empty">管理员尚未安排服务时间。</div>
      </section>
    </template>
  </main>
</template>

<style scoped>
.back-link { border: 0; background: transparent; color: var(--brand); cursor: pointer; padding: 0 0 16px; }
.detail-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 22px; }
.head-actions { display: flex; align-items: center; gap: 10px; }
dl { margin: 0; }
dt { color: var(--muted); font-size: 12px; margin-top: 16px; }
dt:first-child { margin-top: 0; }
dd { margin: 7px 0 0; line-height: 1.7; white-space: pre-wrap; }
.progress-card { display: flex; flex-direction: column; align-items: center; justify-content: center; }
.progress-card p { color: var(--muted); }
.section-gap { margin-top: 18px; }
.candidate-grid, .appointment-list { display: grid; gap: 12px; }
.candidate-tip { margin-bottom: 14px; }
.candidate { display: grid; grid-template-columns: auto 1fr auto; gap: 15px; align-items: center; padding: 17px; border: 1px solid var(--line); border-radius: 16px; background: #fbfdfb; }
.candidate-avatar { width: 50px; height: 50px; border-radius: 50%; display: grid; place-items: center; background: #dcebd1; color: var(--brand-dark); font-size: 20px; font-weight: 800; }
.candidate-avatar { overflow: hidden; }
.candidate-avatar img { width: 100%; height: 100%; object-fit: cover; }
.candidate-main h3 { margin: 0; }
.candidate-main p { margin: 7px 0 0; line-height: 1.6; color: var(--muted); }
.education { color: var(--brand) !important; font-size: 13px; }
.appointment-head, .time-row, .feedback-box { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.time-row { color: var(--muted); font-size: 13px; margin: 10px 0 16px; }
.cancel-info { margin-bottom: 14px; padding: 11px 13px; border-radius: 10px; background: #fff7ed; color: #925c26; line-height: 1.7; }
.report { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; background: #f7faf7; border-radius: 12px; padding: 14px; }
.report b { color: var(--brand-dark); font-size: 13px; }
.report p { margin: 5px 0 0; color: var(--muted); line-height: 1.65; white-space: pre-wrap; }
.feedback-box { border-top: 1px solid var(--line); margin-top: 16px; padding-top: 14px; }
.feedback-box p { margin: 0; color: var(--muted); }
.preserve { white-space: pre-wrap; color: #52645c; line-height: 1.8; }
@media (max-width: 700px) { .candidate { grid-template-columns: auto 1fr; } .candidate .el-button { grid-column: 1 / -1; } .report { grid-template-columns: 1fr; } }
</style>


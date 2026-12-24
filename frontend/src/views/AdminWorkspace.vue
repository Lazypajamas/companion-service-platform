<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useRoute } from 'vue-router'
import { watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api, formatDate, gradeText, serviceText, statusText } from '../api'
import type { CancelReview, Dashboard, OrderSummary, StudentListItem, TutorProfile } from '../types'

const router = useRouter()
const route = useRoute()
const tab = ref('home')
type DashboardSelection = 'HOME' | 'ALL' | 'SUBMITTED' | 'RECRUITING' | 'ACTIVE' | 'COMPLETED' | 'TUTORS' | 'CANCEL'
const dashboardSelection = ref<DashboardSelection>('HOME')
const orderFilter = ref<'ALL' | 'SUBMITTED' | 'RECRUITING' | 'ACTIVE' | 'COMPLETED'>('ALL')
const loading = ref(true)
const dashboard = ref<Dashboard>({ totalOrders: 0, recruitingOrders: 0, activeOrders: 0, completedSessions: 0, pendingTutors: 0 })
const orders = ref<OrderSummary[]>([])
const tutors = ref<TutorProfile[]>([])
const students = ref<StudentListItem[]>([])
const cancelReviews = ref<CancelReview[]>([])
const reviewDialog = ref(false)
const currentTutor = ref<TutorProfile>()
const reviewForm = reactiveReview()
const saving = ref(false)
const filteredOrders = computed(() =>
  orderFilter.value === 'ALL'
    ? orders.value
    : orders.value.filter((order) => order.status === orderFilter.value)
)
const completedOrderCount = computed(() => orders.value.filter((order) => order.status === 'COMPLETED').length)

function reactiveReview() {
  return { status: 'APPROVED' as 'APPROVED' | 'REJECTED', note: '' }
}

async function load() {
  loading.value = true
  try {
    ;[dashboard.value, orders.value, tutors.value, students.value, cancelReviews.value] = await Promise.all([
      api.get<any, Dashboard>('/admin/dashboard'),
      api.get<any, OrderSummary[]>('/admin/orders'),
      api.get<any, TutorProfile[]>('/admin/tutors'),
      api.get<any, StudentListItem[]>('/admin/students'),
      api.get<any, CancelReview[]>('/admin/cancel-reviews')
    ])
  } finally {
    loading.value = false
  }
}

function statusType(status: string) {
  if (status === 'ACTIVE' || status === 'APPROVED') return 'success'
  if (status === 'RECRUITING' || status === 'PARENT_SELECTING' || status === 'PENDING') return 'warning'
  if (status === 'REJECTED') return 'danger'
  return 'info'
}

function openReview(tutor: TutorProfile, status: 'APPROVED' | 'REJECTED') {
  currentTutor.value = tutor
  reviewForm.status = status
  reviewForm.note = ''
  reviewDialog.value = true
}

async function submitReview() {
  if (!currentTutor.value) return
  saving.value = true
  try {
    await api.post(`/admin/tutors/${currentTutor.value.id}/review`, reviewForm)
    ElMessage.success(reviewForm.status === 'APPROVED' ? '已通过审核' : '已驳回资料')
    reviewDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function resolveCancel(item: CancelReview, action: 'CANCEL' | 'MARK_MISSED') {
  const note = action === 'CANCEL' ? '同意取消，本次不计次' : '按缺席处理，本次计入服务次数'
  await ElMessageBox.confirm(`${item.childName} · ${formatDate(item.startAt)}\n${note}。`, '处理取消申请', {
    type: 'warning'
  })
  await api.post(`/admin/appointments/${item.appointmentId}/resolve-cancel`, { action, note })
  ElMessage.success('取消申请已处理')
  await load()
}

function filterOrders(selection: 'ALL' | 'SUBMITTED' | 'RECRUITING' | 'ACTIVE' | 'COMPLETED') {
  dashboardSelection.value = selection
  orderFilter.value = selection
  selectTab('orders')
}

function openTutorQueue() {
  dashboardSelection.value = 'TUTORS'
  selectTab('tutors')
}

function openCancelQueue() {
  dashboardSelection.value = 'CANCEL'
  selectTab('cancel')
}

function clearOrderFilter() {
  dashboardSelection.value = 'ALL'
  orderFilter.value = 'ALL'
}

function selectTab(name: 'home' | 'orders' | 'tutors' | 'students' | 'cancel') {
  tab.value = name
  router.replace({ path: '/admin', query: name === 'home' ? {} : { tab: name } })
}

function applyRouteTab() {
  const value = String(route.query.tab || 'home')
  tab.value = ['orders', 'tutors', 'students', 'cancel'].includes(value) ? value : 'home'
  if (tab.value === 'home') {
    dashboardSelection.value = 'HOME'
  } else if (tab.value === 'tutors') {
    dashboardSelection.value = 'TUTORS'
  } else if (tab.value === 'cancel') {
    dashboardSelection.value = 'CANCEL'
  } else if (tab.value === 'students') {
    dashboardSelection.value = 'HOME'
  } else {
    dashboardSelection.value = orderFilter.value
  }
}

onMounted(load)
watch(() => route.query.tab, applyRouteTab, { immediate: true })
</script>

<template>
  <main class="page" v-loading="loading">
    <div v-if="tab === 'home'" class="admin-head">
      <div>
        <p class="eyebrow">机构运营中心</p>
        <h1 class="page-title">把真实需求交给合适的陪伴师</h1>
        <p class="page-subtitle">审核订单、筛选候选人，并持续查看服务完成情况。</p>
      </div>
      <div class="admin-head-status"><i></i><div><strong>服务运行正常</strong><span>订单与消息实时同步</span></div></div>
    </div>

    <section v-if="tab === 'home'" class="grid grid-3 stats">
      <div class="card stat-card" :class="{ active: dashboardSelection === 'ALL' }" @click="filterOrders('ALL')">
        <span class="soft-label">全部订单</span><div class="value">{{ dashboard.totalOrders }}</div><small>点击查看全部</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'RECRUITING' }" @click="filterOrders('RECRUITING')">
        <span class="soft-label">招募中</span><div class="value">{{ orders.filter(o => o.status === 'RECRUITING').length }}</div><small>点击筛选招募订单</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'ACTIVE' }" @click="filterOrders('ACTIVE')">
        <span class="soft-label">进行中的服务</span><div class="value">{{ orders.filter(o => o.status === 'ACTIVE').length }}</div><small>点击筛选服务中订单</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'TUTORS' }" @click="openTutorQueue">
        <span class="soft-label">待审核陪伴师</span><div class="value">{{ dashboard.pendingTutors }}</div><small>点击进入审核列表</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'CANCEL' }" @click="openCancelQueue">
        <span class="soft-label">待处理取消</span><div class="value">{{ cancelReviews.length }}</div><small>点击进入取消审核</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'COMPLETED' }" @click="filterOrders('COMPLETED')">
        <span class="soft-label">已完成订单</span><div class="value">{{ completedOrderCount }}</div><small>累计完成 {{ dashboard.completedSessions }} 次服务</small>
      </div>
    </section>

    <el-tabs v-model="tab" class="admin-tabs">
      <el-tab-pane :label="`服务订单 (${orders.length})`" name="orders">
        <section class="card">
          <div class="section-head">
            <h2>服务订单</h2>
            <span class="muted">共 {{ orders.length }} 个订单</span>
          </div>
          <div v-if="orderFilter !== 'ALL'" class="filter-row">
            <span>当前筛选：<strong>{{ statusText[orderFilter] }}</strong>，共 {{ filteredOrders.length }} 个订单</span>
            <el-button text type="primary" @click="clearOrderFilter">清除筛选</el-button>
          </div>
          <el-table :data="filteredOrders" style="width:100%" @row-click="(row: OrderSummary) => router.push(`/admin/orders/${row.id}`)">
            <el-table-column prop="id" label="订单" width="80"><template #default="{ row }">#{{ row.id }}</template></el-table-column>
            <el-table-column label="服务" min-width="170"><template #default="{ row }">{{ serviceText[row.serviceType] }}<span v-if="row.subject"> · {{ row.subject }}</span></template></el-table-column>
            <el-table-column label="孩子" min-width="110"><template #default="{ row }">{{ row.childName }} · {{ gradeText[row.gradeBand] }}</template></el-table-column>
            <el-table-column prop="scheduleText" label="期望时间" min-width="180" />
            <el-table-column label="陪伴师" min-width="100"><template #default="{ row }">{{ row.tutorName || '待选择' }}</template></el-table-column>
            <el-table-column label="状态" width="120"><template #default="{ row }"><el-tag :type="statusType(row.status)">{{ statusText[row.status] }}</el-tag></template></el-table-column>
            <el-table-column label="创建时间" width="150"><template #default="{ row }">{{ formatDate(row.createdAt) }}</template></el-table-column>
          </el-table>
        </section>
      </el-tab-pane>

      <el-tab-pane :label="`教师列表 (${tutors.length})`" name="tutors">
        <section class="card">
          <div class="section-head">
            <h2>教师列表</h2>
            <span class="muted">待审核 {{ tutors.filter(t => t.approvalStatus === 'PENDING').length }} 人</span>
          </div>
          <el-table :data="tutors" style="width:100%">
            <el-table-column label="教师" min-width="150">
              <template #default="{ row }">
                <div class="teacher-cell"><div class="avatar">{{ row.displayName.slice(0, 1) }}</div><div><strong>{{ row.displayName }}</strong><div class="muted small">{{ row.education }}</div></div></div>
              </template>
            </el-table-column>
            <el-table-column prop="bio" label="个人介绍" min-width="240" show-overflow-tooltip />
            <el-table-column label="服务能力" min-width="280">
              <template #default="{ row }">
                <div class="cap-list">
                  <el-tag v-for="cap in row.capabilities" :key="`${cap.serviceType}-${cap.subject}-${cap.gradeBand}-${cap.lessonMode}`" effect="plain">
                    {{ serviceText[cap.serviceType] }} · {{ cap.subject || gradeText[cap.gradeBand] }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="statusType(row.approvalStatus)">{{ statusText[row.approvalStatus] }}</el-tag></template></el-table-column>
            <el-table-column label="操作" width="180">
              <template #default="{ row }">
                <div v-if="row.approvalStatus !== 'APPROVED'" class="review-actions">
                  <el-button size="small" type="primary" @click="openReview(row, 'APPROVED')">通过</el-button>
                  <el-button size="small" type="danger" plain @click="openReview(row, 'REJECTED')">驳回</el-button>
                </div>
                <span v-else class="muted small">已认证</span>
              </template>
            </el-table-column>
          </el-table>
        </section>
      </el-tab-pane>

      <el-tab-pane :label="`学生列表 (${students.length})`" name="students">
        <section class="card">
          <div class="section-head">
            <h2>学生列表</h2>
            <span class="muted">按年级排序，展示学生档案与家长信息</span>
          </div>
          <el-table :data="students" style="width:100%">
            <el-table-column prop="name" label="学生" min-width="110" />
            <el-table-column label="年级" width="90"><template #default="{ row }">{{ gradeText[row.gradeBand] }}</template></el-table-column>
            <el-table-column label="家长" min-width="150"><template #default="{ row }"><div>{{ row.parentName }}</div><div class="muted small">{{ row.parentUsername }}</div></template></el-table-column>
            <el-table-column prop="notes" label="成长备注" min-width="280" show-overflow-tooltip />
            <el-table-column prop="totalOrders" label="订单数" width="90" />
            <el-table-column prop="activeOrders" label="进行中" width="90" />
            <el-table-column prop="completedSessions" label="完成服务" width="100" />
          </el-table>
        </section>
      </el-tab-pane>

      <el-tab-pane :label="`取消审核 (${cancelReviews.length})`" name="cancel">
        <section class="card">
          <div class="section-head">
            <h2>取消审核</h2>
            <span class="muted">待处理 {{ cancelReviews.length }} 项</span>
          </div>
          <el-table v-if="cancelReviews.length" :data="cancelReviews">
            <el-table-column prop="orderId" label="订单" width="80"><template #default="{ row }">#{{ row.orderId }}</template></el-table-column>
            <el-table-column prop="childName" label="孩子" min-width="100" />
            <el-table-column prop="tutorName" label="陪伴师" min-width="100" />
            <el-table-column label="服务时间" min-width="180"><template #default="{ row }">{{ formatDate(row.startAt) }} 至 {{ formatDate(row.endAt) }}</template></el-table-column>
            <el-table-column prop="reason" label="取消原因" min-width="180" show-overflow-tooltip />
            <el-table-column label="处理" width="220">
              <template #default="{ row }">
                <el-button size="small" type="danger" plain @click="resolveCancel(row, 'MARK_MISSED')">按缺席扣次</el-button>
                <el-button size="small" type="primary" @click="resolveCancel(row, 'CANCEL')">同意取消</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-else class="empty">当前没有临期取消申请。</div>
        </section>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="reviewDialog" :title="reviewForm.status === 'APPROVED' ? '通过陪伴师审核' : '驳回陪伴师资料'" width="520px">
      <p class="muted">{{ currentTutor?.displayName }} · {{ currentTutor?.education }}</p>
      <el-input v-model="reviewForm.note" type="textarea" :rows="3" :placeholder="reviewForm.status === 'APPROVED' ? '审核备注（可选）' : '请填写需要修改的内容'" />
      <template #footer><el-button @click="reviewDialog = false">取消</el-button><el-button :type="reviewForm.status === 'APPROVED' ? 'primary' : 'danger'" :loading="saving" @click="submitReview">确认</el-button></template>
    </el-dialog>
  </main>
</template>

<style scoped>
.admin-head { margin: 4px 0 24px; display: flex; align-items: center; justify-content: space-between; gap: 24px; }
.admin-head-status { position: relative; z-index: 1; display: flex; gap: 10px; align-items: center; padding: 12px 15px; border: 1px solid rgba(255,255,255,.16); border-radius: 14px; background: rgba(255,255,255,.1); backdrop-filter: blur(10px); }
.admin-head-status > i { width: 10px; height: 10px; border-radius: 50%; background: var(--lime); box-shadow: 0 0 0 6px rgba(201,232,120,.12); }
.admin-head-status strong, .admin-head-status span { display: block; }
.admin-head-status strong { font-size: 13px; }
.admin-head-status span { color: rgba(255,255,255,.62); font-size: 11px; margin-top: 2px; }
.eyebrow { color: var(--brand); font-size: 12px; letter-spacing: 2px; font-weight: 700; margin: 0 0 8px; }
.stats { margin-bottom: 18px; }
.stat-card { cursor: pointer; position: relative; transition: transform .18s ease, box-shadow .18s ease, border-color .18s ease; }
.stat-card:hover { transform: translateY(-2px); border-color: #a9c8b7; box-shadow: 0 12px 28px rgba(34,76,62,.09); }
.stat-card.active { border-color: var(--brand); box-shadow: 0 0 0 2px rgba(31,122,104,.12); }
.stat-card small { display: block; margin-top: 8px; color: var(--muted); font-size: 12px; }
.filter-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-bottom: 14px; padding: 10px 12px; border-radius: 10px; background: #f2f8f3; color: var(--muted); }
.filter-row strong { color: var(--brand-dark); }
.stats .card:nth-child(1)::before { background: var(--brand); }
.stats .card:nth-child(2)::before { background: var(--amber); }
.stats .card:nth-child(3)::before { background: #4f9bd8; }
.stats .card:nth-child(4)::before { background: #9278d1; }
.stats .card:nth-child(5)::before { background: var(--coral); }
.stats .card:nth-child(6)::before { background: #62a871; }
.stats .card::before { content: ""; position: absolute; left: 0; top: 20px; width: 4px; height: 30px; border-radius: 0 4px 4px 0; }
@media (max-width: 760px) {
  .admin-head { align-items: flex-start; flex-direction: column; }
  .admin-head-status { width: 100%; }
}
.admin-tabs :deep(.el-tabs__header) { margin-bottom: 16px; }
.admin-tabs :deep(.el-tabs__header) { display: none; }
:deep(.el-table__row) { cursor: pointer; }
.avatar { width: 48px; height: 48px; border-radius: 50%; display: grid; place-items: center; background: #dcebd1; color: var(--brand-dark); font-size: 19px; font-weight: 800; }
.cap-list { display: flex; flex-wrap: wrap; gap: 6px; margin: 14px 0; }
.review-actions { display: flex; justify-content: flex-end; }
.teacher-cell { display: flex; align-items: center; gap: 11px; }
.small { font-size: 12px; }
</style>


<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useRoute } from 'vue-router'
import { watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { CircleCheck, Clock, List, Tickets, User, WarningFilled } from '@element-plus/icons-vue'
import { api, formatDate, gradeText, serviceText, statusText } from '../api'
import type { CancelReview, Dashboard, OrderSummary, StudentDetail, StudentListItem, TutorProfile } from '../types'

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
const detailDrawer = ref(false)
const selectedTutor = ref<TutorProfile>()
const studentDrawer = ref(false)
const studentLoading = ref(false)
const selectedStudent = ref<StudentListItem>()
const studentDetail = ref<StudentDetail>()
const reviewForm = reactive({
  status: 'APPROVED' as 'APPROVED' | 'REJECTED',
  note: ''
})
const saving = ref(false)
const filteredOrders = computed(() =>
  orderFilter.value === 'ALL'
    ? orders.value
    : orders.value.filter((order) => order.status === orderFilter.value)
)
const completedOrderCount = computed(() => orders.value.filter((order) => order.status === 'COMPLETED').length)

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
  if (status === 'ACTIVE' || status === 'APPROVED' || status === 'COMPLETED') return 'success'
  if (status === 'RECRUITING' || status === 'PARENT_SELECTING' || status === 'PENDING') return 'warning'
  if (status === 'REJECTED') return 'danger'
  return 'info'
}

function openReview(tutor: TutorProfile, status: 'APPROVED' | 'REJECTED') {
  currentTutor.value = tutor
  reviewForm.status = status
  reviewForm.note = ''
  detailDrawer.value = false
  reviewDialog.value = true
}

function openTutorDetail(tutor: TutorProfile) {
  selectedTutor.value = tutor
  detailDrawer.value = true
}

async function openStudentDetail(student: StudentListItem) {
  selectedStudent.value = student
  studentDetail.value = undefined
  studentDrawer.value = true
  studentLoading.value = true
  try {
    studentDetail.value = await api.get<any, StudentDetail>(`/admin/students/${student.id}`)
  } finally {
    studentLoading.value = false
  }
}

function openStudentOrder(orderId: number) {
  studentDrawer.value = false
  openAdminOrder(orderId)
}

function openAdminOrder(orderId: number) {
  router.push({
    path: `/admin/orders/${orderId}`,
    query: { returnTo: route.fullPath }
  })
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

async function resolveCancel(item: CancelReview) {
  const note = '同意取消，本次不计服务次数'
  await ElMessageBox.confirm(`${item.childName} · ${formatDate(item.startAt)}\n${note}。`, '处理取消申请', {
    type: 'warning'
  })
  await api.post(`/admin/appointments/${item.appointmentId}/resolve-cancel`, { action: 'CANCEL', note })
  ElMessage.success('取消申请已处理')
  await load()
}

function filterOrders(selection: 'ALL' | 'SUBMITTED' | 'RECRUITING' | 'ACTIVE' | 'COMPLETED') {
  dashboardSelection.value = selection
  orderFilter.value = selection
  selectTab('orders', selection)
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
  selectTab('orders', 'ALL')
}

function selectTab(
  name: 'home' | 'orders' | 'tutors' | 'students' | 'cancel',
  filter?: 'ALL' | 'SUBMITTED' | 'RECRUITING' | 'ACTIVE' | 'COMPLETED'
) {
  tab.value = name
  const query: Record<string, string> = name === 'home' ? {} : { tab: name }
  if (name === 'orders' && filter && filter !== 'ALL') query.filter = filter
  router.replace({ path: '/admin', query })
}

function applyRouteTab() {
  const value = String(route.query.tab || 'home')
  tab.value = ['orders', 'tutors', 'students', 'cancel'].includes(value) ? value : 'home'
  const filter = String(route.query.filter || 'ALL')
  orderFilter.value = ['ALL', 'SUBMITTED', 'RECRUITING', 'ACTIVE', 'COMPLETED'].includes(filter)
    ? filter as typeof orderFilter.value
    : 'ALL'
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
watch(() => [route.query.tab, route.query.filter], applyRouteTab, { immediate: true })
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

    <section v-if="tab === 'home'" class="grid stats admin-stats">
      <div class="card stat-card all-orders" :class="{ active: dashboardSelection === 'ALL' }" @click="filterOrders('ALL')">
        <div class="stat-icon"><el-icon><List /></el-icon></div>
        <span class="soft-label">全部订单</span><div class="value">{{ dashboard.totalOrders }}</div><small>点击查看全部</small>
      </div>
      <div class="card stat-card pending-orders" :class="{ active: dashboardSelection === 'SUBMITTED' }" @click="filterOrders('SUBMITTED')">
        <div class="stat-icon stat-icon--warm"><el-icon><Tickets /></el-icon></div>
        <span class="soft-label">待审核订单</span><div class="value">{{ orders.filter(o => o.status === 'SUBMITTED').length }}</div><small>点击进入订单审核</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'RECRUITING' }" @click="filterOrders('RECRUITING')">
        <div class="stat-icon"><el-icon><Tickets /></el-icon></div>
        <span class="soft-label">招募中</span><div class="value">{{ orders.filter(o => o.status === 'RECRUITING').length }}</div><small>点击筛选招募订单</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'ACTIVE' }" @click="filterOrders('ACTIVE')">
        <div class="stat-icon"><el-icon><Clock /></el-icon></div>
        <span class="soft-label">进行中的服务</span><div class="value">{{ orders.filter(o => o.status === 'ACTIVE').length }}</div><small>点击筛选服务中订单</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'TUTORS' }" @click="openTutorQueue">
        <div class="stat-icon"><el-icon><User /></el-icon></div>
        <span class="soft-label">待审核陪伴师</span><div class="value">{{ dashboard.pendingTutors }}</div><small>点击进入审核列表</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'CANCEL' }" @click="openCancelQueue">
        <div class="stat-icon stat-icon--warm"><el-icon><WarningFilled /></el-icon></div>
        <span class="soft-label">待处理取消</span><div class="value">{{ cancelReviews.length }}</div><small>点击进入取消审核</small>
      </div>
      <div class="card stat-card" :class="{ active: dashboardSelection === 'COMPLETED' }" @click="filterOrders('COMPLETED')">
        <div class="stat-icon"><el-icon><CircleCheck /></el-icon></div>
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
          <el-table :data="filteredOrders" style="width:100%" @row-click="(row: OrderSummary) => openAdminOrder(row.id)">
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
          <el-table :data="tutors" style="width:100%" class="clickable-table" @row-click="openTutorDetail">
            <el-table-column label="教师" min-width="150">
              <template #default="{ row }">
                <div class="teacher-cell">
                  <div class="avatar">
                    <img v-if="row.avatarUrl" :src="row.avatarUrl" :alt="`${row.displayName}的照片`" />
                    <span v-else>{{ row.displayName.slice(0, 1) }}</span>
                  </div>
                  <div><strong>{{ row.displayName }}</strong><div class="muted small">{{ row.education }}</div></div>
                </div>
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
                <div class="table-actions">
                  <template v-if="row.approvalStatus !== 'APPROVED'">
                    <el-button size="small" type="primary" @click.stop="openReview(row, 'APPROVED')">通过</el-button>
                    <el-button size="small" type="danger" plain @click.stop="openReview(row, 'REJECTED')">驳回</el-button>
                  </template>
                  <span v-else class="muted small">已认证</span>
                </div>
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
          <el-table :data="students" style="width:100%" class="clickable-table" @row-click="openStudentDetail">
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
            <el-table-column label="处理" width="130">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="resolveCancel(row)">同意取消</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-else class="empty">当前没有临期取消申请。</div>
        </section>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="reviewDialog" append-to-body :title="reviewForm.status === 'APPROVED' ? '通过陪伴师审核' : '驳回陪伴师资料'" width="520px">
      <p class="muted">{{ currentTutor?.displayName }} · {{ currentTutor?.education }}</p>
      <el-input v-model="reviewForm.note" type="textarea" :rows="3" :placeholder="reviewForm.status === 'APPROVED' ? '审核备注（可选）' : '请填写需要修改的内容'" />
      <template #footer><el-button @click="reviewDialog = false">取消</el-button><el-button :type="reviewForm.status === 'APPROVED' ? 'primary' : 'danger'" :loading="saving" @click="submitReview">确认</el-button></template>
    </el-dialog>

    <el-drawer v-model="detailDrawer" append-to-body title="教师详情" size="560px">
      <template v-if="selectedTutor">
        <div class="teacher-detail-head">
          <div class="detail-avatar">
            <img v-if="selectedTutor.avatarUrl" :src="selectedTutor.avatarUrl" :alt="`${selectedTutor.displayName}的照片`" />
            <span v-else>{{ selectedTutor.displayName.slice(0, 1) }}</span>
          </div>
          <div>
            <h2>{{ selectedTutor.displayName }}</h2>
            <p>{{ selectedTutor.education }}</p>
          </div>
          <el-tag :type="statusType(selectedTutor.approvalStatus)">{{ statusText[selectedTutor.approvalStatus] }}</el-tag>
        </div>

        <div class="detail-block">
          <h3>个人介绍</h3>
          <p class="detail-copy">{{ selectedTutor.bio }}</p>
        </div>

        <div class="detail-block">
          <h3>服务能力</h3>
          <div class="detail-capabilities">
            <div v-for="cap in selectedTutor.capabilities" :key="`${cap.serviceType}-${cap.subject}-${cap.gradeBand}-${cap.lessonMode}`" class="detail-capability">
              <span class="cap-icon">{{ serviceText[cap.serviceType].slice(0, 1) }}</span>
              <div><strong>{{ serviceText[cap.serviceType] }}</strong><small>{{ cap.subject || gradeText[cap.gradeBand] }} · {{ gradeText[cap.gradeBand] }} · {{ cap.lessonMode === 'ONLINE' ? '线上' : '线下' }}</small></div>
            </div>
          </div>
        </div>

        <div class="detail-block">
          <h3>审核信息</h3>
          <div class="detail-meta-grid">
            <div><span>提交时间</span><strong>{{ formatDate(selectedTutor.submittedAt) }}</strong></div>
            <div><span>审核时间</span><strong>{{ selectedTutor.approvedAt ? formatDate(selectedTutor.approvedAt) : '尚未审核' }}</strong></div>
          </div>
          <p v-if="selectedTutor.reviewNote" class="detail-review-note"><b>审核意见：</b>{{ selectedTutor.reviewNote }}</p>
        </div>

        <div v-if="selectedTutor.approvalStatus !== 'APPROVED'" class="drawer-actions">
          <el-button type="danger" plain @click="openReview(selectedTutor, 'REJECTED')">驳回资料</el-button>
          <el-button type="primary" @click="openReview(selectedTutor, 'APPROVED')">审核通过</el-button>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="studentDrawer" append-to-body title="学生详情" size="620px">
      <div v-loading="studentLoading" class="student-detail">
        <template v-if="studentDetail">
          <div class="student-detail-head">
            <div class="student-detail-avatar">{{ studentDetail.profile.name.slice(0, 1) }}</div>
            <div>
              <h2>{{ studentDetail.profile.name }}</h2>
              <p>{{ gradeText[studentDetail.profile.gradeBand] }} · 家长 {{ studentDetail.profile.parentName }}（{{ studentDetail.profile.parentUsername }}）</p>
            </div>
          </div>

          <div class="student-summary-grid">
            <div><span>订单总数</span><strong>{{ studentDetail.profile.totalOrders }}</strong></div>
            <div><span>进行中</span><strong>{{ studentDetail.profile.activeOrders }}</strong></div>
            <div><span>完成服务</span><strong>{{ studentDetail.profile.completedSessions }}</strong></div>
          </div>

          <div class="detail-block">
            <h3>成长备注</h3>
            <p class="detail-copy">{{ studentDetail.profile.notes || '暂未填写成长备注' }}</p>
          </div>

          <div class="detail-block">
            <div class="student-order-title">
              <h3>服务订单</h3>
              <span class="muted">共 {{ studentDetail.orders.length }} 个</span>
            </div>
            <div v-if="studentDetail.orders.length" class="student-order-list">
              <article
                v-for="order in studentDetail.orders"
                :key="order.id"
                class="student-order-card"
                role="link"
                tabindex="0"
                @click="openStudentOrder(order.id)"
                @keyup.enter="openStudentOrder(order.id)"
              >
                <div class="student-order-head">
                  <div>
                    <strong>{{ serviceText[order.serviceType] }}<template v-if="order.subject"> · {{ order.subject }}</template></strong>
                    <small>#{{ order.id }} · {{ formatDate(order.createdAt) }}</small>
                  </div>
                  <div class="student-order-status">
                    <el-tag :type="statusType(order.status)">{{ statusText[order.status] }}</el-tag>
                    <span class="order-arrow">→</span>
                  </div>
                </div>
                <div class="student-order-meta">
                  <span>陪伴师：{{ order.tutorName }}</span>
                  <span>{{ order.lessonMode === 'ONLINE' ? '线上' : '线下' }}</span>
                  <span>{{ order.scheduleText }}</span>
                </div>
                <div class="student-order-progress">
                  <span>服务进度 {{ order.completedSessions }} / {{ order.totalSessions }}</span>
                  <el-progress :percentage="Math.round(order.completedSessions / order.totalSessions * 100)" />
                </div>
              </article>
            </div>
            <div v-else class="empty">该学生还没有服务订单</div>
          </div>
        </template>
      </div>
    </el-drawer>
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
.admin-stats { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.stat-card.all-orders { grid-column: span 2; }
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
.stats .card:nth-child(7)::before { background: #8a9a91; }
.stats .card::before { content: ""; position: absolute; left: 0; top: 20px; width: 4px; height: 30px; border-radius: 0 4px 4px 0; }
.stat-card.pending-orders { background: linear-gradient(145deg, #fffaf2 0%, #fff 72%); border-color: #f2dfbd; }
.stat-card.pending-orders.active { border-color: var(--amber); box-shadow: 0 0 0 2px rgba(245,167,61,.16); }
@media (max-width: 1050px) and (min-width: 761px) { .admin-stats { grid-template-columns: 1fr 1fr; } }
@media (max-width: 760px) {
  .admin-head { align-items: flex-start; flex-direction: column; }
  .admin-head-status { width: 100%; }
  .admin-stats { grid-template-columns: 1fr 1fr; }
  .stat-card.all-orders { grid-column: span 2; }
}
@media (max-width: 520px) { .admin-stats { grid-template-columns: 1fr; } .stat-card.all-orders { grid-column: auto; } }
.admin-tabs :deep(.el-tabs__header) { margin-bottom: 16px; }
.admin-tabs :deep(.el-tabs__header) { display: none; }
:deep(.el-table__row) { cursor: pointer; }
.avatar { width: 48px; height: 48px; border-radius: 50%; display: grid; place-items: center; background: #dcebd1; color: var(--brand-dark); font-size: 19px; font-weight: 800; }
.avatar, .detail-avatar { overflow: hidden; }
.avatar img, .detail-avatar img { width: 100%; height: 100%; object-fit: cover; }
.cap-list { display: flex; flex-wrap: wrap; gap: 6px; margin: 14px 0; }
.table-actions { display: flex; align-items: center; gap: 5px; white-space: nowrap; }
.teacher-cell { display: flex; align-items: center; gap: 11px; }
.small { font-size: 12px; }
.teacher-detail-head { display: grid; grid-template-columns: auto 1fr auto; align-items: center; gap: 14px; padding: 8px 0 22px; border-bottom: 1px solid var(--line); }
.detail-avatar { width: 58px; height: 58px; border-radius: 18px; display: grid; place-items: center; background: linear-gradient(145deg, #dff1d5, #c7e5b9); color: var(--brand-dark); font-size: 23px; font-weight: 850; }
.teacher-detail-head h2 { margin: 0 0 4px; font-size: 22px; }
.teacher-detail-head p { margin: 0; color: var(--muted); font-size: 13px; }
.detail-block { padding: 22px 0; border-bottom: 1px solid var(--line); }
.detail-block:last-of-type { border-bottom: 0; }
.detail-block h3 { margin: 0 0 12px; font-size: 16px; }
.detail-copy { margin: 0; color: #52645c; line-height: 1.85; white-space: pre-wrap; }
.detail-capabilities { display: grid; gap: 9px; }
.detail-capability { display: flex; align-items: center; gap: 11px; padding: 11px 12px; border-radius: 12px; background: #f5f9f6; border: 1px solid #e2ebe5; }
.cap-icon { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; background: #dcefd8; color: var(--brand-dark); font-weight: 800; }
.detail-capability strong, .detail-capability small { display: block; }
.detail-capability strong { font-size: 13px; }
.detail-capability small { color: var(--muted); margin-top: 2px; }
.detail-meta-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.detail-meta-grid > div { padding: 12px; border-radius: 11px; background: #f7faf8; }
.detail-meta-grid span, .detail-meta-grid strong { display: block; }
.detail-meta-grid span { color: var(--muted); font-size: 11px; }
.detail-meta-grid strong { font-size: 13px; margin-top: 4px; }
.detail-review-note { margin: 12px 0 0; padding: 12px; border-radius: 11px; color: #8a5c22; background: #fff7e8; line-height: 1.7; }
.drawer-actions { display: flex; justify-content: flex-end; gap: 10px; padding-top: 22px; }
.clickable-table :deep(.el-table__row) { cursor: pointer; }
.student-detail { min-height: 220px; }
.student-detail-head { display: flex; align-items: center; gap: 14px; padding: 6px 0 20px; }
.student-detail-avatar { width: 62px; height: 62px; border-radius: 20px; display: grid; place-items: center; background: linear-gradient(145deg, #dff1d5, #c7e5b9); color: var(--brand-dark); font-size: 24px; font-weight: 850; }
.student-detail-head h2 { margin: 0 0 5px; font-size: 24px; }
.student-detail-head p { margin: 0; color: var(--muted); font-size: 13px; line-height: 1.6; }
.student-summary-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-bottom: 4px; }
.student-summary-grid > div { padding: 14px; border-radius: 14px; background: linear-gradient(145deg, #f1f8f4, #e9f4ee); border: 1px solid #dfece4; }
.student-summary-grid span, .student-summary-grid strong { display: block; }
.student-summary-grid span { color: var(--muted); font-size: 11px; }
.student-summary-grid strong { color: var(--brand-dark); font-size: 24px; margin-top: 3px; }
.student-order-title { display: flex; justify-content: space-between; align-items: center; }
.student-order-title h3 { margin: 0; }
.student-order-list { display: grid; gap: 10px; margin-top: 12px; }
.student-order-card { padding: 14px; border: 1px solid var(--line); border-radius: 14px; background: #fbfdfb; cursor: pointer; transition: transform .18s ease, border-color .18s ease, box-shadow .18s ease; outline: none; }
.student-order-card:hover, .student-order-card:focus-visible { transform: translateY(-2px); border-color: #a9cdbd; box-shadow: 0 10px 24px rgba(28,75,61,.1); }
.student-order-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
.student-order-status { display: flex; align-items: center; gap: 8px; }
.order-arrow { color: var(--brand); font-size: 17px; transition: transform .18s ease; }
.student-order-card:hover .order-arrow { transform: translateX(3px); }
.student-order-head strong, .student-order-head small { display: block; }
.student-order-head small { margin-top: 4px; color: var(--muted); font-size: 11px; }
.student-order-meta { display: flex; flex-wrap: wrap; gap: 5px 14px; margin: 11px 0; color: var(--muted); font-size: 12px; }
.student-order-progress { display: grid; grid-template-columns: 110px 1fr; align-items: center; gap: 10px; color: var(--muted); font-size: 11px; }
</style>


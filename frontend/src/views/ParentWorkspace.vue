<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api, formatDate, gradeText, modeText, serviceText, statusText } from '../api'
import type { Child, Dashboard, GradeBand, OrderSummary, ServiceType } from '../types'

const router = useRouter()
const loading = ref(true)
const dashboard = ref<Dashboard>({ totalOrders: 0, recruitingOrders: 0, activeOrders: 0, completedSessions: 0, pendingTutors: 0 })
const children = ref<Child[]>([])
const orders = ref<OrderSummary[]>([])
const childDialog = ref(false)
const editingChildId = ref<number | null>(null)
const orderDialog = ref(false)
const saving = ref(false)

const childForm = reactive({ name: '', gradeBand: 'JUNIOR' as GradeBand, notes: '' })
const orderForm = reactive({
  childId: undefined as number | undefined,
  serviceType: 'COMPANION' as ServiceType,
  subject: '',
  gradeBand: 'JUNIOR' as GradeBand,
  lessonMode: 'OFFLINE' as 'ONLINE' | 'OFFLINE',
  goal: '',
  currentSituation: '',
  scheduleText: '',
  address: '',
  totalSessions: 8
})

const selectedChild = computed(() => children.value.find((item) => item.id === orderForm.childId))

async function load() {
  loading.value = true
  try {
    ;[dashboard.value, children.value, orders.value] = await Promise.all([
      api.get<any, Dashboard>('/parent/dashboard'),
      api.get<any, Child[]>('/parent/children'),
      api.get<any, OrderSummary[]>('/parent/orders')
    ])
  } finally {
    loading.value = false
  }
}

function openCreateChild() {
  editingChildId.value = null
  Object.assign(childForm, { name: '', gradeBand: 'JUNIOR', notes: '' })
  childDialog.value = true
}

function openEditChild(child: Child) {
  editingChildId.value = child.id
  Object.assign(childForm, {
    name: child.name,
    gradeBand: child.gradeBand,
    notes: child.notes || ''
  })
  childDialog.value = true
}

async function saveChild() {
  if (!childForm.name.trim()) return ElMessage.warning('请填写孩子的称呼')
  saving.value = true
  try {
    if (editingChildId.value) {
      await api.put(`/parent/children/${editingChildId.value}`, childForm)
      ElMessage.success('孩子档案已更新')
    } else {
      await api.post('/parent/children', childForm)
      ElMessage.success('孩子档案已创建')
    }
    childDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function removeChild(child: Child) {
  await ElMessageBox.confirm(
    `确认删除“${child.name}”的孩子档案吗？已有服务订单的档案不能删除。`,
    '删除孩子档案',
    { type: 'warning' }
  )
  await api.delete(`/parent/children/${child.id}`)
  ElMessage.success('孩子档案已删除')
  await load()
}

function openOrderDialog() {
  if (!children.value.length) {
    ElMessage.warning('请先创建孩子档案')
    openCreateChild()
    return
  }
  orderForm.childId = children.value[0].id
  orderForm.gradeBand = children.value[0].gradeBand
  orderDialog.value = true
}

function syncGrade() {
  if (selectedChild.value) orderForm.gradeBand = selectedChild.value.gradeBand
}

async function createOrder() {
  if (!orderForm.childId || !orderForm.goal.trim() || !orderForm.scheduleText.trim()) {
    return ElMessage.warning('请完整填写孩子、成长目标和期望时间')
  }
  if (orderForm.serviceType === 'SUBJECT' && !orderForm.subject.trim()) {
    return ElMessage.warning('请填写需要补课的科目')
  }
  if (orderForm.lessonMode === 'OFFLINE' && !orderForm.address.trim()) {
    return ElMessage.warning('线下服务需要填写地址')
  }
  saving.value = true
  try {
    const detail = await api.post<any, { summary: OrderSummary }>('/parent/orders', orderForm)
    ElMessage.success('需求已提交，等待管理员审核')
    orderDialog.value = false
    await load()
    router.push(`/parent/orders/${detail.summary.id}`)
  } finally {
    saving.value = false
  }
}

function tagType(status: string) {
  if (status === 'ACTIVE' || status === 'RECRUITING') return 'success'
  if (status === 'PARENT_SELECTING') return 'warning'
  if (status === 'COMPLETED') return 'info'
  return ''
}

onMounted(load)
</script>

<template>
  <main class="page" v-loading="loading">
    <div class="hero">
      <div>
        <p class="eyebrow">家长服务中心</p>
        <h1 class="page-title">看见每一次陪伴的变化</h1>
        <p class="page-subtitle">提交真实需求，由机构审核并筛选合适的成长陪伴师。</p>
      </div>
      <el-button class="hero-action" size="large" :icon="Plus" @click="openOrderDialog">发布陪伴需求</el-button>
    </div>

    <section class="grid grid-3 stats">
      <div class="card"><span class="soft-label">服务订单</span><div class="value">{{ dashboard.totalOrders }}</div></div>
      <div class="card"><span class="soft-label">进行中的服务</span><div class="value">{{ dashboard.activeOrders }}</div></div>
      <div class="card"><span class="soft-label">已经完成的陪伴</span><div class="value">{{ dashboard.completedSessions }}</div></div>
    </section>

    <section class="card children-card">
      <div class="section-head">
        <h2>孩子档案</h2>
        <el-button :icon="Plus" @click="openCreateChild">添加孩子</el-button>
      </div>
      <div v-if="children.length" class="children">
        <div v-for="child in children" :key="child.id" class="child-item">
          <div class="avatar">{{ child.name.slice(0, 1) }}</div>
          <div class="child-copy">
            <strong>{{ child.name }}</strong>
            <p>{{ gradeText[child.gradeBand] }} · {{ child.notes || '暂未填写成长备注' }}</p>
          </div>
          <div class="child-actions">
            <el-button text type="primary" @click="openEditChild(child)">编辑</el-button>
            <el-button text type="danger" @click="removeChild(child)">删除</el-button>
          </div>
        </div>
      </div>
      <div v-else class="empty">先建立孩子档案，再提交陪读或补课需求。</div>
    </section>

    <section class="orders-section">
      <div class="section-head"><h2>我的服务订单</h2><span class="muted">{{ orders.length }} 个订单</span></div>
      <div v-if="orders.length" class="order-list">
        <article v-for="order in orders" :key="order.id" class="order-card" @click="router.push(`/parent/orders/${order.id}`)">
          <div class="order-top">
            <div>
              <span class="soft-label">订单 #{{ order.id }} · {{ formatDate(order.createdAt) }}</span>
              <h3>{{ serviceText[order.serviceType] }}<template v-if="order.subject"> · {{ order.subject }}</template></h3>
            </div>
            <el-tag :type="tagType(order.status)">{{ statusText[order.status] }}</el-tag>
          </div>
          <div class="meta">
            <span>{{ order.childName }} · {{ gradeText[order.gradeBand] }}</span>
            <span>{{ modeText[order.lessonMode] }}</span>
            <span>{{ order.scheduleText }}</span>
            <span>进度 {{ order.completedSessions }}/{{ order.totalSessions }}</span>
          </div>
        </article>
      </div>
      <div v-else class="card empty">还没有服务订单。</div>
    </section>

    <el-dialog v-model="childDialog" append-to-body :title="editingChildId ? '编辑孩子档案' : '添加孩子档案'" width="500px">
      <el-form label-position="top">
        <el-form-item label="孩子的称呼"><el-input v-model="childForm.name" placeholder="例如：小宇" /></el-form-item>
        <el-form-item label="年级">
          <el-select v-model="childForm.gradeBand" style="width:100%">
            <el-option label="小学" value="PRIMARY" /><el-option label="初中" value="JUNIOR" /><el-option label="高中" value="SENIOR" />
          </el-select>
        </el-form-item>
        <el-form-item label="成长备注"><el-input v-model="childForm.notes" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="childDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="saveChild">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="orderDialog" append-to-body title="发布陪伴需求" width="720px">
      <el-form label-position="top" class="order-form">
        <el-form-item label="孩子">
          <el-select v-model="orderForm.childId" style="width:100%" @change="syncGrade">
            <el-option v-for="child in children" :key="child.id" :label="`${child.name} · ${gradeText[child.gradeBand]}`" :value="child.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="服务类型">
          <el-radio-group v-model="orderForm.serviceType">
            <el-radio-button value="COMPANION">日常陪读</el-radio-button>
            <el-radio-button value="SUBJECT">科目补课</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="orderForm.serviceType === 'SUBJECT'" label="补课科目">
          <el-input v-model="orderForm.subject" placeholder="例如：数学、英语" />
        </el-form-item>
        <el-form-item label="授课方式">
          <el-radio-group v-model="orderForm.lessonMode"><el-radio-button value="OFFLINE">线下</el-radio-button><el-radio-button value="ONLINE">线上</el-radio-button></el-radio-group>
        </el-form-item>
        <el-form-item label="成长目标"><el-input v-model="orderForm.goal" type="textarea" :rows="3" placeholder="例如：日常作业辅导、英语阅读提升、专注力培养" /></el-form-item>
        <el-form-item label="当前情况"><el-input v-model="orderForm.currentSituation" type="textarea" :rows="2" placeholder="孩子目前的学习、习惯或情绪状态" /></el-form-item>
        <el-form-item label="期望时间"><el-input v-model="orderForm.scheduleText" placeholder="例如：周二、周五 19:30-21:00" /></el-form-item>
        <el-form-item v-if="orderForm.lessonMode === 'OFFLINE'" label="服务地址"><el-input v-model="orderForm.address" placeholder="小区或详细地址" /></el-form-item>
        <el-form-item label="计划总次数">
          <el-input-number v-model="orderForm.totalSessions" :min="1" :max="60" />
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="orderDialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="createOrder">提交审核</el-button></template>
    </el-dialog>
  </main>
</template>

<style scoped>
.hero { display: flex; align-items: center; justify-content: space-between; gap: 18px; margin: 8px 0 24px; }
.hero-action { background: var(--lime); border-color: var(--lime); color: #123f37; box-shadow: 0 12px 26px rgba(7,44,36,.22); }
.hero-action:hover { background: #d8f291; border-color: #d8f291; color: #123f37; transform: translateY(-1px); }
.eyebrow { color: var(--brand); font-size: 12px; letter-spacing: 2px; font-weight: 700; margin: 0 0 8px; }
.stats { margin-bottom: 20px; }
.stats .card { position: relative; overflow: hidden; }
.stats .card::after { content: ""; position: absolute; width: 72px; height: 72px; border-radius: 50%; right: -22px; top: -24px; background: rgba(24,115,99,.07); }
.children-card { margin-bottom: 26px; }
.children { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 12px; }
.child-item { display: flex; gap: 13px; padding: 15px; border: 1px solid var(--line); border-radius: 14px; background: #fbfdfb; }
.avatar { flex: 0 0 auto; width: 42px; height: 42px; border-radius: 50%; display: grid; place-items: center; background: #e2efd8; color: var(--brand-dark); font-weight: 800; }
.child-item p { margin: 5px 0 0; color: var(--muted); font-size: 13px; line-height: 1.5; }
.child-copy { min-width: 0; flex: 1; }
.child-actions { display: flex; align-items: center; flex: 0 0 auto; }
.orders-section { margin-top: 18px; }
.order-list { display: grid; gap: 12px; }
.order-card { cursor: pointer; }
.order-top { display: flex; justify-content: space-between; gap: 15px; }
.order-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 16px; }
.order-form :deep(.el-form-item:nth-child(1)), .order-form :deep(.el-form-item:nth-child(5)), .order-form :deep(.el-form-item:nth-child(6)) { grid-column: 1 / -1; }
@media (max-width: 700px) { .hero { align-items: flex-start; flex-direction: column; } .order-form { grid-template-columns: 1fr; } .order-form :deep(.el-form-item) { grid-column: 1; } }
</style>


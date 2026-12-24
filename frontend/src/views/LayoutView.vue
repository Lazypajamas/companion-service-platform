<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, DataAnalysis, HomeFilled, School, SwitchButton, Tickets, User, UserFilled, WarningFilled } from '@element-plus/icons-vue'
import { api, formatDate } from '../api'
import { useAuthStore } from '../stores/auth'
import type { AppNotification } from '../types'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const drawer = ref(false)
const unread = ref(0)
const notifications = ref<AppNotification[]>([])
let socket: WebSocket | null = null

const roleTitle = computed(() => ({ PARENT: '家长工作台', TUTOR: '陪伴师工作台', ADMIN: '运营管理台' }[auth.role || 'PARENT']))
const homePath = computed(() => `/${auth.role?.toLowerCase()}`)
const navItems = computed(() => {
  if (auth.role === 'ADMIN') {
    return [
      { label: '运营总览', to: { path: '/admin' }, key: 'home', icon: DataAnalysis },
      { label: '服务订单', to: { path: '/admin', query: { tab: 'orders' } }, key: 'orders', icon: Tickets },
      { label: '教师列表', to: { path: '/admin', query: { tab: 'tutors' } }, key: 'tutors', icon: User },
      { label: '学生列表', to: { path: '/admin', query: { tab: 'students' } }, key: 'students', icon: School },
      { label: '取消审核', to: { path: '/admin', query: { tab: 'cancel' } }, key: 'cancel', icon: WarningFilled }
    ]
  }
  if (auth.role === 'TUTOR') {
    return [
      { label: '工作首页', to: { path: '/tutor' }, key: 'home', icon: HomeFilled },
      { label: '我的报名', to: { path: '/tutor', query: { tab: 'applications' } }, key: 'applications', icon: Tickets },
      { label: '我的服务', to: { path: '/tutor', query: { tab: 'services' } }, key: 'services', icon: School },
      { label: '我的资料', to: { path: '/tutor', query: { tab: 'profile' } }, key: 'profile', icon: User }
    ]
  }
  if (auth.role === 'PARENT') {
    return [
      { label: '工作首页', to: { path: '/parent' }, key: 'home', icon: HomeFilled },
      { label: '我的订单', to: { path: '/parent', query: { tab: 'orders' } }, key: 'orders', icon: Tickets },
      { label: '孩子档案', to: { path: '/parent', query: { tab: 'children' } }, key: 'children', icon: School }
    ]
  }
  return [{ label: '工作首页', to: { path: homePath.value }, key: 'home', icon: HomeFilled }]
})

function isNavActive(item: { to: any; key: string }) {
  if (route.path !== item.to.path) return false
  const current = String(route.query.tab || 'home')
  return current === item.key
}

async function loadUnread() {
  const result = await api.get<any, { count: number }>('/notifications/unread-count')
  unread.value = result.count
}

async function loadNotifications() {
  notifications.value = await api.get<any, AppNotification[]>('/notifications')
}

function connectSocket() {
  if (!auth.token) return
  const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
  socket = new WebSocket(`${protocol}//${location.host}/ws?token=${auth.token}`)
  socket.onmessage = (event) => {
    try {
      const message = JSON.parse(event.data) as AppNotification
      notifications.value.unshift(message)
      unread.value++
      ElMessage.info(`${message.title}：${message.content}`)
    } catch { /* Ignore non-JSON socket messages. */ }
  }
}

async function openNotifications() {
  drawer.value = true
  await loadNotifications()
  await api.post('/notifications/read-all')
  unread.value = 0
}

function openRelated(message: AppNotification) {
  if (message.refType === 'ORDER' && message.refId) {
    drawer.value = false
    router.push(`/${auth.role?.toLowerCase()}/orders/${message.refId}`)
  } else if (message.refType === 'TUTOR_PROFILE') {
    drawer.value = false
    router.push('/tutor')
  }
}

function logout() {
  socket?.close()
  auth.logout()
  router.push('/login')
}

onMounted(async () => {
  await Promise.all([loadUnread(), auth.refresh().catch(() => null)])
  connectSocket()
})
onBeforeUnmount(() => socket?.close())
</script>

<template>
  <div class="shell">
    <aside class="sidebar">
      <router-link :to="homePath" class="brand">
        <div class="brand-icon">伴</div>
        <div><strong>伴成长</strong><small>儿童成长陪伴服务</small></div>
      </router-link>
      <div class="role-chip">{{ roleTitle }}</div>
      <nav>
        <router-link
          v-for="item in navItems"
          :key="item.key"
          :to="item.to"
          :class="{ active: isNavActive(item) }"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </router-link>
      </nav>
      <div class="sidebar-bottom">
        <div class="sidebar-status"><i></i><div><strong>服务运行正常</strong><span>数据实时同步</span></div></div>
        <div class="sidebar-note">
          <span>服务理念</span>
          <p>看见孩子的变化，也看见陪伴师的专业。</p>
        </div>
      </div>
    </aside>
    <div class="main">
      <header class="topbar">
        <div class="topbar-copy">
          <strong>{{ roleTitle }}</strong>
          <span><i></i> 在线服务</span>
        </div>
        <div class="top-actions">
          <el-badge :value="unread" :hidden="unread === 0">
            <el-button circle :icon="Bell" @click="openNotifications" />
          </el-badge>
          <el-dropdown trigger="click">
            <button class="user-chip">
              <span class="mini-avatar">{{ auth.user?.displayName?.slice(0, 1) }}</span>
              <span><b>{{ auth.user?.displayName }}</b><small>{{ auth.user?.username }}</small></span>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>{{ auth.user?.displayName }}</el-dropdown-item>
                <el-dropdown-item :icon="SwitchButton" @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>
      <router-view />
    </div>
    <el-drawer v-model="drawer" append-to-body title="消息中心" size="420px">
      <div v-if="notifications.length === 0" class="empty">暂时没有消息</div>
      <div v-for="item in notifications" :key="item.id" class="notice notice-clickable" @click="openRelated(item)">
        <div class="notice-head"><strong>{{ item.title }}</strong><span>{{ formatDate(item.createdAt) }}</span></div>
        <p>{{ item.content }}</p>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.shell { min-height: 100vh; display: grid; grid-template-columns: 245px minmax(0,1fr); }
.sidebar { background: #123f37; color: white; padding: 26px 20px; display: flex; flex-direction: column; position: sticky; top: 0; height: 100vh; }
.brand { display: flex; align-items: center; gap: 12px; }
.brand-icon { width: 42px; height: 42px; display: grid; place-items: center; border-radius: 13px; background: var(--lime); color: #163e35; font-weight: 900; font-size: 20px; }
.brand strong { display: block; font-size: 18px; }
.brand small { color: rgba(255,255,255,.55); font-size: 11px; }
.sidebar { background: linear-gradient(170deg, #0a3a28 0%, #116042 58%, #0f543b 100%); box-shadow: 10px 0 34px rgba(8,41,34,.12); overflow: hidden; }
.sidebar::before { content: ""; position: absolute; width: 180px; height: 180px; border-radius: 50%; right: -90px; top: -70px; background: rgba(201,232,120,.08); }
.brand, .role-chip, nav, .sidebar-bottom { position: relative; z-index: 1; }
.brand-icon { box-shadow: 0 10px 22px rgba(201,232,120,.18); }
.role-chip { margin: 34px 0 14px; font-size: 11px; color: #c9e878; letter-spacing: 1.6px; font-weight: 700; text-transform: uppercase; }
nav { display: grid; gap: 6px; }
nav a { padding: 12px 14px; border-radius: 12px; color: rgba(255,255,255,.68); display: flex; align-items: center; gap: 11px; font-weight: 600; position: relative; transition: all .18s ease; }
nav a:hover { background: rgba(255,255,255,.08); color: white; transform: translateX(2px); }
nav a.active { background: linear-gradient(90deg, rgba(201,232,120,.2), rgba(255,255,255,.08)); color: white; box-shadow: inset 0 0 0 1px rgba(201,232,120,.12); }
nav a.active::before { content: ""; position: absolute; left: 0; width: 3px; height: 22px; border-radius: 0 4px 4px 0; background: var(--lime); }
nav a .el-icon { font-size: 18px; }
.sidebar-bottom { margin-top: auto; display: grid; gap: 12px; }
.sidebar-status { display: flex; align-items: center; gap: 10px; padding: 12px 14px; border-radius: 13px; background: rgba(255,255,255,.055); }
.sidebar-status > i { width: 9px; height: 9px; border-radius: 50%; background: #9de27f; box-shadow: 0 0 0 5px rgba(157,226,127,.1); }
.sidebar-status strong, .sidebar-status span { display: block; }
.sidebar-status strong { font-size: 12px; }
.sidebar-status span { color: rgba(255,255,255,.48); font-size: 10px; margin-top: 2px; }
.sidebar-note { padding: 17px; border-radius: 14px; background: rgba(255,255,255,.055); }
.sidebar-note span { font-size: 11px; color: var(--lime); letter-spacing: 1px; }
.sidebar-note p { font-size: 13px; line-height: 1.7; color: rgba(255,255,255,.68); margin: 8px 0 0; }
.main { min-width: 0; }
.topbar { height: 70px; padding: 0 26px; display: flex; align-items: center; justify-content: space-between; background: rgba(255,255,255,.72); backdrop-filter: blur(12px); border-bottom: 1px solid rgba(223,232,226,.8); position: sticky; top: 0; z-index: 10; }
.topbar-copy strong { display: block; font-size: 16px; }
.topbar-copy span { display: flex; align-items: center; gap: 6px; color: var(--muted); font-size: 11px; margin-top: 2px; }
.topbar-copy span i { width: 6px; height: 6px; border-radius: 50%; background: #5abf76; }
.top-actions { display: flex; gap: 12px; align-items: center; }
.top-actions .el-button { background: white; border-color: var(--line); box-shadow: 0 4px 12px rgba(26,68,55,.05); }
.user-chip { border: 1px solid var(--line); background: white; border-radius: 13px; padding: 5px 10px 5px 6px; display: flex; align-items: center; gap: 9px; cursor: pointer; color: var(--ink); box-shadow: 0 4px 12px rgba(26,68,55,.05); }
.mini-avatar { width: 32px; height: 32px; border-radius: 10px; display: grid; place-items: center; background: #dcefd8; color: var(--brand-dark); font-weight: 800; }
.user-chip b, .user-chip small { display: block; text-align: left; }
.user-chip b { font-size: 12px; }
.user-chip small { font-size: 10px; color: var(--muted); margin-top: 1px; }
.notice { border-bottom: 1px solid var(--line); padding: 16px 0; }
.notice-clickable { cursor: pointer; border-radius: 8px; padding-left: 8px; padding-right: 8px; }
.notice-clickable:hover { background: #f7faf7; }
.notice-head { display: flex; justify-content: space-between; gap: 12px; }
.notice-head span { color: var(--muted); font-size: 12px; }
.notice p { color: var(--muted); line-height: 1.6; margin-bottom: 0; }
@media (max-width: 760px) {
  .shell { grid-template-columns: 1fr; }
  .sidebar { height: auto; position: static; padding: 14px 18px; }
  .brand small, .role-chip, .sidebar-bottom { display: none; }
  .sidebar nav { display: flex; gap: 6px; margin-top: 12px; overflow-x: auto; padding-bottom: 2px; }
  .sidebar nav a { white-space: nowrap; padding: 9px 12px; }
  .sidebar nav a.active::before { display: none; }
  .main { min-width: 0; }
}
</style>


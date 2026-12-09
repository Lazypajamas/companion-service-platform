<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell, SwitchButton, UserFilled } from '@element-plus/icons-vue'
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
      { label: '运营总览', to: { path: '/admin' }, key: 'home' },
      { label: '服务订单', to: { path: '/admin', query: { tab: 'orders' } }, key: 'orders' },
      { label: '教师列表', to: { path: '/admin', query: { tab: 'tutors' } }, key: 'tutors' },
      { label: '学生列表', to: { path: '/admin', query: { tab: 'students' } }, key: 'students' },
      { label: '取消审核', to: { path: '/admin', query: { tab: 'cancel' } }, key: 'cancel' }
    ]
  }
  return [{ label: '工作首页', to: { path: homePath.value }, key: 'home' }]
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
        >{{ item.label }}</router-link>
      </nav>
      <div class="sidebar-note">
        <span>服务理念</span>
        <p>看见孩子的变化，也看见陪伴师的专业。</p>
      </div>
    </aside>
    <div class="main">
      <header class="topbar">
        <div>
          <strong>{{ roleTitle }}</strong>
          <span class="muted"> / {{ auth.user?.displayName }}</span>
        </div>
        <div class="top-actions">
          <el-badge :value="unread" :hidden="unread === 0">
            <el-button circle :icon="Bell" @click="openNotifications" />
          </el-badge>
          <el-dropdown trigger="click">
            <el-button circle :icon="UserFilled" />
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
    <el-drawer v-model="drawer" title="消息中心" size="420px">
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
.role-chip { margin: 30px 0 18px; font-size: 12px; color: #b8d96f; letter-spacing: 1px; }
nav { display: grid; gap: 6px; }
nav a { padding: 12px 14px; border-radius: 10px; color: rgba(255,255,255,.72); }
nav a.active, nav a:hover { background: rgba(255,255,255,.1); color: white; }
.sidebar-note { margin-top: auto; padding: 18px; border-radius: 14px; background: rgba(255,255,255,.06); }
.sidebar-note span { font-size: 11px; color: var(--lime); letter-spacing: 1px; }
.sidebar-note p { font-size: 13px; line-height: 1.7; color: rgba(255,255,255,.68); margin: 8px 0 0; }
.main { min-width: 0; }
.topbar { height: 70px; padding: 0 26px; display: flex; align-items: center; justify-content: space-between; background: rgba(255,255,255,.72); backdrop-filter: blur(12px); border-bottom: 1px solid rgba(223,232,226,.8); position: sticky; top: 0; z-index: 10; }
.top-actions { display: flex; gap: 12px; align-items: center; }
.notice { border-bottom: 1px solid var(--line); padding: 16px 0; }
.notice-clickable { cursor: pointer; border-radius: 8px; padding-left: 8px; padding-right: 8px; }
.notice-clickable:hover { background: #f7faf7; }
.notice-head { display: flex; justify-content: space-between; gap: 12px; }
.notice-head span { color: var(--muted); font-size: 12px; }
.notice p { color: var(--muted); line-height: 1.6; margin-bottom: 0; }
@media (max-width: 760px) {
  .shell { grid-template-columns: 1fr; }
  .sidebar { height: auto; position: static; padding: 14px 18px; }
  .brand small, .role-chip, .sidebar-note { display: none; }
  .sidebar nav { display: none; }
  .main { min-width: 0; }
}
</style>


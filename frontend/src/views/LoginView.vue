<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { AlarmClock, DataAnalysis, Tickets } from '@element-plus/icons-vue'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'parent_demo', password: 'Parent123!' })

async function submit() {
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    router.push(`/${auth.role?.toLowerCase()}`)
  } catch {
    // The shared API interceptor displays the server error message.
  } finally {
    loading.value = false
  }
}

function useDemo(username: string, password: string) {
  form.username = username
  form.password = password
}
</script>

<template>
  <main class="auth-page">
    <section class="auth-story">
      <div class="story-badge">BAN CHENG ZHANG</div>
      <h1>陪孩子长大，<br />不只是陪一节课。</h1>
      <p>把订单招募、陪伴师打卡、成长计划与家长反馈放进一条可追踪的服务链路。</p>
      <div class="story-points">
        <div class="feature"><span class="feature-icon"><el-icon><Tickets /></el-icon></span>真实订单匹配</div>
        <div class="feature"><span class="feature-icon"><el-icon><AlarmClock /></el-icon></span>开始/结束打卡</div>
        <div class="feature"><span class="feature-icon"><el-icon><DataAnalysis /></el-icon></span>结构化成长记录</div>
      </div>
    </section>
    <section class="auth-panel">
      <div class="auth-card">
        <div class="logo-mark">伴</div>
        <h2>欢迎回来</h2>
        <p class="muted">登录你的成长陪伴服务工作台</p>
        <el-form label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名">
            <el-input v-model="form.username" size="large" placeholder="请输入用户名" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" type="password" show-password size="large" @keyup.enter="submit" />
          </el-form-item>
          <el-button type="primary" size="large" :loading="loading" class="full-button" @click="submit">
            登录系统
          </el-button>
        </el-form>
        <div class="demo-accounts">
          <span>演示账号</span>
          <button @click="useDemo('parent_demo', 'Parent123!')">家长</button>
          <button @click="useDemo('tutor_demo', 'Tutor123!')">陪伴师</button>
          <button @click="useDemo('admin', 'Admin123!')">管理员</button>
        </div>
        <p class="register-link">还没有账号？<router-link to="/register">立即注册</router-link></p>
      </div>
    </section>
  </main>
</template>

<style scoped>
.auth-page { min-height: 100vh; display: grid; grid-template-columns: 1.15fr .85fr; }
.auth-story {
  padding: 9vh 8vw;
  color: #fff;
  background:
    radial-gradient(circle at 70% 25%, rgba(184,217,111,.38), transparent 22%),
    linear-gradient(145deg, #0f5b3c, #1f8a5f 58%, #33a173);
  display: flex; flex-direction: column; justify-content: center;
}
.story-badge { letter-spacing: 3px; font-size: 12px; opacity: .7; margin-bottom: 24px; }
.auth-story h1 { font-size: clamp(40px, 5vw, 70px); line-height: 1.08; margin: 0 0 24px; letter-spacing: -3px; }
.auth-story p { max-width: 590px; line-height: 1.8; opacity: .85; font-size: 17px; }
.story-points { display: flex; flex-direction: column; gap: 12px; margin-top: 36px; }
.feature { display: flex; align-items: center; gap: 12px; padding: 12px 16px; background: rgba(255,255,255,.10); border: 1px solid rgba(255,255,255,.18); border-radius: 16px; font-size: 14px; font-weight: 600; backdrop-filter: blur(6px); }
.feature-icon { width: 36px; height: 36px; flex: none; border-radius: 10px; display: grid; place-items: center; background: rgba(255,255,255,.16); font-size: 18px; }
.auth-panel { display: grid; place-items: center; padding: 28px; background: rgba(255,253,247,.75); }
.auth-card { width: min(420px, 100%); background: #fff; border-radius: 24px; padding: 36px; box-shadow: 0 24px 70px rgba(34,76,62,.12); }
.logo-mark { width: 48px; height: 48px; border-radius: 14px; display: grid; place-items: center; background: var(--brand); color: white; font-weight: 800; font-size: 23px; margin-bottom: 22px; }
h2 { font-size: 30px; margin: 0 0 6px; }
.full-button { width: 100%; margin-top: 8px; }
.demo-accounts { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 22px; font-size: 13px; color: var(--muted); }
.demo-accounts button { border: 1px solid var(--line); background: #f8faf8; border-radius: 999px; padding: 5px 10px; color: var(--brand-dark); cursor: pointer; }
.register-link { margin: 26px 0 0; color: var(--muted); text-align: center; }
.register-link a { color: var(--brand); font-weight: 700; }
@media (max-width: 850px) {
  .auth-page { grid-template-columns: 1fr; }
  .auth-story { padding: 42px 28px 36px; }
  .auth-story h1 { font-size: 40px; }
  .story-points { margin-top: 20px; }
}
</style>


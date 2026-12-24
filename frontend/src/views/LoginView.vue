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
      <div class="story-logo">
        <span class="story-logo-mark">伴</span>
        <div>
          <div class="story-badge">BAN CHENG ZHANG</div>
          <div class="story-tagline">GROW TOGETHER · 更好的陪伴</div>
        </div>
      </div>

      <h1>陪孩子长大，<br />不只是陪一节课。</h1>
      <p>把订单招募、陪伴师打卡、成长计划与家长反馈放进一条可追踪的服务链路。</p>

      <div class="story-points">
        <div class="feature">
          <span class="feature-icon"><el-icon><Tickets /></el-icon></span>
          <strong>真实订单匹配</strong>
          <small>连接家庭需求与优质陪伴师</small>
        </div>
        <div class="feature">
          <span class="feature-icon"><el-icon><AlarmClock /></el-icon></span>
          <strong>开始/结束打卡</strong>
          <small>记录每一次陪伴的真实时光</small>
        </div>
        <div class="feature">
          <span class="feature-icon"><el-icon><DataAnalysis /></el-icon></span>
          <strong>结构化成长记录</strong>
          <small>让成长过程清晰可见</small>
        </div>
      </div>

      <div class="story-motto">MORE THAN A LESSON, A BRIGHTER TOMORROW</div>
      <img class="story-illustration" src="/login-illustration.png" alt="亲子共读插画" />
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
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding: 48px 56px 42px;
  color: #fff;
  background:
    radial-gradient(circle at 84% 12%, rgba(255, 162, 92, .22), transparent 26rem),
    radial-gradient(circle at 6% 92%, rgba(213, 227, 122, .22), transparent 24rem),
    linear-gradient(150deg, #0e5b3c 0%, #1f8a5f 55%, #2ea06f 100%);
}

.story-logo { display: flex; align-items: center; gap: 12px; }
.story-logo-mark {
  width: 42px; height: 42px; border-radius: 12px;
  display: grid; place-items: center;
  background: rgba(255, 255, 255, .16); border: 1px solid rgba(255, 255, 255, .24);
  font-weight: 800; font-size: 20px;
}
.story-badge { letter-spacing: 3px; font-size: 12px; font-weight: 700; opacity: .92; }
.story-tagline { letter-spacing: 2px; font-size: 10px; opacity: .55; text-transform: uppercase; margin-top: 2px; }

.auth-story h1 { font-size: clamp(38px, 4.6vw, 64px); line-height: 1.1; margin: 44px 0 22px; letter-spacing: -2px; font-weight: 800; }
.auth-story p { max-width: 560px; line-height: 1.8; opacity: .86; font-size: 16px; margin: 0; }

.story-points { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-top: 34px; }
.feature {
  background: rgba(255, 255, 255, .10);
  border: 1px solid rgba(255, 255, 255, .18);
  border-radius: 16px; padding: 14px;
  backdrop-filter: blur(6px);
}
.feature-icon {
  width: 36px; height: 36px; border-radius: 10px; margin-bottom: 10px;
  display: grid; place-items: center;
  background: rgba(255, 255, 255, .18); font-size: 17px;
}
.feature strong { display: block; font-size: 14px; }
.feature small { display: block; font-size: 12px; opacity: .72; line-height: 1.5; margin-top: 3px; }

.story-motto { margin-top: auto; padding-top: 38px; font-size: 11px; letter-spacing: 2.5px; opacity: .55; }
.story-illustration {
  position: absolute; right: -24px; bottom: -28px;
  width: 320px; height: 320px; object-fit: contain;
  pointer-events: none; opacity: .98;
}

.auth-panel { display: grid; place-items: center; padding: 28px; background: rgba(255, 253, 247, .75); }
.auth-card { width: min(420px, 100%); background: #fff; border-radius: 24px; padding: 36px; box-shadow: 0 24px 70px rgba(34, 76, 62, .12); }
.logo-mark { width: 48px; height: 48px; border-radius: 14px; display: grid; place-items: center; background: var(--brand); color: white; font-weight: 800; font-size: 23px; margin-bottom: 22px; }
h2 { font-size: 30px; margin: 0 0 6px; }
.full-button { width: 100%; margin-top: 8px; }
.demo-accounts { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-top: 22px; font-size: 13px; color: var(--muted); }
.demo-accounts button { border: 1px solid var(--line); background: #f8faf8; border-radius: 999px; padding: 5px 10px; color: var(--brand-dark); cursor: pointer; }
.register-link { margin: 26px 0 0; color: var(--muted); text-align: center; }
.register-link a { color: var(--brand); font-weight: 700; }

@media (max-width: 850px) {
  .auth-page { grid-template-columns: 1fr; }
  .auth-story { padding: 40px 24px 120px; }
  .auth-story h1 { font-size: 38px; margin-top: 32px; }
  .story-points { grid-template-columns: 1fr; }
  .story-illustration { width: 220px; height: 220px; }
}
</style>

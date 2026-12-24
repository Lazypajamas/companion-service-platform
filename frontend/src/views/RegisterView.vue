<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({
  username: '',
  password: '',
  displayName: '',
  role: 'PARENT' as 'PARENT' | 'TUTOR'
})

async function submit() {
  if (form.password.length < 8) return ElMessage.warning('密码至少 8 位')
  loading.value = true
  try {
    await auth.register(form)
    router.push(`/${auth.role?.toLowerCase()}`)
  } catch {
    // The shared API interceptor displays the server error message.
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="register-page">
    <section class="register-card">
      <button class="back" @click="router.push('/login')">← 返回登录</button>
      <h1>加入伴成长</h1>
      <p class="muted">根据你的身份进入不同的服务工作台。</p>
      <el-radio-group v-model="form.role" class="role-switch">
        <el-radio-button value="PARENT">我是家长</el-radio-button>
        <el-radio-button value="TUTOR">我是陪伴师</el-radio-button>
      </el-radio-group>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="姓名或称呼">
          <el-input v-model="form.displayName" size="large" placeholder="例如：陈老师 / 叶女士" />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" size="large" placeholder="4-50 位字符" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password size="large" placeholder="至少 8 位" />
        </el-form-item>
        <el-button type="primary" size="large" class="full" :loading="loading" @click="submit">
          创建账号
        </el-button>
      </el-form>
      <p v-if="form.role === 'TUTOR'" class="muted tip">
        注册后请先完善陪伴师资料。管理员审核通过后才能报名订单。
      </p>
    </section>
  </main>
</template>

<style scoped>
.register-page { min-height: 100vh; display: grid; place-items: center; padding: 30px; }
.register-card { width: min(500px, 100%); background: white; border-radius: 24px; padding: 38px; box-shadow: 0 24px 70px rgba(34,76,62,.12); }
.back { border: 0; background: transparent; color: var(--brand); cursor: pointer; padding: 0; margin-bottom: 24px; }
h1 { font-size: 34px; margin: 0 0 8px; }
.role-switch { margin: 26px 0; width: 100%; }
:deep(.role-switch .el-radio-button) { flex: 1; }
:deep(.role-switch .el-radio-button__inner) { width: 100%; }
.full { width: 100%; }
.tip { font-size: 13px; line-height: 1.7; margin-top: 18px; }
</style>


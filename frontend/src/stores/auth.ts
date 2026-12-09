import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { api } from '../api'
import type { Auth, Role, User } from '../types'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('companion_token') || '')
  const user = ref<User | null>(JSON.parse(localStorage.getItem('companion_user') || 'null'))
  const isLoggedIn = computed(() => Boolean(token.value && user.value))
  const role = computed<Role | null>(() => user.value?.role || null)

  function persist(auth: Auth) {
    token.value = auth.token
    user.value = auth.user
    localStorage.setItem('companion_token', auth.token)
    localStorage.setItem('companion_user', JSON.stringify(auth.user))
  }

  async function login(username: string, password: string) {
    const auth = await api.post<any, Auth>('/auth/login', { username, password })
    persist(auth)
  }

  async function register(payload: {
    username: string; password: string; displayName: string; role: 'PARENT' | 'TUTOR'
  }) {
    const auth = await api.post<any, Auth>('/auth/register', payload)
    persist(auth)
  }

  async function refresh() {
    if (!token.value) return
    const current = await api.get<any, User>('/auth/me')
    user.value = current
    localStorage.setItem('companion_user', JSON.stringify(current))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('companion_token')
    localStorage.removeItem('companion_user')
  }

  return { token, user, role, isLoggedIn, login, register, refresh, logout }
})


import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from './stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('./views/LoginView.vue'), meta: { public: true } },
    { path: '/register', component: () => import('./views/RegisterView.vue'), meta: { public: true } },
    {
      path: '/parent',
      component: () => import('./views/LayoutView.vue'),
      meta: { role: 'PARENT' },
      children: [
        { path: '', component: () => import('./views/ParentWorkspace.vue') },
        { path: 'orders/:id', component: () => import('./views/ParentOrderDetail.vue') }
      ]
    },
    {
      path: '/tutor',
      component: () => import('./views/LayoutView.vue'),
      meta: { role: 'TUTOR' },
      children: [
        { path: '', component: () => import('./views/TutorWorkspace.vue') },
        { path: 'orders/:id', component: () => import('./views/TutorOrderDetail.vue') }
      ]
    },
    {
      path: '/admin',
      component: () => import('./views/LayoutView.vue'),
      meta: { role: 'ADMIN' },
      children: [
        { path: '', component: () => import('./views/AdminWorkspace.vue') },
        { path: 'orders/:id', component: () => import('./views/AdminOrderDetail.vue') }
      ]
    },
    { path: '/:pathMatch(.*)*', redirect: '/login' }
  ]
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    if (auth.isLoggedIn) return `/${auth.role?.toLowerCase()}`
    return true
  }
  if (!auth.isLoggedIn) return '/login'
  const requiredRole = to.meta.role
  if (requiredRole && auth.role !== requiredRole) return `/${auth.role?.toLowerCase()}`
  return true
})

export default router


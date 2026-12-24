import axios from 'axios'
import { ElMessage } from 'element-plus'

export const api = axios.create({
  baseURL: '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json;charset=UTF-8' }
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('companion_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body?.success === false) return Promise.reject(new Error(body.message))
    return body?.data
  },
  (error) => {
    const message = error.response?.status === 413
      ? '图片过大，请选择 3 MB 以内的照片'
      : error.response?.data?.message || error.message || '请求失败'
    if (error.response?.status === 401) {
      localStorage.removeItem('companion_token')
      localStorage.removeItem('companion_user')
      if (!location.pathname.startsWith('/login')) location.href = '/login'
    } else {
      ElMessage.error(message)
    }
    return Promise.reject(new Error(message))
  }
)

export const statusText: Record<string, string> = {
  SUBMITTED: '待审核',
  RECRUITING: '招募中',
  PARENT_SELECTING: '待家长选择',
  ACTIVE: '服务中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  APPLIED: '已报名',
  SHORTLISTED: '已入围',
  NOT_SHORTLISTED: '未入围',
  SELECTED: '已选中',
  REJECTED_BY_PARENT: '家长未选择',
  SCHEDULED: '待打卡',
  IN_PROGRESS: '服务中',
  CANCEL_REVIEW: '取消待审核',
  MISSED: '未完成',
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回'
}

export const serviceText: Record<string, string> = {
  COMPANION: '日常陪读',
  SUBJECT: '科目补课'
}

export const gradeText: Record<string, string> = {
  PRIMARY: '小学',
  JUNIOR: '初中',
  SENIOR: '高中'
}

export const modeText: Record<string, string> = { ONLINE: '线上', OFFLINE: '线下' }

export function applicationTone(status: string) {
  if (status === 'APPLIED') return 'app-status--applied'
  if (status === 'SHORTLISTED') return 'app-status--shortlisted'
  if (status === 'SELECTED') return 'app-status--selected'
  if (status === 'NOT_SHORTLISTED' || status === 'REJECTED_BY_PARENT') return 'app-status--muted'
  return 'app-status--muted'
}

export function formatDate(value?: string) {
  if (!value) return '—'
  return new Date(value).toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit'
  })
}

export function formatClock(value?: string) {
  if (!value) return '—'
  return new Date(value).toLocaleTimeString('zh-CN', {
    hour: '2-digit', minute: '2-digit', hour12: false
  })
}


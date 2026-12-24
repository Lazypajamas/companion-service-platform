export type Role = 'PARENT' | 'TUTOR' | 'ADMIN'
export type ServiceType = 'COMPANION' | 'SUBJECT'
export type GradeBand = 'PRIMARY' | 'JUNIOR' | 'SENIOR'
export type LessonMode = 'ONLINE' | 'OFFLINE'
export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED'
export type OrderStatus = 'SUBMITTED' | 'RECRUITING' | 'PARENT_SELECTING' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED'
export type ApplicationStatus = 'APPLIED' | 'SHORTLISTED' | 'NOT_SHORTLISTED' | 'SELECTED' | 'REJECTED_BY_PARENT'
export type AppointmentStatus = 'SCHEDULED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCEL_REVIEW' | 'CANCELLED'

export interface User { id: number; username: string; displayName: string; role: Role }
export interface Auth { token: string; user: User }
export interface Child { id: number; name: string; gradeBand: GradeBand; notes?: string }
export interface Capability { id?: number; serviceType: ServiceType; subject?: string; gradeBand: GradeBand; lessonMode: LessonMode }
export interface TutorProfile {
  id: number
  userId: number
  displayName: string
  education: string
  bio: string
  avatarUrl?: string
  approvalStatus: ApprovalStatus
  reviewNote?: string
  capabilities: Capability[]
  submittedAt?: string
  approvedAt?: string
}
export interface Application {
  id: number
  orderId: number
  tutorId: number
  tutorName: string
  education: string
  tutorAvatarUrl?: string
  message: string
  status: ApplicationStatus
  appliedAt: string
}
export interface GrowthReport {
  id?: number
  studyCompletion: string
  homeworkCompletion?: string
  focusHabit?: string
  emotionState?: string
  highlights?: string
  problems?: string
  nextPlan?: string
}
export interface Appointment {
  id: number
  orderId: number
  tutorId: number
  tutorName: string
  startAt: string
  endAt: string
  status: AppointmentStatus
  checkInAt?: string
  checkOutAt?: string
  parentFeedback?: string
  cancellationReason?: string
  adminResolution?: string
  report?: GrowthReport
}
export interface OrderSummary {
  id: number
  childName: string
  parentName: string
  tutorName?: string
  serviceType: ServiceType
  subject?: string
  gradeBand: GradeBand
  lessonMode: LessonMode
  status: OrderStatus
  totalSessions: number
  completedSessions: number
  createdAt: string
  scheduleText: string
}
export interface GrowthPlan {
  id: number
  orderId: number
  overallGoal: string
  phasePlan: string
  updatedAt: string
}
export interface OrderDetail {
  summary: OrderSummary
  goal: string
  currentSituation?: string
  address?: string
  reviewNote?: string
  applications: Application[]
  appointments: Appointment[]
  growthPlan?: GrowthPlan
}
export interface Dashboard {
  totalOrders: number
  recruitingOrders: number
  activeOrders: number
  completedSessions: number
  pendingTutors: number
}
export interface AppNotification {
  id: number
  title: string
  content: string
  refType?: string
  refId?: number
  readAt?: string
  createdAt: string
}
export interface CancelReview {
  appointmentId: number
  orderId: number
  childName: string
  tutorName: string
  startAt: string
  endAt: string
  reason: string
}
export interface StudentListItem {
  id: number
  name: string
  gradeBand: GradeBand
  notes?: string
  parentId: number
  parentName: string
  parentUsername: string
  totalOrders: number
  activeOrders: number
  completedSessions: number
}
export interface StudentOrder {
  id: number
  serviceType: ServiceType
  subject?: string
  tutorName: string
  status: OrderStatus
  scheduleText: string
  lessonMode: LessonMode
  completedSessions: number
  totalSessions: number
  createdAt: string
}
export interface StudentDetail {
  profile: StudentListItem
  orders: StudentOrder[]
}
export interface CompletedService {
  appointmentId: number
  orderId: number
  childName: string
  parentName: string
  serviceType: ServiceType
  subject?: string
  gradeBand: GradeBand
  lessonMode: LessonMode
  address?: string
  startAt: string
  endAt: string
  checkInAt?: string
  checkOutAt?: string
  studyCompletion?: string
  parentFeedback?: string
}


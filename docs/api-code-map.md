# 接口与代码对应说明

浏览器访问 `http://47.111.206.67` 时，Nginx 提供 Vue 前端静态文件，并把 `/api/` 和 `/ws` 请求转发到本机 `8080` 端口的 Spring Boot 服务。

通用处理链路：

```text
Vue 页面事件
  → src/api.ts 发送 HTTP 请求
  → JWT 过滤器识别登录用户
  → Controller 接收参数并检查角色
  → Service 执行业务校验和状态流转
  → Mapper 操作 MySQL
  → ApiResponse 返回 JSON
  → 前端刷新页面并展示结果
```

## 常用接口

| 接口 | 前端代码 | 后端 Controller / Service | 数据库 |
|---|---|---|---|
| `POST /api/auth/login` | `views/LoginView.vue` 的 `submit()`；`stores/auth.ts` 的 `login()` | `AuthController.login()` → `AuthService.login()` | 查询 `app_user` |
| `POST /api/parent/children` | `views/ParentWorkspace.vue` 的 `saveChild()` | `ParentController.createChild()` → `ProfileService.createChild()` | 插入 `child_profile` |
| `PUT /api/parent/children/{id}` | `views/ParentWorkspace.vue` 的 `saveChild()` | `ParentController.updateChild()` → `ProfileService.updateChild()` | 修改 `child_profile` |
| `DELETE /api/parent/children/{id}` | `views/ParentWorkspace.vue` 的 `removeChild()` | `ParentController.deleteChild()` → `ProfileService.deleteChild()` | 删除 `child_profile` |
| `POST /api/parent/orders` | `views/ParentWorkspace.vue` 的 `createOrder()` | `ParentController.createOrder()` → `OrderService.create()` | 插入 `companion_order` |
| `POST /api/admin/orders/{id}/publish` | `views/AdminOrderDetail.vue` 的 `publish()` | `AdminController.publish()` → `OrderService.publish()` | 修改 `companion_order`，写入通知 |
| `POST /api/tutor/orders/{id}/apply` | `views/TutorWorkspace.vue` 的 `submitApply()` | `TutorController.apply()` → `OrderService.apply()` | 插入 `service_application` |
| `POST /api/admin/orders/{id}/shortlist` | `views/AdminOrderDetail.vue` 的 `pushCandidate()` | `AdminController.shortlist()` → `OrderService.shortlist()` | 修改 `service_application`，写入通知 |
| `POST /api/parent/orders/{id}/select-tutor` | `views/ParentOrderDetail.vue` 的 `selectTutor()` | `ParentController.selectTutor()` → `OrderService.selectTutor()` | 修改报名状态、最终老师和订单状态 |
| `POST /api/admin/orders/{id}/appointments` | `views/AdminOrderDetail.vue` 的 `addAppointment()` | `AdminController.createAppointment()` → `LessonService.createAppointment()` | 插入 `lesson_appointment` |
| `POST /api/tutor/appointments/{id}/check-in` | `views/TutorOrderDetail.vue` 的 `checkIn()` | `TutorController.checkIn()` → `LessonService.checkIn()` | 修改 `lesson_appointment` 的状态和开始时间 |
| `POST /api/tutor/appointments/{id}/complete` | `views/TutorOrderDetail.vue` 的 `complete()` | `TutorController.complete()` → `LessonService.complete()` | 更新服务状态和次数，插入 `growth_report` |
| `POST /api/parent/appointments/{id}/feedback` | `views/ParentOrderDetail.vue` 的 `sendFeedback()` | `ParentController.feedback()` → `LessonService.parentFeedback()` | 修改 `lesson_appointment.parent_feedback` |
| `POST /api/admin/appointments/{id}/resolve-cancel` | `views/AdminWorkspace.vue` 或 `AdminOrderDetail.vue` 的取消处理方法 | `AdminController.resolveCancellation()` → `LessonService.resolveCancellation()` | 更新取消状态及订单完成次数 |

## 演示时如何定位代码

1. 打开浏览器开发者工具，切换到 Network。
2. 执行一次操作，例如“添加孩子”。
3. 找到请求 `POST /api/parent/children`。
4. 前端入口为 `frontend/src/views/ParentWorkspace.vue` 的 `saveChild()`。
5. 后端入口为 `backend/src/main/java/com/hzb/tutoring/controller/ParentController.java` 的 `createChild()`。
6. 业务处理在 `ProfileService.createChild()`，最终由 `ChildProfileMapper.insert()` 写入 `child_profile` 表。

## 文件位置

- 前端 API 封装：`frontend/src/api.ts`
- 后端统一响应：`backend/src/main/java/com/hzb/tutoring/common/ApiResponse.java`
- JWT 鉴权：`backend/src/main/java/com/hzb/tutoring/security/JwtAuthFilter.java`
- 业务服务：`backend/src/main/java/com/hzb/tutoring/service/`
- 数据库建表：`backend/src/main/resources/schema.sql`


# 系统架构与状态流转

## 总体结构

```mermaid
flowchart LR
    P[家长 Web 端] --> API[Spring Boot API]
    T[陪伴师 Web 端] --> API
    A[管理员 Web 端] --> API
    API --> DB[(MySQL)]
    API --> WS[WebSocket 通知]
    WS --> P
    WS --> T
    WS --> A
```

前端是同一个 Vue 3 单页应用，根据登录角色展示家长、陪伴师或管理员工作台。后端采用单体分层结构，避免课程版引入不必要的分布式复杂度。

## 后端模块

- `security`：JWT 登录令牌、接口角色鉴权和用户上下文。
- `controller`：家长、陪伴师、管理员和通知接口。
- `service`：订单匹配、服务安排、打卡、取消审核和成长记录。
- `mapper`：MyBatis-Plus 数据访问。
- `websocket`：按用户标识推送持久化通知。

## 订单状态

```text
SUBMITTED 待审核
  ↓ 管理员发布
RECRUITING 招募中
  ├─ 管理员可持续推送新的候选人
  └─ 家长可随时从已推送候选人中选择
  ↓ 家长选择
ACTIVE 服务中
  ↓ 全部服务次数完成
COMPLETED 已完成
```

管理员可在服务完成前取消订单。家长可在服务正式匹配前取消需求。

## 服务记录状态

```text
SCHEDULED 待打卡
  ↓ 开始打卡
IN_PROGRESS 服务中
  ↓ 结束打卡并提交反馈
COMPLETED 已完成
```

取消分支：

- 陪伴师不能直接取消预约，只能提交取消申请：`SCHEDULED → CANCEL_REVIEW`。
- 管理员审核同意后进入 `CANCELLED`，不扣减服务次数。
- 管理员也可以直接取消尚未执行的预约，同样不扣减服务次数。
- 家长端只能查看取消状态，不能直接取消订单或预约。

打卡窗口为计划开始前 30 分钟至计划结束后 30 分钟。结束打卡与成长报告在同一数据库事务中完成，每次只能累计一次。

## 权限边界

- 家长只能访问自己的孩子、订单、通知和服务记录。
- 陪伴师必须通过资料审核，才能查看匹配订单、报名并执行打卡。
- 陪伴师只能访问自己报名的订单或最终分配给自己的订单。
- 管理员负责审核陪伴师、发布订单、提交候选人和处理临期取消。
- 未匹配前，陪伴师不能看到线下地址等敏感信息。

## 数据库主表

- `app_user`、`child_profile`：账号与孩子档案。
- `tutor_profile`、`tutor_capability`：陪伴师资质与服务能力。
- `companion_order`：服务需求及全流程状态。
- `service_application`：报名、入围和最终选择。
- `lesson_appointment`：服务安排、打卡、取消与家长反馈。
- `growth_plan`、`growth_report`：成长计划与课后记录。
- `order_event`、`notification`：操作审计与消息通知。


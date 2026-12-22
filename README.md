# 儿童成长陪伴服务匹配与记录系统

基于 Spring Boot 3、Vue 3 和 MySQL 的多角色课程项目。系统将微信群中的订单招募、老师报名、管理员筛选、家长选择和陪伴反馈流程产品化。

![登录页](docs/login.png)

在线演示：<http://47.111.206.67>

## 核心流程

```text
家长提交孩子与服务需求
  → 管理员审核并发布订单
  → 匹配能力的陪伴师报名
  → 管理员筛选候选人并发送给家长
  → 家长选择陪伴师
  → 管理员安排具体服务
  → 陪伴师开始打卡 / 结束打卡 / 提交成长记录
  → 家长查看反馈并提交意见
```

## 角色

- 家长：维护孩子档案、提交日常陪读或科目补课需求、在管理员推荐的人选中选择陪伴师、查看成长计划与报告。
- 陪伴师：维护能力、报名公开订单、查看服务安排、开始/结束打卡并提交结构化成长记录。
- 管理员：审核陪伴师、审核并发布订单、筛选候选人、安排服务时间、查看服务进度。

系统还会校验打卡时间窗口，并处理提前取消与临期取消：距离服务开始 24 小时以上的取消直接生效，不足 24 小时的取消进入管理员审核。管理员可以同意取消，也可以按缺席扣减一次服务。

## 项目文档

- [系统架构与状态流转](docs/architecture.md)
- [接口与前后端代码对应说明](docs/api-code-map.md)
- [课程验收演示脚本](docs/demo-script.md)
- [阿里云部署说明](docs/deployment.md)
- [验收检查清单](docs/acceptance-checklist.md)

## 本地运行

### 方式一：无 MySQL 快速演示

本地已内置 H2 数据库演示配置：

```powershell
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=local"
```

数据保存在 `backend/data/tutoring.mv.db`。

### 方式二：使用 MySQL

#### 创建数据库

在 MySQL 中创建数据库，并使用环境变量提供连接信息：

```sql
CREATE DATABASE tutoring_platform CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/tutoring_platform?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="你的密码"
```

#### 启动后端

```powershell
cd backend
mvn spring-boot:run
```

后端默认为 `http://localhost:8080`。

### 3. 启动前端

```powershell
cd frontend
npm install
npm run dev
```

前端默认为 `http://localhost:5173`。

## 演示账号

首次启动时自动创建：

| 角色 | 用户名 | 密码 |
|---|---|---|
| 管理员 | `admin` | `Admin123!` |
| 家长 | `parent_demo` | `Parent123!` |
| 陪伴师 | `tutor_demo` | `Tutor123!` |

丰富演示数据还提供以下账号：

- 家长：`parent_lin`、`parent_wang`、`parent_chen`，密码均为 `Parent123!`。
- 已认证陪伴师：`tutor_math`、`tutor_english`、`tutor_primary`，密码均为 `Tutor123!`。
- 待审核陪伴师：`tutor_pending`，密码为 `Tutor123!`。

演示库包含 10 个用户、5 个孩子、5 个陪伴师、11 个服务订单，并覆盖待审核、招募中、待家长选择、服务中、已完成、已取消和取消审核等状态。

生产环境应设置 `APP_SEED_DEMO=false`，并更换管理员密码与 JWT 密钥。

## 测试

```powershell
cd backend
mvn test

cd ..\frontend
npm run build
```

## 部署

`deploy/` 提供 Docker Compose 与 Nginx 配置。详细步骤见 `docs/deployment.md`。


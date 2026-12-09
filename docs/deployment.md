# 阿里云部署说明

## 1. 准备服务器

- 推荐 Ubuntu 22.04 / 24.04，至少 2 核 2 GB。
- 在阿里云安全组放行 TCP 80；如需 HTTPS，再放行 443。
- 安装 Docker Engine 和 Docker Compose Plugin。

## 2. 上传代码

将 `tutoring-platform` 目录上传到服务器，或从 GitHub 克隆。

## 3. 配置环境变量

```bash
cd tutoring-platform/deploy
cp .env.example .env
nano .env
```

必须修改数据库密码、MySQL root 密码和 JWT 密钥。课程演示可保留 `APP_SEED_DEMO=true`，以便创建演示账号。

## 4. 启动

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

浏览器访问：

```text
http://服务器公网IP
```

## 5. 不同网络验收

分别使用电脑 Wi-Fi 和手机热点访问同一公网地址，登录家长账号完成以下流程：

1. 新增孩子档案并提交服务需求。
2. 管理员登录后审核并发布订单。
3. 陪伴师报名，管理员提交候选人。
4. 家长选择陪伴师。
5. 管理员添加一次服务安排。
6. 陪伴师开始打卡并提交成长反馈。
7. 家长查看反馈并提交家长意见。

每一步都应刷新数据库或管理页面确认状态已经持久化。

## 6. 后续配置域名与 HTTPS

域名解析到服务器后，可使用 Caddy、Certbot 或阿里云证书替换当前 HTTP 入口。若使用中国大陆服务器和域名，应按规定完成 ICP 备案。


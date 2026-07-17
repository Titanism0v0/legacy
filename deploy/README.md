# 部署（Docker Compose + Nginx + Vue2 + Spring Boot）

本目录给出一套“初始化一次 + 之后 push 自动更新”的部署方式。

假设你在服务器上创建的部署根目录为：
- `DEPLOY_DIR=/root/overseas-purchase/deploy`

需要你在服务器上（一次性）创建这些目录（权限要让 `root` 可写）：
- `$DEPLOY_DIR/frontend/dist`（由 CI 覆盖）
- `$DEPLOY_DIR/backend/app.jar`（由 CI 覆盖，建议命名固定为 `app.jar`）
- `$DEPLOY_DIR/backend/uploads`（上传/回显使用，持久化）
- `$DEPLOY_DIR/nginx/default.conf`（由本仓库文件挂载，通常你把 `deploy/` 整体放到服务器即可）

## 1) 服务器端创建运行时环境变量（只需一次）
在 `$DEPLOY_DIR` 放一个 `.env` 文件（示例见本仓库的 `deploy/.env.example`），例如：
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET`
- `PAYMENT_PROVIDER`
- `ALIPAY_APP_ID` / `ALIPAY_PRIVATE_KEY_PATH` / `ALIPAY_PUBLIC_KEY_PATH` / `ALIPAY_NOTIFY_URL`（或对应微信参数）
- `FILE_UPLOAD_PATH`
- `MODERATION_ENABLED` / `MODERATION_AI_REQUIRED`
- `MODERATION_BASE_URL` / `MODERATION_API_KEY` / `MODERATION_MODEL`
- `MYSQL_ROOT_PASSWORD`
- `REDIS_HOST` / `REDIS_PORT` / `PERFORMANCE_REDIS_ENABLED`
- `JAVA_OPTS`（用于堆内存、GC 日志、时区和编码等 JVM 参数）

> 注意：CI/CD 不会帮你生成 `.env`，密钥请自己填写。

JWT 必须在服务器上生成后写入 `.env`，不要复用示例值：

```bash
openssl rand -hex 64
```

将输出填入 `JWT_SECRET=`。后端会拒绝空值、占位值、旧仓库默认值和不足 64 UTF-8 字节的密钥；轮换该值会使所有旧登录 Token 失效，需通知用户重新登录。

首次管理员不再由初始化 SQL 写入固定账号或固定密码。由受控运维终端生成 BCrypt 哈希并在受保护的 MySQL 会话中创建管理员；密码不应出现在 shell 历史、Git、日志或 SQL 文件中。例如服务器已安装 `htpasswd` 时：

```bash
read -rsp "Admin password: " ADMIN_PASSWORD; echo
ADMIN_HASH="$(htpasswd -bnBC 12 '' "$ADMIN_PASSWORD" | tr -d ':\n')"
unset ADMIN_PASSWORD
printf '%s\n' "$ADMIN_HASH"
```

只将输出的哈希粘贴到受保护的数据库会话；完成建号后清空终端缓冲和临时文件。

## 2) 首次初始化 MySQL
启动 docker-compose 后，由后端 JAR 内的 Flyway 负责建表和版本校验；迁移失败会阻止后端启动。不要再向 MySQL 初始化目录复制或导入历史 `schema.sql`。如需在非生产环境重建演示数据，请使用 `scripts/mysql_rebuild_and_verify.sh --mode rebuild`，并显式提供可访问的 `MIGRATION_DB_URL`。

## 3) 启动服务
在 `$DEPLOY_DIR` 目录下执行（确保 docker 与 compose 都可用）：
- `docker compose up -d`

首次启动完成后，浏览器访问：
- `http://你的服务器IP/`

## 4) 后续自动更新（push -> GitHub Actions -> CI）
每次你 push 到 `main` 分支：
1. CI 在 GitHub 构建前端 `dist/`
2. CI 在 GitHub 构建后端 `jar`
3. CI 通过 SSH/SCP 覆盖：
   - `$DEPLOY_DIR/frontend/dist/*`
   - `$DEPLOY_DIR/backend/app.jar`
4. CI 重启 `backend` 容器使新 jar 生效

页面静态资源通常可直接刷新生效；如果遇到缓存，建议浏览器强制刷新。

生产部署使用 GitHub Environment `production`。仓库管理员必须在 Settings → Environments 中为该环境配置 Required reviewers，并将 `Pull Request CI` 的三个 Job 设置为 `main` 分支必过检查。发布工作流的构建 Job 在 GitHub 托管 Runner 上运行；只有构建产物完成后，受保护的部署 Job 才会进入审批和 self-hosted Runner 队列。

同一时间只允许一个 `auto-deploy-main` 工作流修改部署目录，`cancel-in-progress=false` 保证新提交排队，不会中断正在进行的备份、文件切换或回滚。仓库管理员应在非生产 self-hosted Runner 上连续触发两次 `workflow_dispatch`，确认第二次处于 queued；再人为使健康检查失败，确认工作流整组回滚且最终状态为失败。

## 5) 重要路径约定（与你的代码强相关）
- 后端 WebSocket 最终路径：`/api/ws/chat`
- 前端所有 API：`/api/...`
- 上传回显 URL：后端返回 `/api/upload/...`
- 上传文件落盘依赖：代码里使用 `System.getProperty("user.dir") + /uploads/`
  - 因此 backend 容器必须用挂载目录作为工作目录并挂载 `backend/uploads` 到容器 `/app/uploads`
- Redis 默认作为可开关缓存中间件使用，部署环境可设置 `PERFORMANCE_REDIS_ENABLED=true` 开启分类、汇率等高频只读接口缓存
- JVM GC 日志默认写入 backend 容器的 `/app/logs/gc.log`，可配合性能压测脚本记录优化前后的响应时间与 GC 行为
- Actuator 只暴露 `/api/actuator/health` 和 `/api/actuator/health/readiness`，且不显示组件或异常详情；部署先检查 readiness，再检查首页和业务接口。
- 应用日志持久化到 `backend/logs` 并按大小/日期轮转，Nginx access log 不记录查询串，告警阈值和故障注入步骤见 `deploy/observability.md`。

## 6) HTTP/IP 与 HTTPS 准备

- 当前 `deploy/nginx/default.conf` 继续提供 HTTP/IP 兼容模式，并带基础 CSP、frame、MIME 嗅探和 Referrer 安全头；该模式不适合公网传输 JWT、KYC 或支付信息。
- `deploy/nginx/https.example.conf` 提供 HTTP 308 跳转、TLS 1.2/1.3、HSTS 和安全头示例，不会申请证书，也不包含虚构域名。
- 启用 HTTPS 前，运维人员必须将示例复制为服务器上的实际配置，填写已解析域名，把真实证书和私钥放进权限受控的 `TLS_CERT_DIR`，再将 `NGINX_CONFIG_PATH` 指向该配置。Compose 会把证书目录只读挂载到 `/run/secrets`。
- 生产 `CORS_ALLOWED_ORIGINS` 必须是实际 HTTPS 前端 Origin（多个值用英文逗号分隔），禁止 `*`、路径、查询参数和用户信息。默认 localhost 值仅用于本地联调。
- 切换前执行 `nginx -t`；切换后使用 `curl` 检查 HTTP 跳转、证书链、HSTS/CSP、合法 Origin 预检和随机 Origin 拒绝。
- 支付二维码由支付宝/微信网关动态生成，不依赖站点域名拼接；仍须在支付平台配置并复核实际 HTTPS 回调地址。
- 无论使用 HTTP 还是 HTTPS，都必须保留 `/api/` 原路径反代。后端 `context-path=/api`，因此 `proxy_pass http://backend:8080` 不能追加会剥离 `/api` 的尾斜杠。
- `/api/ws/` 必须继续传递 `Upgrade`/`Connection`，最终 WebSocket 地址为 `/api/ws/chat`。

## 7) 自动部署与回滚约束

自动部署为每个 commit 创建不可变 `release ID`（短 SHA）目录，并在激活前创建同一 ID 的四件套备份：

```text
backups/<release-id>/frontend-dist.tar.gz
backups/<release-id>/app.jar
backups/<release-id>/database.sql.gz
backups/<release-id>/uploads.tar.gz
backups/<release-id>/manifest.sha256
```

工作流会校验 manifest，停止 backend 写入，激活同一 release 的 dist/JAR，重启 backend 与 nginx，并检查 `/` 和 `/api/product/list?...`。激活或健康检查失败时，工作流调用 `deploy/scripts/rollback-release.sh <release-id> --yes` 恢复同一组 dist、JAR、数据库和 uploads。

脚本只能在已配置 `.env`、MySQL 容器运行且 `DEPLOY_DIR` 为绝对路径的部署主机上执行。不要在本地或生产之外未经演练地手工传递 `--yes`。

备份脚本使用 `umask 077`，并在完成后拒绝任何可被组用户或其他用户读取的目录/文件。生产 GitHub Environment 必须配置非敏感变量 `BACKUP_MIRROR_DIR`，指向 `DEPLOY_DIR` 之外、由运维挂载的独立存储；传输加密与存储端加密由该挂载负责，访问凭据只配置在 Runner/宿主机，不进入仓库或日志。脚本先复制到隐藏的临时目录，异地再次执行 manifest 校验后才原子改名；任一步失败都会删除本地不完整备份和异地临时副本。

- 生产机固定保留最近 5 组。
- 异地保留数由 Environment 变量 `MIRROR_KEEP_BACKUPS` 控制，必须不少于 5，建议结合存储端生命周期保留更长周期。
- 每月至少在隔离 MySQL 与 uploads 目录执行一次恢复抽检，记录 release ID、操作者、耗时、四项哈希与结果，不记录 SQL、上传内容或密钥。
- Linux/CI 可运行 `bash deploy/scripts/test-release-backup.sh`，验证权限、双份哈希、失败清理以及损坏 manifest 拒绝逻辑。

## 8) 动态支付与历史私有资产治理

- `PAYMENT_PROVIDER` 默认是 `ALIPAY`；没有完整网关配置时必须安全失败，不得回退到固定二维码或人工凭证。
- 新订单只使用动态预下单和状态查询；`/upload/payment-proof`、KYC 收款码上传和人工确认端点已停止使用。
- 历史 `LEGACY_QR` 流水只读展示。买家与商家删除订单仅隐藏各自列表，管理员不能全局删除财务订单，只能通过字段白名单接口纠正并留下审计记录。
- 数据库治理脚本 `database/legacy_private_assets_cleanup_20260717.sql` 只能在人工核对候选、设置批次号并完成备份后执行，且必须人工选择 `COMMIT`；回滚使用同批次 rollback SQL。
- 文件先按导出的 `asset_id,relative_path,sha256` 清单移动到隔离目录，保留整整七天。七天内可用 restore 脚本恢复；永久清除不属于自动脚本，必须单独审批，执行后不可逆。


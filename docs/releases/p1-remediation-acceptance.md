# P1 整改验收记录（本地一次性环境，2026-07-15）

## 验收结论

P0/P1 的代码级阻断项已关闭，本地一次性 MySQL 8.0、真实浏览器业务链路和整组回滚均已实演通过。当前结论为：**允许进入受控发布流程，不再因 P0/P1 代码问题 hold；实际部署前仍必须完成目标环境变量、备份落点和 MySQL 版本复核。**

本次未部署、未推送、未连接生产数据库、未修改线上环境。所有数据库写入、账号、订单、上传文件和回滚故障注入均发生在本机一次性环境中。

## 环境边界

| 项目 | 本次环境 |
| --- | --- |
| Git 分支 | `codex/p1-remediation` |
| 基线提交 | `9f2c400 refactor(database): version schema changes with flyway` |
| MySQL | Docker `mysql:8.0`，实际版本 8.0.46，仅绑定 `127.0.0.1:33306` |
| 后端 | 本地 8080，`server.servlet.context-path=/api` |
| 前端 | 本地 8081，真实 Chromium 浏览器 |
| 上传目录 | 本机临时目录，与仓库和生产 uploads 隔离 |
| 回滚拓扑 | 临时 JRE 后端容器 + Nginx，Nginx 仅绑定 `127.0.0.1:80` |

## 验收中发现并修复的问题

| 问题 | 根因 | 修复与回归证据 |
| --- | --- | --- |
| 商品卖家昵称为空时首页报错 | `Avatar.vue` 直接读取 `name.length` | 空值回退为 `''`；新增 null 名称单测 |
| 主布局出现 Vue 状态冲突警告 | 全局 currency mixin 与 `MainLayout` 同时定义 `currentCurrency` | 移除本地重复状态，选择器改为单向 `:value`；新增单测 |
| 管理员无法查看付款凭证 | 管理端订单详情未读取私有 `paymentProof` asset | 新增带 Token 的 Blob 回读、预览与 Object URL 释放；浏览器验证 828×1124 PNG 完整显示 |
| 四件套备份必然在 manifest 校验时报文件不存在 | `sha256sum -c` 未在 manifest 所在目录执行，相对路径解析错误 | 校验改为在 `$backup_root` 内执行；新增脚本回归测试，随后完整回滚实演通过 |

## 自动化验证证据

| 验证项 | 结果 |
| --- | --- |
| `mvn test` | 123 tests，0 failures，0 errors，1 skipped（常规环境未提供 Flyway 临时库 URL） |
| `FLYWAY_IT_JDBC_URL=... mvn -Dtest=FlywayMigrationTest test` | 2 tests，0 failures，0 errors；覆盖空库、旧库 baseline、重复迁移和坏迁移拒绝 |
| `scripts/mysql_rebuild_and_verify.sh --mode rebuild ...` | 在一次性 MySQL 8.0.46 成功重建；utf8mb4、中文分类、60 个商品、V1–V4、`upload_asset` 和关键索引均通过 |
| `npm ci` | 成功，安装 797 个包 |
| `npm run test:unit` | 6/6 通过 |
| `npm run lint` | 通过，0 error |
| `npm run build` | 通过；保留既有 Browserslist 与包体积警告 |
| `npm audit --omit=dev --json` | 3 low，0 moderate，0 high，0 critical |
| `docker compose ... config --quiet` | 通过 |
| `.github/workflows/auto-deploy.yml` YAML 解析 | 通过 |
| `git diff --check` | 通过 |

`npm ci` 的全依赖审计仍报告 20 项（3 low、12 moderate、5 high）；生产依赖审计没有 high/critical，high 项来自开发依赖，未在本次验收中使用破坏性强制升级。

## 数据库与 Flyway 证据

- 空库迁移、无 Flyway 历史旧库 baseline、二次迁移无待办、故意损坏迁移失败四条路径均通过。
- 应用在 MySQL 8.0.46 上启动成功，`flyway_schema_history` 为 V1–V4 且全部 `success=1`：
  - V1 `legacy schema baseline`
  - V2 `create upload asset`
  - V3 `migrate runtime schema changes`
  - V4 `seed category tax profiles`
- `mysql_rebuild_and_verify.sh` 仅对一次性容器执行了显式授权的 destructive rebuild；容器清理后不会保留数据。

## 真实浏览器冒烟矩阵

| 场景 | 结果 |
| --- | --- |
| JPEG 身份材料与 PNG 收款码上传 | 通过；保留浏览器原始扩展名，签名不匹配图片被拒绝 |
| 刷新后 KYC Blob 回读 | 通过；卖家与管理员预览均完整，828×1124 |
| 买家付款页读取卖家私有收款码 | 通过；`blob:` URL、HTTP 200 |
| PNG 付款凭证提交 | 通过；`PAYMENT_PROOF` asset 绑定订单，路径保持 `.png` |
| 管理员查看并审核付款凭证 | 通过；Blob 预览完整，订单由 `PENDING_AUDIT/SUBMITTED` 进入 `PENDING_SHIPMENT/PAID` |
| 公开头像 | 匿名 HTTP 200，`Content-Type: image/jpeg` |
| 匿名/无效 Token 私有文件 | HTTP 401 |
| 陌生有效用户读取 KYC | HTTP 403 |
| 禁用用户旧 Token | 私有文件与 `/user/info` 为 401；公开推荐与社区为 200（匿名语义） |
| 删除卖家旧 Token | 私有文件与 `/user/info` 为 401；公开推荐与社区为 200（匿名语义） |
| 有效买家 Token | `/user/info`、推荐、社区和本人付款凭证均为 200 |
| 管理端图表 | ECharts canvas 正常，控制台 0 error |
| 商家销售总览 | 2 个 canvas；订单数 1、总额 12618.16、待发货 1，控制台 0 error |

权限矩阵中人为触发的 401/403 会在浏览器控制台形成预期的失败请求；业务页面正常路径未出现未预期 console error。

## 四件套回滚实演

- release ID：`local-p1-20260715`
- 备份脚本：`deploy/scripts/create-release-backup.sh`
- 回滚脚本：`deploy/scripts/rollback-release.sh`
- 四件套：`frontend-dist.tar.gz`、`app.jar`、`database.sql.gz`、`uploads.tar.gz`
- `manifest.sha256`：四项均校验为 `OK`

故障注入步骤：先建立健康基线并创建备份，再同时替换为无效 JAR、变更前端 index、修改 uploads 标记并向数据库插入临时分类；坏 JAR 使 API 健康检查超时。随后使用同一 release ID 执行回滚。

| 复核项 | 基线 | 回滚后 |
| --- | --- | --- |
| frontend index SHA-256 | `DC91FC3F97FC34D4039A827A0AB4B7EE03E094E8824F30C61A81F0BCB2FF1BFA` | 完全一致 |
| JAR SHA-256 | `56FE5B2079D399F5037D906538C309B74DFB731A5EE2B064F7296E7D2863ECDF` | 完全一致 |
| uploads 样本 SHA-256 | `E4F5F09AF1176CEA7AE7A90A6565AE86919C21FEBF2E682371DB15C3D877C76C` | 完全一致 |
| category/user/order/upload_asset 行数 | `6 / 4 / 1 / 3` | `6 / 4 / 1 / 3` |
| 故障注入分类 | 0 | 0 |
| `/` | 200 | 200 |
| `/api/product/list?status=ON_SALE&page=1&size=1` | 200 | 200 |

回滚脚本启动后经历 7 次预期的 502 重试，应用恢复后健康检查通过；证明脚本会等待后端就绪，而不是把首次启动延迟误判为最终失败。

## 剩余风险与发布前动作

- 目标服务器必须使用受支持的 MySQL 8.0，并再次确认 `flyway_schema_history` 为 V1–V4。
- 实际部署前仍须在目标部署目录创建并校验新的四件套备份；本地备份不能替代服务器备份。
- 服务器 `.env` 的 `JWT_SECRET`、数据库账号、支付域名和 uploads 挂载必须由运维复核；本次未读取或修改线上密钥。
- 前端仍有既有包体积、19 个 `no-console` warning 和 Browserslist 数据过期提示，属于后续性能/维护项，不构成本次 P0/P1 安全与发布一致性阻断。
- 仓库中的旧静态 `qrcode.png` 实际为 JPEG 签名，但当前付款链路不再引用该文件；建议后续清理旧文档与资源，避免运维误用。

## 发布建议

P0/P1 本地验收通过，建议从 **hold** 调整为 **conditional go**：可以进入受控发布，但发布窗口内必须执行目标环境的迁移前备份、启动后 V1–V4 检查、私有文件/付款凭证快速冒烟；任何一项失败，立即按同一 release ID 恢复 dist、JAR、数据库和 uploads。

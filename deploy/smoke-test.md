# 部署后冒烟测试清单

用于每次本地或服务器部署后快速确认核心链路是否可用。

## 1. 基础服务

- 后端健康：访问 `GET /api/product/list?status=ON_SALE&page=1&size=10`，确认返回成功响应。
- 前端页面：访问首页、登录页、商品详情页，确认静态资源加载正常。
- Redis 配置：当 `PERFORMANCE_REDIS_ENABLED=true` 时，检查后端日志没有 Redis 连接异常。

## 2. 跨境交易链路

- 商品详情：确认能看到跨境计价信息，包括汇率、运费、保险费和税费提示。
- 下单：普通用户提交订单后，订单进入待支付或支付处理中状态。
- 订单洞察：访问订单详情或 `GET /api/order/{id}/insight`，确认费用拆分、税费口径、风控摘要和履约流可返回。

## 3. 履约状态机

- 商家端售出订单：从待发货推进到采购中、已采购、国际运输、清关中、仓库验货、国内配送。
- 物流校验：推进到国际运输必须填写跨境物流号；推进到国内配送或已发货必须填写国内物流号。
- 状态约束：不允许倒退状态，不允许在已完成或已取消订单上继续推进履约。

## 4. 实时提醒

- 买家和商家分别登录不同浏览器窗口。
- 商家推进订单履约状态后，买家侧应收到订单履约更新通知。
- 买家和商家聊天时，未读数能刷新；同一账号打开多个窗口时均可收到 WebSocket 消息。

## 5. 看板与性能

- 管理端工作台：确认待审核、履约中订单、清关/验货待办、订单趋势和状态分布可展示。
- 商家端销售总览：确认订单趋势、热销商品、履约中、清关/验货等指标可展示。
- 性能对比：使用 `scripts/compare_performance.ps1` 对优化前后环境生成 Markdown 报告。

## 6. 自动验证命令

```powershell
mvn -q test
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run test:e2e
npm.cmd --prefix frontend run lint
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend audit --omit=dev
docker compose -f deploy\docker-compose.yml --env-file deploy\.env.example config --quiet
powershell -ExecutionPolicy Bypass -File .\scripts\compare_performance.ps1 -BeforeBaseUrl "http://localhost:8080/api" -Iterations 3 -Warmup 1
```

PR CI 的 `Backend tests` 使用一次性 MySQL 8.0 服务设置 `FLYWAY_IT_*`，并解析 Surefire XML 强制 `FlywayMigrationTest` 的 skipped 数为 0。`Browser smoke` 启动真实 Vue 开发服务器，以固定、无生产数据的网络夹具验证浏览器协议；CI 将全部 Chromium 用例重复三次，失败时上传 screenshot、video、trace 和 HTML 报告。该浏览器 Job 不代替部署后真实后端/数据库冒烟。

## 7. 演示数据检查

- 先以只读查询审查 `database/demo_data_cleanup_20260624.sql` 生成的候选记录；不得在生产库直接执行。
- 确认首页不再显示“测试商品”“商家测试”、违禁品标题、空/占位发货地或 Picsum/Unsplash 外链图片。
- 确认至少六个分类有可展示商品，并分别验证分类筛选、关键词搜索、第二页、详情与推荐列表。
- 确认 58 个在售商品均使用不同的 `/demo/products/catalog/*.webp` 本地路径，不再使用六张通用分类 SVG、随机图或素材站运行时外链。
- 对清单中的 58 个图片 URL 逐一请求，确认 HTTP 200 且 `Content-Type` 为 `image/webp`；来源和许可记录见 `frontend/public/demo/products/catalog/SOURCES.md`。
- 检查首页瀑布流保留图片自然比例、卡片不重叠；抽查商品详情、商家商品列表和管理端商品列表缩略图不回退到 `/placeholder.svg`。
- 执行 `node tools/demo-images/verify-catalog.mjs`，确认输出 `PASS: 58 unique local WebP assets verified`。
- 执行图片映射 SQL 前，确认目标数、标题不匹配数和备份数分别为 `58 / 0 / 58`；需要回滚时使用 `database/demo_product_images_20260624_rollback.sql`。

## 8. 违禁内容与 AI 故障降级

- 商品新增/编辑与社区发帖分别测试正常内容、疑似引流内容和明确违规内容。
- 中文和英文分别覆盖毒品、武器、色情、赌博与站外引流；明确违规应拦截或下架，疑似内容应进入人工复核。
- 暂时关闭模型服务或配置不可达地址，确认内容进入人工复核/规则兜底，不能默认发布或上架。
- 分别模拟连接失败、超时与非法 JSON，公开响应只应出现简短提示，不得出现端点、Provider、模型名、堆栈或原始异常。

## 9. 公开接口脱敏与分页一致性

- 匿名访问商品列表、商品详情、推荐与社区列表，确认响应中不含 `auditRemark`、`aiReason`、`moderationProvider`、`moderationModel` 等后台审核细节。
- 商品列表和社区列表均检查 `current`、`size`、`total`、`records`；当 `records` 非空时 `total` 必须大于 0。
- 翻到末页后返回第一页，确认 `records` 数量、`total` 与筛选条件一致。

## 10. favicon 与失败态

- 请求 `GET /favicon.ico`，确认 HTTP 200，`Content-Type` 为 `image/x-icon`、`image/vnd.microsoft.icon` 或等价图标类型，响应体不是 `index.html`。
- 人为使用不存在的商品/社区图片，确认页面自动显示 `/placeholder.svg`。
- 断开后端后检查首页、商品详情和社区页，确认显示空态或简短错误提示，页面不白屏。
## 11. P0 安全加固检查（私有文件、密码与 JWT）

- [x] 匿名 `GET /api/upload/avatar/{file}` 可读取公开头像；匿名 `GET /api/upload/kyc/{file}`、`/api/upload/payment-proof/{file}` 和 `/api/private-file/{id}` 返回 401/404。（2026-07-15 本地一次性环境）
- [x] KYC 所有者与管理员可经 `/api/private-file/{assetId}` 查看材料；普通陌生用户返回 403/404。（2026-07-15 本地一次性环境）
- [x] 新订单不再提供固定收款码、付款凭证上传或人工确认控件；动态二维码和中文状态通过浏览器回归测试。（2026-07-17 本地 Playwright）
- [x] 新注册用户密码以 `$2` 开头；旧 MD5 用户正确登录后升级为 BCrypt，错误密码不改变原哈希。（浏览器注册 + 后端回归测试）
- [ ] 服务器 `.env` 配置随机 `JWT_SECRET`；轮换后旧 Token 返回 401，新登录 Token 可访问受保护接口。
- [x] 发布此协议变更前备份数据库、上传目录、前端 dist 和后端 JAR；回滚必须恢复同一版本组。（2026-07-15 release `local-p1-20260715` 实演）

## 12. P1 发布组回滚检查（非生产环境）

- [x] 执行 `deploy/scripts/create-release-backup.sh <release-id>` 后，确认四件套文件和 `manifest.sha256` 存在且 `sha256sum -c` 通过。（`local-p1-20260715`）
- [x] 激活测试 release 后人为制造健康检查失败，确认同一 release ID 的回滚脚本被调用。（无效 JAR 导致健康检查超时）
- [x] 回滚后比对 frontend dist、JAR、数据库行数和 uploads 样本哈希；不得只恢复 JAR。（三项文件哈希完全一致，行数恢复为 `6/4/1/3`）
- [x] 根路径和 `GET /api/product/list?status=ON_SALE&page=1&size=1` 均恢复健康。（均为 HTTP 200）

## 13. 生产部署审批与并发门禁

- [ ] GitHub `production` Environment 已配置 Required reviewers；未审批时 self-hosted Runner 不执行复制、容器重启或数据库迁移。
- [ ] `main` 分支保护将 `Backend tests`、`Frontend quality`、`Configuration validation` 设置为必过检查。
- [ ] 在非生产 Runner 连续触发两个部署，确认第二个排队且第一个不会被取消。
- [ ] 人为制造 readiness/业务健康检查失败，确认同一 release ID 的 dist、JAR、数据库和 uploads 整组回滚，工作流最终返回失败。
- [ ] 失败诊断只包含 commit、release ID、容器状态、备份文件名和大小，不包含 `.env`、Token、数据库密码或第三方密钥。

## 13.1 四件套备份与异地恢复门禁

- [ ] `BACKUP_MIRROR_DIR` 位于 `DEPLOY_DIR` 之外，挂载层已启用受控加密传输或存储端加密；仓库、Action 日志和预检记录不包含访问凭据。
- [ ] 执行 `bash deploy/scripts/test-release-backup.sh` 成功；实际新备份目录权限不高于 `700`，全部文件权限不高于 `600`。
- [ ] 生产机和异地同一 release ID 均执行 `sha256sum -c manifest.sha256` 成功，四件套哈希逐项一致。
- [ ] 生产机保留最近 5 组；异地保留数不少于 5，且存储端生命周期已由运维确认。
- [ ] 在隔离 MySQL 和隔离 uploads 目录完成月度恢复抽检，记录耗时、哈希、操作者和结论，不覆盖生产数据、不记录敏感内容。
- [ ] 删除生产机的一组演练备份后，能从异地副本复制回隔离目录并恢复；manifest 缺失或损坏时回滚脚本必须拒绝执行。

## 14. HTTPS、CORS 与安全响应头

- [ ] `nginx -t` 对实际 HTTPS 配置返回成功；证书和私钥通过只读目录挂载，仓库和日志中没有密钥内容。
- [ ] `curl -I http://<实际域名>/` 返回 308 到同一 HTTPS 路径，证书链有效且仅启用 TLS 1.2/1.3。
- [ ] HTTPS 响应包含 HSTS、CSP、`X-Content-Type-Options`、`Referrer-Policy` 和 frame 限制。
- [ ] 配置在 `CORS_ALLOWED_ORIGINS` 中的 HTTPS Origin 预检成功，并返回准确 Origin 与 credentials；随机 Origin 返回 403 且没有通配允许头。
- [ ] `/api/product/list`、授权私有文件 Blob 和 `/api/ws/chat` 路径未改变；浏览器无 mixed-content、CORS 或 WebSocket Upgrade 错误。

## 15. 目标环境发布前预检

- [ ] 复制 `docs/releases/production-preflight-template.md`，以真实短 SHA 命名；发布负责人、独立复核人和观察窗口已填写。
- [ ] 目标 MySQL 8.0.x、`utf8mb4` 和 `flyway_schema_history` 只读检查通过，无失败或伪造记录。
- [ ] 仅检查 `.env` 必填项存在性与 `JWT_SECRET` 字节数，未把任何变量值复制到终端记录、文档或 CI 日志。
- [ ] `DB_URL`、uploads、动态支付 Provider/回调、CORS Origin 均由目标环境负责人确认；HTTP/IP 兼容模式的公网风险已明确。
- [ ] 磁盘可同时容纳当前版本、新 release、本地备份、回滚解压和 20% 余量。
- [ ] 本次四件套本地/异地 manifest 都在激活前通过；回滚命令、release ID、联系人和观察窗口已复核。
- [ ] 所有项都有命令摘要或受控截图证据；任一失败时预检结论为 `HOLD`，不批准 Environment。

## 16. Readiness、日志与告警

- [ ] 依赖正常时 `/api/actuator/health/readiness` 返回 UP，响应中无组件、连接信息、异常或密钥；未公开 env、beans、metrics 等 Actuator 端点。
- [ ] 在非生产环境停止 MySQL，确认 readiness 和 backend 容器变为不健康；恢复后重新进入 healthy。Redis 只在 `PERFORMANCE_REDIS_ENABLED=true` 时参与。
- [ ] 自动部署先检查 readiness，再检查 `/` 和商品业务接口；readiness 失败触发同一 release ID 整组回滚。
- [ ] `backend/logs` 的应用与 GC 日志按策略轮转，Docker stdout/stderr 有 10 MB × 5 上限；Nginx access log 不包含查询串 Token。
- [ ] 按 `deploy/observability.md` 在非生产环境验证 5xx、支付回调、WebSocket、磁盘和备份失败告警，并记录触发/恢复时间。
- [ ] 发布后观察一个完整业务窗口并记录请求量、错误数、P95、WebSocket/支付成功率和磁盘增长；数据不足时明确标记基线未完成。

## 17. 动态支付、订单治理与历史私有资产清理

- [ ] 支付宝/微信动态预下单返回二维码和等待付款状态；Provider 缺失或配置不完整时只返回安全提示，不生成固定二维码。
- [ ] 页面不存在付款凭证上传、人工确认或商家固定收款码控件；历史 `LEGACY_QR` 行只读显示，私有文件内容不可回读。
- [ ] 买家隐藏订单后商家仍可见；商家再隐藏后管理员仍可见。管理员不能全局删除财务订单。
- [ ] 管理员支付纠正只提交允许的状态、网关交易号和备注字段，每次修改都有修改前/后审计；金额、币种、订单号和参与方不可编辑。
- [ ] 执行 `database/legacy_private_assets_cleanup_20260717.sql` 前，设置唯一批次号并人工核对类型计数、引用计数和完整候选；不得自动连接或执行生产库。
- [ ] 将 SQL 候选导出为含 `asset_id,relative_path,sha256` 的 UTF-8 清单，先以 `-WhatIf`/`--dry-run` 验证，再移动到批次隔离目录；任一哈希或路径不匹配应立即停止。
- [ ] 七天内使用同批次 rollback SQL 和 restore 脚本完成隔离恢复演练；永久清除必须等满七天并另行人工审批，清除后不可逆。
- [ ] 买家订单、支付弹窗、商家订单、管理员订单/用户/社区及登录注册等页面的固定说明和状态均为中文，不直接显示 API 枚举。

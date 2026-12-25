# P1 后续优化验收记录（2026-07-16）

对应任务书：`post-p1-optimization-taskbook-20260715.md`

## 结论

本地实现已完成 O-01～O-09，O-10 已形成升级评估和独立 PoC 方案。当前变更可进入 Pull Request 审查，但生产发布结论仍为 **HOLD**：目标环境审批、HTTPS/证书、异地备份恢复、Docker 运行时故障注入和大版本 PoC 均需要独立人工或 CI 证据。

本轮未部署、未登录服务器、未连接生产数据库、未修改线上数据、未推送 Git。

## 工作包状态

| 编号 | 本地交付 | 状态 | 尚需外部证据 |
| --- | --- | --- | --- |
| O-01 | PR CI：后端、前端、配置与浏览器并行检查 | 已实现 | 仓库管理员配置 `main` 必过检查 |
| O-02 | 构建/部署 Job 分离、生产 Environment、串行并发、超时与安全失败摘要 | 已实现 | 配置 Required reviewers；非生产 Runner 双触发演练 |
| O-03 | 严格 CORS、HTTP/IP 兼容配置、HTTPS 示例与安全头 | 已实现 | 实际域名、证书、`nginx -t`、CORS/WS HTTPS 冒烟 |
| O-04 | 四件套最小权限备份、manifest、异地镜像、整组回滚拒绝损坏备份 | 已实现 | 配置加密的 `BACKUP_MIRROR_DIR`；隔离恢复抽检 |
| O-05 | 无敏感值的生产预检模板 | 已实现 | 按真实短 SHA 复制、填写并由独立人员签字 |
| O-06 | Playwright 协议冒烟、MySQL 8/Flyway CI 服务与跳过断言 | 已实现 | GitHub CI 中确认 Flyway skipped=0 |
| O-07 | Element UI 按需加载、图表异步分包、300 KiB/10% 体积门禁 | 已实现 | 目标环境记录首次加载瀑布和时间 |
| O-08 | readiness、受限 Actuator、日志轮转、容器健康与告警基线 | 已实现 | Docker 运行时停止 MySQL/Redis 故障注入与告警演练 |
| O-09 | 清理生产 `console.*`、公开静态收款码和过时文档路径 | 已实现 | 发布后核查私有 asset ID 全链路 |
| O-10 | Java/Spring Boot 与 Vue 兼容矩阵、工作量、顺序、回滚和 PoC 命令 | 评估完成 | Spring Boot 3 与 Vue 3 必须在独立分支完成 PoC；当前未执行 |

## 本地验证证据

| 命令/检查 | 结果 |
| --- | --- |
| `mvn test` | 128 tests，0 failures，0 errors，1 skipped；跳过项为未提供临时 MySQL 的 Flyway 集成子用例 |
| `npm ci` | 成功；完整开发依赖树报告 23 个问题，需在独立升级迭代处理 |
| `npm run test:unit` | 11/11 通过 |
| `npm run lint` | 通过，0 errors |
| `npm audit --omit=dev --audit-level=high` | 通过；生产树只剩 3 个 low，修复建议要求破坏性升级 Vue 3 |
| `npm run build` | 成功；体积门禁通过，首屏 JS gzip 167.57 KiB；保留 webpack 244 KiB 建议警告 |
| `CI=true npm run test:e2e` | Chromium 27/27 通过（9 个场景各重复 3 次） |
| `docker compose ... config --quiet` | 通过 |
| Workflow YAML 解析 | 2/2 通过 |
| `git diff --check <base>..HEAD` | 通过 |
| 公开异常信息搜索 | Controller 无 `e.getMessage()` 返回候选；全局异常响应使用固定简短文案 |
| 新增 SQL 审查 | 本任务分支未新增或修改 `database/` SQL，不存在新增无条件全表删除 |

## 本机未完成的运行时验证

- Docker Desktop Linux daemon 不可用，无法执行 Nginx 容器 `nginx -t`、Compose 真实启动、readiness 依赖故障注入和 MySQL 8 Flyway 集成。
- 本机没有 Bash 运行时，`deploy/scripts/test-release-backup.sh` 未执行；该脚本由 Linux CI 的 Configuration validation Job 执行。
- 未使用真实域名、证书、AI API Key、支付密钥或生产回调地址。
- 未执行生产/服务器预检，未创建实际备份，未执行回滚。

## 发布前必须关闭

1. GitHub 分支保护和 `production` Environment Required reviewers 生效。
2. CI 四个 Job 全绿，Flyway MySQL 测试明确为 0 skipped。
3. 实际 HTTPS 配置通过 `nginx -t`，证书链、CORS、Blob 与 `/api/ws/chat` 浏览器冒烟通过。
4. `BACKUP_MIRROR_DIR` 位于受控异地加密存储；本地/异地 manifest 和隔离恢复演练通过。
5. 完成并签署 `production-preflight-<short-sha>.md`；任一项失败保持 HOLD。
6. 按 `deploy/smoke-test.md` 完成私有文件、支付、订单、上传回读、WebSocket、分页、审核降级和 favicon 检查。

## 回滚约束

前后端已使用私有 asset ID 协议，回滚必须按同一 release ID 同步恢复 frontend dist、backend JAR、数据库和 uploads；不得只恢复 JAR，不得手工伪造 `flyway_schema_history`。

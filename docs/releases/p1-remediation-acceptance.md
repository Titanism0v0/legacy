# P1 整改验收记录（本地，2026-07-13）

## 已完成

- P0 安全修复已固化在独立提交中；前端 lint 已进入 CI，生产依赖审计无 high/critical。
- 发布脚本已具备同一 release ID 的 dist、JAR、数据库和 uploads 四件套备份/回滚设计。
- 数据库结构改由 Flyway 1–4 号迁移管理；应用启动不再包含 `DatabaseInitializer` 的运行时 DDL。
- Compose 不再挂载历史 `schema.sql` 到 MySQL 初始化目录；重建脚本通过 Flyway Maven 入口迁移并检查 `flyway_schema_history`、`upload_asset` 与关键索引。

## 本地验证证据

| 验证项 | 结果 |
| --- | --- |
| `mvn test` | 123 tests，0 failures，0 errors，1 skipped（仅在未提供临时 MySQL URL 时跳过 Flyway 集成路径） |
| `FLYWAY_IT_JDBC_URL=... mvn -Dtest=FlywayMigrationTest test` | 2 tests，0 failures，0 errors；覆盖空库、无历史旧库、重复迁移和故意损坏迁移 |
| 临时 MySQL 应用启动 | 后端启动成功；`flyway_schema_history` 为 V1–V4，且 `upload_asset` 存在 |
| Flyway Maven 插件 | 在独立临时库中创建 V1–V4 与核心表成功 |
| `npm ci --silent` | 成功 |
| `npm run test:unit` | 2/2 通过 |
| `npm run lint` | 成功，无 lint error |
| `npm run build` | 成功；保留既有 Browserslist 数据过期提示 |
| `npm audit --omit=dev --json` | 3 low，0 moderate，0 high，0 critical |
| `docker compose -f deploy/docker-compose.yml --env-file deploy/.env.example config --quiet` | 成功 |
| `git diff --check` | 成功 |

## 迁移边界

- V1 只用于空库的核心基线；不含表删除、固定管理员或私有资产表。
- 已存在且无 Flyway 历史的数据库会 baseline 到 V1，再执行 V2–V4。
- V3 对历史缺失字段采用信息架构检查后再执行 DDL；若遇到不可兼容的唯一索引/历史脏数据，迁移失败会阻止应用启动，需先备份并人工处理，而不是忽略错误。
- 所有本轮数据库操作均在本地临时 Docker MySQL 中完成；未连接生产数据库。

## 尚未满足的发布门禁

- 尚未在非生产部署目录完成“故意健康检查失败后四件套回滚”的实演。
- 尚未完成真实浏览器的私有文件 JPEG/PNG 回读、删除账号旧 Token、支付凭证、推荐/社区身份和 ECharts 页面冒烟。
- MySQL 8.4 的临时验证通过，但当前 Flyway 8.5.13 只声明测试到 MySQL 8.0；正式环境应使用受支持的 MySQL 8.0，或在升级 Flyway 后重新演练。

## 结论

P1 的代码、迁移与自动化校验已完成到本地可审查状态；发布结论仍为 **hold**，待完成非生产整组回滚与真实浏览器冒烟后再批准上线。

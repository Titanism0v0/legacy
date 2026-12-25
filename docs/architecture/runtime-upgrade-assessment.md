# Java / Spring Boot 与 Vue 运行时升级评估

更新日期：2026-07-16

适用基线：`purchase-system` 1.4.0、Spring Boot 2.7.14、Java 8 编译目标、Vue 2.6.14
状态：**评估完成；大版本 PoC 尚未实施，禁止并入当前发布变更**

## 1. 决策摘要

建议按以下顺序拆成独立分支和独立 Pull Request：

1. 先将 Spring Boot 2.7 更新到其最终维护版本，并保持业务行为不变。
2. 在 Spring Boot 2.7 上把编译与运行基线切到 Java 17，完成全量测试、MySQL/Flyway 与浏览器冒烟。
3. 单独迁移 Spring Boot 3、Jakarta API 和 Boot 3 专用数据库 starter。
4. 前端另开分支迁移 Vue 3 + Vite + Element Plus；不与后端升级互相阻塞。

当前项目已能在 Temurin 17.0.18 上以 Java 8 target 编译和测试，这只证明“Java 17 运行 Maven”可行，**不等于**已经完成 Java 17 编译基线或 Spring Boot 3 PoC。

Spring Boot 官方要求 Boot 3 使用 Java 17，并将 Java EE API 迁移到 Jakarta；官方也建议先升到最新 2.7.x，再进入 3.x：[Spring Boot 3 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide)。Vue 官方建议 Vue 3 项目使用 Vite，Router 4，并优先采用 Pinia；Vue CLI 已处于维护状态：[Vue 3 framework recommendations](https://v3-migration.vuejs.org/recommendations.html)。

## 2. 本地代码盘点

### 后端

- `pom.xml` 当前编译 source/target 均为 1.8，Spring Boot 为 2.7.14。
- 28 个源码或测试文件导入 `javax.servlet`、`javax.validation` 或 `javax.annotation`，Spring Boot 3 时必须迁移到 `jakarta.*`；`javax.crypto` 属于 JDK API，不应机械替换。
- 请求身份依赖自定义 `HandlerInterceptor` 和 `HttpServletRequest` attribute；登录、公开接口可选身份、WebSocket 握手都属于迁移高风险回归面。
- Flyway 同时由 Spring Boot 依赖管理和显式 8.5.13 Maven 插件控制，升级时必须统一版本并用 MySQL 8 真库测试，不能只跑 mock。

### 前端

- 35 个 Vue 单文件组件中有 689 次 Element UI 标签使用、20 次 `.sync`、57 次 `slot-scope`；UI 库迁移不是简单修改包名。
- Vue 2 全局入口、Vue Router 3、Vuex 3、Element UI 2 和 `vue-template-compiler` 都需要同步迁移。
- ECharts、Chart.js、Axios 和 Playwright 不依赖 Vue 运行时，可原则上保留，但需要重新验证封装、图表生命周期和 Blob 响应。
- 当前 O-07 的 `babel-plugin-component` 只服务 Element UI 2；切换 Element Plus/Vite 后应删除，不能将两套按需方案叠加。

## 3. 后端直接依赖兼容矩阵

| 当前依赖 | 当前版本 | Java 17 / Boot 3 判断 | PoC 动作或替代方案 |
| --- | --- | --- | --- |
| Spring Boot web/websocket/validation/actuator/data-redis/test | 2.7.14 管理 | Boot 3 要求 Java 17、Spring 6、Jakarta Servlet/Validation/WebSocket | 先到最终 2.7.x，再升选定的 Boot 3 维护线；替换 28 个文件的 Jakarta imports |
| `spring-security-crypto` | Boot 管理 | 仅使用密码散列，迁移面小；仍会随 Boot 3 进入 Security 6 | 回归密码校验；确认没有意外启用完整 filter chain |
| MyBatis-Plus starter | 3.5.3.1 | 当前 artifact 是 Boot 2 starter | 升级兼容版本并改为 `mybatis-plus-spring-boot3-starter`；官方提供 Boot 3 专用 artifact：[安装说明](https://baomidou.com/en/getting-started/install/) |
| MySQL Connector/J | 8.0.33，旧坐标 | 驱动可在 Java 17 使用，但 artifact 坐标已变化 | 改为 `com.mysql:mysql-connector-j`，由 Boot BOM 管理优先；官方坐标见 [Connector/J Maven 文档](https://dev.mysql.com/doc/connector-j/en/connector-j-installing-maven.html) |
| Druid starter | 1.2.18 | 当前 artifact 仅面向 Boot 2 | 改用 `druid-spring-boot-3-starter` 并核对全部 datasource 属性；官方说明区分 [Boot 2/3 starter](https://github.com/alibaba/druid/tree/master/druid-spring-boot-starter) |
| Flyway core/mysql + Maven plugin | Boot 管理 / 8.5.13 | Boot 3 会带来 Flyway 主版本变化；历史 migration 不能改写 | 统一应用与 Maven 插件版本；在临时 MySQL 8 执行 migrate、validate、重复启动 |
| JJWT api/impl/jackson | 0.11.5 | 不依赖 Servlet 命名空间；Java 17 可测试，版本仍需安全评审 | 保持 Token 兼容样本，验证签发、过期、删除/禁用用户撤销和 WebSocket 握手 |
| Hutool | 5.8.20 | 本项目主要使用通用工具；潜在风险来自反射与传递依赖 | 用 dependency tree 检查传递依赖，跑上传/支付相关测试 |
| Lombok | 1.18.32 | 支持当前 JDK 17 编译环境 | 保持 annotation processor 显式配置，Java 17 编译 PoC 验证 |
| ZXing core/javase | 3.5.1 | 与 Jakarta 无直接耦合 | 保留并执行二维码生成单测；不要恢复公开静态收款码 |
| Alipay Java SDK | 4.40.705.ALL | 支付协议高风险；需检查传递依赖、HTTP/TLS 与签名行为 | 不在通用依赖升级中顺带更新；使用沙箱密钥/固定签名样本单独验收，禁止调用生产支付接口 |

## 4. 前端直接依赖兼容矩阵

| 当前依赖 | 当前版本 | Vue 3 判断 | PoC 动作或替代方案 |
| --- | --- | --- | --- |
| Vue | 2.6.14 | 主版本不兼容 | 迁移到 Vue 3，入口改为 `createApp`；先保持 Options API，避免同时重写 Composition API |
| Element UI | 2.15.13 | Vue 2 专用 | 替换为 Element Plus；逐组件处理属性、事件、图标、样式覆盖和服务 API，参考 [官方迁移说明](https://element-plus.org/zh-CN/guide/migration) |
| Vue Router | 3.5.1 | Vue 3 使用 Router 4 | 改为 `createRouter`/history API，复核导航守卫返回语义；参考 [Router 迁移指南](https://router.vuejs.org/guide/migration/) |
| Vuex | 3.6.2 | Vue 3 可用 Vuex 4 | 第一阶段用 Vuex 4 降低改动；稳定后再单独迁 Pinia。Vuex 4 大部分 API 保持，但安装方式变化：[Vuex 迁移指南](https://vuex.vuejs.org/guide/migrating-to-4-0-from-3-x) |
| vue-cropper | 0.5.8 | 当前包面向 Vue 2 | 替换为作者推荐的 Vue 3 仓库 `cropper-next-vue`，重新验证 PNG/JPEG 文件名、MIME、裁剪后签名和水印边界：[项目说明](https://github.com/xyxiao001/vue-cropper) |
| Axios | 1.18.1 | 与 Vue 解耦 | 保留实例封装，重点回归 Blob 旁路、401、超时和安全错误消息 |
| ECharts / Chart.js | 6.1.0 / 4.5.1 | 与 Vue 解耦 | 保留异步路由分包；重写组件销毁钩子后验证 canvas 生命周期和体积预算 |
| Vue CLI / Babel / webpack | CLI 5 | Vue CLI 维护模式 | 新 PoC 使用 Vite；迁移环境变量、代理、splitChunks 等价策略和包体积脚本，不在旧 CLI 上继续叠加 starter |
| ESLint / Vue plugin | 8.57.1 / 9.33.0 | 需要 Vue 3 parser 规则复核 | 在独立 PR 更新配置并维持 `no-console` 生产门禁 |
| Playwright | 1.61.1 | 与框架解耦 | 复用协议与页面用例，作为 Vue 3 迁移的行为合同 |

## 5. 最小 PoC 设计与可重复命令

### PoC A：Java 17 + Spring Boot 3

建议分支：`codex/poc-spring-boot-3`。只允许修改 `pom.xml`、Jakarta imports、必要配置和测试，不混入业务功能或新数据库结构。

```powershell
git worktree add .worktrees/poc-spring-boot-3 -b codex/poc-spring-boot-3 codex/post-p1-optimization
Set-Location .worktrees/poc-spring-boot-3
java -version
mvn.cmd -DskipTests dependency:tree
mvn.cmd test
docker compose -f deploy\docker-compose.yml --env-file deploy\.env.example up -d mysql redis
$env:FLYWAY_IT_JDBC_URL='jdbc:mysql://127.0.0.1:3306/overseas_purchase_flyway_test?...'
mvn.cmd -Dtest=FlywayMigrationTest test
```

最低行为验收：应用 readiness 为 `UP`；匿名商品列表成功；登录后公开接口仍注入可选身份；删除/禁用用户 Token 在私有接口返回 401；WebSocket `/api/ws/chat` 握手；同一空库 migration 成功且第二次启动无新增变更。

### PoC B：Vue 3 + Vite

建议分支：`codex/poc-vue3-vite`。保持后端 API、asset ID 与路由 URL 不变，只迁移首页、登录和商品列表所需的最小组件集合。

```powershell
git worktree add .worktrees/poc-vue3-vite -b codex/poc-vue3-vite codex/post-p1-optimization
npm.cmd --prefix .worktrees\poc-vue3-vite\frontend ci
npm.cmd --prefix .worktrees\poc-vue3-vite\frontend run test:unit
npm.cmd --prefix .worktrees\poc-vue3-vite\frontend run lint
npm.cmd --prefix .worktrees\poc-vue3-vite\frontend run build
npm.cmd --prefix .worktrees\poc-vue3-vite\frontend run test:e2e
```

最低行为验收：首页、登录、商品列表/详情通过；Blob 私有文件回读不被 JSON 拦截器拒绝；PNG/JPEG 文件名不被改写；首屏不加载图表库；当前 Playwright 合同全部通过。

### 本轮 PoC 结果

| 项目 | 结果 | 解释 |
| --- | --- | --- |
| Java 17 运行现有 Spring Boot 2.7 测试 | 可执行 | 当前环境为 Temurin 17.0.18；完整结果以本分支最终验证记录为准 |
| Spring Boot 3 + Jakarta PoC | 未执行 | 必须使用独立分支；当前发布优化分支未改 `pom.xml` 主版本，也未伪造结果 |
| Vue 3 + Vite PoC | 未执行 | 必须使用独立分支；当前发布优化分支未改 API/组件主版本，也未伪造结果 |
| MySQL 8 migration PoC | 当前本机未执行 | Docker daemon 当前不可用；CI 已配置真实 MySQL 服务，需由独立 PoC CI 产出证据 |

因此 O-10 的“评估报告”交付完成，但“大版本 PoC 通过”门禁仍为待办，不能据此批准大版本升级。

## 6. 工作量、风险和回滚

| 阶段 | 估算 | 主要风险 | 回滚 |
| --- | ---: | --- | --- |
| 最终 Boot 2.7.x + Java 17 编译基线 | 1–2 人日 | 反射、TLS、JJWT/支付 SDK、CI JDK 切换 | 关闭独立 PR，恢复 JDK 8 CI/JAR |
| Spring Boot 3 + Jakarta + 数据层 | 5–8 人日 | 28 个 Jakarta 文件、starter 坐标、Flyway、WebSocket/鉴权 | 不修改历史 migration；按整组 JAR/数据库/uploads/dist 原则回滚 |
| Vue 3 + Vite + Element Plus | 8–13 人日 | 689 个 UI 标签调用、`.sync`/slot、CSS、上传裁剪、图表生命周期 | 保持 API 协议不变；回滚整个 frontend dist 和前端分支 |
| 稳定化与跨浏览器验收 | 2–4 人日 | UI 细节、体积增长、缓存、低概率支付/上传回归 | 保留 Vue 2 dist 作为上一 release 的同组备份 |

禁止事项：升级 PR 不修改生产数据，不改写历史 Flyway SQL，不携带真实密钥，不顺便重构支付、订单或上传协议，不只回滚 JAR。

## 7. 技术负责人待决策

- 选定 Spring Boot 3 维护线和支持周期，再锁定 BOM；不要直接追逐最新大版本。
- 明确 Java 17 是否先独立发布；本报告建议“先 Java 17、后 Boot 3”。
- 决定 Vue 3 第一阶段保留 Vuex 4 还是直接迁 Pinia；本报告建议先 Vuex 4 降风险。
- 为两个 PoC 分别指定负责人、完成日期和独立 PR；在结果产生前，当前稳定发布不得依赖任何未验证的大版本能力。

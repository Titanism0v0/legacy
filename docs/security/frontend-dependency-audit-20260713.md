# 前端依赖安全审计记录

日期：2026-07-13
包管理器：npm（唯一锁文件：`frontend/package-lock.json`）

## 审计范围与结论

| 命令 | 结果 | 处置结论 |
| --- | --- | --- |
| `npm audit --omit=dev` | 3 low、0 moderate、0 high、0 critical | 生产依赖满足 P1 门槛：high/critical 为 0。 |
| `npm audit` | 3 low、12 moderate、5 high | high 均位于 Vue CLI/ESLint 开发与构建链路，不能通过无约束升级安全修复。 |

`npm audit` 在发现任何问题时以非零退出是 npm 的正常行为；上表的严重性统计来自 JSON 审计输出。

## 已修复：ECharts XSS 风险

`echarts` 是直接生产依赖，旧版本受 XSS 公告影响。已升级：

```text
5.5.x -> 6.1.0
```

升级后 `npm audit --omit=dev` 不再报告 ECharts 风险。已执行前端单测、lint 和生产构建。源码搜索未发现 ECharts 或 Chart.js 导入，因此本仓库当前不存在可用于本次验证的 ECharts 页面；不要在验收报告中虚构图表冒烟结果。

## 生产依赖剩余 low 风险

| 依赖 | 风险 | 处置 | 责任人 | 目标版本 |
| --- | --- | --- | --- | --- |
| `vue@2.7.16` | `parseHTML` 正则 ReDoS（low） | `requires Vue 3 migration`；不使用 `audit fix --force` 进行破坏性主版本升级。 | 前端维护人 | Vue 3.5+ |
| `element-ui@2.15.13` | 受 Vue 2 风险影响（low） | `requires Vue 3 migration`；随 Vue 3 切换到兼容组件库。 | 前端维护人 | Vue 3 组件库 |
| `vuex@3.6.2` | 受 Vue 2 风险影响（low） | `requires Vue 3 migration`；迁移到 Vuex 4 或 Pinia 时一并处置。 | 前端维护人 | Vuex 4/Pinia |

这些风险没有安全的 Vue 2 小版本修复。当前接受条件是：生产 high/critical 为 0，并将 Vue 3 迁移作为后续版本工作，而非伪装为已修复。

## 仅开发/构建链路风险

| 链路 | 代表依赖 | 严重性 | 处置 |
| --- | --- | --- | --- |
| Vue CLI 5 构建 | `serialize-javascript`、`copy-webpack-plugin`、`css-minimizer-webpack-plugin` | high/moderate | `dev-only accepted`：只在受控 CI/本地构建环境运行，不处理不可信构建配置或来源。迁移到 Vue 3 + Vite 后移除。 |
| Vue CLI dev server | `webpack-dev-server`、`sockjs`、`uuid` | moderate | `dev-only accepted`：开发服务器不得暴露到公网；生产使用构建后的静态资源。 |
| ESLint 插件旧 hook 链 | `@vue/cli-plugin-eslint`、`yorkie`、`execa`、`cross-spawn` | high | `dev-only accepted`：为恢复 CI lint 门禁引入，运行于受控构建环境；与 Vue CLI 5 一起在 Vue 3/Vite 迁移时移除。 |
| Vue 2 编译器 | `vue-template-compiler`、`vue-loader`、`@vue/component-compiler-utils` | moderate | `requires Vue 3 migration`：版本必须与 Vue 2 匹配，不能单独升级到 Vue 3 编译器。 |

`npm explain serialize-javascript` 和 `npm explain webpack-dev-server` 已确认它们均由 `@vue/cli-service@5` 的构建/开发链路引入，而非部署到浏览器的生产运行时代码。

## 锁文件策略

删除 `frontend/yarn.lock`，项目只保留 npm 的 `package-lock.json`。CI 使用 `npm ci`，避免 npm 与 Yarn 对同一依赖树产生不可重复的解析结果。

## 禁止操作

以下命令在本次治理中明确不执行：

```bash
npm audit fix --force
```

原因是它会建议将 Vue CLI、Vue、组件库等升级到不兼容主版本，可能以“消除告警”为代价破坏 Vue 2 应用构建或运行。

## 复验命令

```powershell
Set-Location frontend
npm ci
npm audit --omit=dev
npm run test:unit
npm run lint
npm run build
```

浏览器冒烟应检查当前实际使用的页面、控制台和网络请求；在源码引入 ECharts 之前，不应声明已完成 ECharts 图表验证。

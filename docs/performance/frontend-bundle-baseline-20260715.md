# 前端包体积基线与预算（2026-07-15）

## 结论

Element UI 已改为按需注册，ECharts 与 Chart.js 被固定拆入各自的异步 chunk。普通用户首屏不引用两个图表包。生产构建会在 `npm run build` 末尾自动执行体积门禁，CI 构建失败即阻断。

首屏 JavaScript gzip 总量从 **271.78 KiB** 降至 **167.57 KiB**，减少 **104.21 KiB（38.34%）**。首屏 JS 请求数由 2 个变为 3 个，以换取框架、Element UI 和应用代码的稳定缓存边界。

## 测量方法

- 命令：`npm run build`。
- gzip：Node.js `zlib.gzipSync(..., { level: 9 })`，结果由 `frontend/scripts/check-bundle-budget.mjs` 计算。
- 首屏资源：以构建产物 `dist/index.html` 中直接引用的脚本为准；路由懒加载文件归为异步 chunk。
- 优化前数据来自本分支 O-07 修改前、相同 Node/npm 环境的生产构建；优化后数据来自按需加载修改后的生产构建。
- 本表只比较可复现的构建产物。未将本机瞬时加载时间写成结论，因为本地磁盘、缓存和网络节流条件不等价；发布前应按 `deploy/smoke-test.md` 在目标浏览器记录请求瀑布和 Web Vitals。

## 优化前后对比

| 资源 | 优化前 raw / gzip | 优化后 raw / gzip | 说明 |
| --- | ---: | ---: | --- |
| 首屏 vendor 合计 | 952.48 / 264.24 KiB | 605.79 / 159.29 KiB | 优化后由 `element-ui` 394.29 / 84.99 与 `vendors` 211.50 / 74.30 组成 |
| 首屏 app | 20.81 / 7.54 KiB | 22.25 / 8.28 KiB | 增长 9.81%，在 10% 基线允许范围内 |
| 首屏 JS 总计 | 973.29 / 271.78 KiB | 628.04 / 167.57 KiB | gzip 减少 38.34% |
| ECharts 异步包 | 537.13 / 180.93 KiB | 552.68 / 190.63 KiB | gzip 增长 5.36%，仅管理工作台路由加载 |
| Chart.js 异步包 | 190.41 / 65.12 KiB | 169.10 / 57.04 KiB | 仅商家总览路由加载 |
| Element UI 首屏样式 | 206.20 / 33.51 KiB | 156.11 / 24.69 KiB | 只构建已注册组件的 theme-chalk 样式 |

> 表中 raw/gzip 均为 KiB。构建工具显示值与门禁值可能有小于 0.4 KiB 的 gzip 实现差异，门禁基线以脚本输出为准。

## 自动预算

预算保存在 `frontend/bundle-budget.json`：

- 单个首屏 JS gzip 不超过 300 KiB；首屏 JS gzip 总量不超过 300 KiB。
- 单个异步 JS gzip 不超过 200 KiB。
- 首屏总量以及 `app`、`element-ui`、`vendors`、`echarts`、`chartjs` 稳定分组不得比本基线无说明增长超过 10%。
- 文件名哈希不参与匹配；门禁按稳定 chunk 前缀比较。
- 新的未知 chunk 仍受 200 KiB 硬上限约束。如有经过评审的合理增长，应在同一变更中更新本说明和基线值，不能只放宽上限。

单元测试验证硬上限和 10% 增长阈值；`npm run build` 自动运行 `npm run check:bundle`，因此 Pull Request 的 Frontend quality 检查会执行该门禁。

## 回归范围

- Element UI：组件通过 `frontend/src/main.js` 显式注册；消息服务使用其稳定的直接导入路径。
- Babel：Vue CLI 5.0.9 的按需转换依赖固定在 Babel core 7.24.9 / preset-env 7.24.8；避免宽松版本范围解析到与旧 Vue preset 不兼容的新版本。
- 路由：Vue Router 页面继续使用动态导入。
- 图表：`echarts` 与 `chartjs` cache group 均设置为 `chunks: 'async'`，`dist/index.html` 不直接引用它们。
- 浏览器自动化覆盖首页、登录、商品详情、管理工作台和商家总览；同时捕获控制台错误与失败请求。

## 后续观察

- ECharts gzip 仍接近 200 KiB 上限。新增图表类型前应先确认是否能复用现有注册组件。
- Browserslist 数据在构建时提示过期，但本次不做无边界依赖升级；应在独立依赖维护变更中更新并重新跑浏览器测试。
- 目标环境首次加载时间、HTTP 缓存命中率和压缩策略需在部署后只读冒烟中确认。

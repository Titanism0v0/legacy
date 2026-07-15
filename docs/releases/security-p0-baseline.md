# Security P0 Baseline

日期：2026-07-13

分支：`codex/p1-remediation`
范围：私有上传资产、KYC/付款凭证授权、BCrypt 兼容迁移、JWT 启动门禁，以及对应前端、CI 和部署说明。

## 基线验证

在本地工作区执行：

```powershell
mvn test
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run test:unit
npm.cmd --prefix frontend run build
docker compose -f deploy\docker-compose.yml --env-file deploy\.env.example config --quiet
git diff --check
```

结果：

| 项目 | 结果 |
| --- | --- |
| 后端测试 | 121 tests，0 failures，0 errors，0 skipped |
| 前端单测 | 2/2 通过 |
| 前端生产构建 | 通过；保留既有包体积警告 |
| Compose 配置 | 通过 |
| 差异格式检查 | 通过 |

## 依赖审计摘要

`npm ci` 的当前审计摘要为 17 项：1 high、13 moderate、3 low。该基线不将审计告警误记为已修复；P1-03 将区分生产依赖、开发依赖和需要 Vue 3 迁移的上游链路。

## 尚未完成的上线门禁

尚未在非生产数据库执行真实浏览器授权冒烟。上线前仍需验证：

- JPEG/PNG 私有上传与刷新后的 Blob 回读；
- 匿名 401、无权限用户 403、删除/禁用用户旧 Token 401；
- 付款凭证提交与管理员查看；
- 登录用户的商品推荐和社区作者身份行为。

## 回滚约束

私有资产协议已由公开 URL 切换为 `assetId`。任何回滚必须将下列内容作为同一 release 组恢复：

```text
frontend dist
backend JAR
database
uploads
```

不得只回滚 JAR 或只回滚前端，否则可能造成前后端协议和私有资产数据不一致。

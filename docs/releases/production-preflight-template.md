# 生产发布预检记录模板

> 本文档是只读预检模板，不是部署脚本。发布负责人应复制本文件，以实际短 SHA 命名为 `production-preflight-<short-sha>.md`，填写证据后交叉复核。命令只输出状态、长度、版本、计数或哈希结果；不得粘贴 `.env`、Token、密码、私钥、SQL dump 或上传文件内容。

## 1. 发布信息

| 项目 | 实际值 |
| --- | --- |
| Commit 完整 SHA | 待发布时填写 |
| Release ID（12 位短 SHA） | 待发布时填写 |
| 预检时间（含时区） | 待发布时填写 |
| 目标环境 | 待发布时填写；必须明确为 production |
| 发布负责人 | 待发布时填写 |
| 复核人 / Environment 审批人 | 待发布时填写，且不得与发布负责人相同 |
| 观察窗口 | 待发布时填写起止时间 |
| 值班/回滚联系人 | 待发布时填写内部联系方式，不提交公开仓库 |

## 2. GitHub 发布门禁

- [ ] PR 已脱离 Draft，审查意见均已处理。
- [ ] `Backend tests`、`Frontend quality`、`Configuration validation` 全部通过。
- [ ] `main` 分支保护禁止绕过必过检查。
- [ ] `production` Environment 已配置 Required reviewers；部署 Job 仍处于待审批或批准后的排队状态。
- [ ] 当前没有其他生产部署修改同一 `DEPLOY_DIR`。

证据链接或截图位置（不得包含密钥）：待发布时填写。

## 3. 目标主机与磁盘（只读）

在目标主机已授权的只读会话中执行，并只记录摘要：

```bash
uname -sr
docker version --format '{{.Server.Version}}'
docker compose version
df -h "$DEPLOY_DIR"
du -sh "$DEPLOY_DIR/frontend" "$DEPLOY_DIR/backend" "$DEPLOY_DIR/backups" "$DEPLOY_DIR/releases"
```

- [ ] Docker/Compose 版本符合当前运维基线。
- [ ] 可用空间至少能同时容纳当前版本、一个新 release、一组本地备份、回滚解压空间及 20% 余量。
- [ ] `DEPLOY_DIR` 是预期生产目录，没有指向测试或个人目录。

命令摘要与容量计算：待发布时填写。

## 4. 环境变量存在性与安全性（不输出值）

以下命令只输出变量是否存在和 JWT 字节数，不会打印变量值：

```bash
set -a
. "$DEPLOY_DIR/.env"
set +a
for key in DB_URL DB_USERNAME DB_PASSWORD JWT_SECRET FILE_UPLOAD_PATH PAYMENT_PROVIDER; do
  if [ -n "${!key:-}" ]; then printf '%s=present\n' "$key"; else printf '%s=missing\n' "$key"; fi
done
printf 'JWT_SECRET_BYTES=%s\n' "$(printf '%s' "$JWT_SECRET" | wc -c)"
unset DB_URL DB_USERNAME DB_PASSWORD JWT_SECRET
```

- [ ] `JWT_SECRET` 至少 64 UTF-8 字节、随机生成、无首尾空白且不是仓库示例占位符。
- [ ] `DB_URL`、`DB_USERNAME`、`FILE_UPLOAD_PATH` 指向已批准的目标环境。
- [ ] `PAYMENT_PROVIDER` 是已批准的动态网关，应用 ID、签名密钥与实际 HTTPS 回调地址已在受控环境中复核；变量缺失时不会回退到固定二维码。
- [ ] `CORS_ALLOWED_ORIGINS` 只含实际 HTTPS Origin（保留 HTTP/IP 模式时须有书面风险接受），不含 `*`、路径或查询参数。
- [ ] AI Key、数据库密码、支付密钥和证书只存在于受控密钥/宿主机配置中，未进入 Git、Artifact 或日志。

检查结论：待发布时填写通过/失败及不敏感原因。

## 5. MySQL 与 Flyway（只读）

通过受控 MySQL 客户端连接目标实例；命令不得包含命令行明文密码：

```sql
SELECT VERSION() AS mysql_version;
SELECT @@character_set_server AS server_charset, @@collation_server AS server_collation;
SELECT DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME
FROM information_schema.SCHEMATA
WHERE SCHEMA_NAME = DATABASE();
SELECT installed_rank, version, description, type, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

- [ ] MySQL 为受支持的 8.0.x，目标库字符集为 `utf8mb4`。
- [ ] `flyway_schema_history` 无失败记录，当前最高版本与待发布迁移的起点一致。
- [ ] 未手工改写 `flyway_schema_history`，未在预检中执行 DDL/DML。
- [ ] 待发布迁移已在 CI 临时 MySQL 8 的空库与重复执行场景验证。

只读结果摘要（版本号、字符集、迁移版本/成功状态，不粘贴连接信息）：待发布时填写。

## 6. 四件套备份与异地副本

审批部署前先确定本次 `RELEASE_ID`。备份动作由受保护部署工作流在版本激活前执行；预检只确认配置和最近一次演练证据。工作流创建本次备份后，必须在继续激活前通过：

```bash
test -n "$BACKUP_MIRROR_DIR"
test "$BACKUP_MIRROR_DIR" != "$DEPLOY_DIR"
(cd "$DEPLOY_DIR/backups/$RELEASE_ID" && sha256sum -c manifest.sha256)
(cd "$BACKUP_MIRROR_DIR/$RELEASE_ID" && sha256sum -c manifest.sha256)
find "$DEPLOY_DIR/backups/$RELEASE_ID" -maxdepth 1 -printf '%m %f\n'
```

- [ ] `BACKUP_MIRROR_DIR` 位于 `DEPLOY_DIR` 之外，挂载层具备受控加密传输或存储端加密。
- [ ] 本地与异地四件套 manifest 全部通过且逐项相同。
- [ ] 备份目录权限不高于 `700`，文件权限不高于 `600`。
- [ ] 生产保留 5 组，异地保留不少于 5 组。
- [ ] 最近一次隔离恢复抽检日期、release ID、耗时和结论已记录，未覆盖生产数据。

演练/工作流证据位置：待发布时填写。

## 7. HTTPS、代理与配置语法

```bash
docker compose -f "$DEPLOY_DIR/docker-compose.yml" --env-file "$DEPLOY_DIR/.env" config --quiet
docker compose -f "$DEPLOY_DIR/docker-compose.yml" --env-file "$DEPLOY_DIR/.env" run --rm --no-deps nginx nginx -t
```

- [ ] 公网发布使用有效证书与实际域名；证书目录只读挂载且私钥不在仓库。
- [ ] 当前若保留 HTTP/IP 兼容模式，已明确不得用于公网传输 JWT、KYC 或支付信息。
- [ ] `/api/` 不剥离后端 `context-path=/api`。
- [ ] `/api/ws/chat` 仍经过 `/api/ws/` Upgrade 代理。
- [ ] HTTPS 配置含 HSTS、CSP、MIME 嗅探、frame 和 Referrer 安全头。

语法检查摘要：待发布时填写。

## 8. 回滚准备

```bash
DEPLOY_DIR="$DEPLOY_DIR" bash deploy/scripts/rollback-release.sh "$RELEASE_ID" --yes
```

上面仅用于记录精确命令，预检阶段不得执行；真正执行前必须再次核对 `DEPLOY_DIR`、`RELEASE_ID` 与 manifest。

- [ ] 回滚对象是同一 release ID 的 dist、JAR、数据库和 uploads，不允许只恢复 JAR。
- [ ] 回滚脚本、备份 manifest、当前 release ID 均可用。
- [ ] 已记录触发条件、决策人、操作者和观察窗口。
- [ ] Flyway 失败时不手工伪造 history 成功状态。

回滚负责人和触发条件：待发布时填写。

## 9. 签字结论

任一必选项失败时，结论必须为 `HOLD`，不得审批生产 Environment。

| 角色 | 结论（GO/HOLD） | 时间 | 备注 |
| --- | --- | --- | --- |
| 发布负责人 | 待填写 | 待填写 | 待填写 |
| 技术复核人 | 待填写 | 待填写 | 待填写 |
| 运维/Environment 审批人 | 待填写 | 待填写 | 待填写 |

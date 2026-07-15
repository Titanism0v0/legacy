#!/usr/bin/env bash
set -Eeuo pipefail

usage() {
  echo "Usage: DEPLOY_DIR=/absolute/deploy/path $0 <release-id>" >&2
  exit 64
}

release_id="${1:-}"
[[ -n "$release_id" ]] || usage
[[ "$release_id" =~ ^[A-Za-z0-9._-]+$ ]] || {
  echo "Release ID contains unsupported characters" >&2
  exit 64
}

deploy_dir="${DEPLOY_DIR:-}"
[[ "$deploy_dir" = /* ]] || {
  echo "DEPLOY_DIR must be an absolute path" >&2
  exit 64
}

env_file="${ENV_FILE:-$deploy_dir/.env}"
frontend_dir="$deploy_dir/frontend/dist"
backend_dir="$deploy_dir/backend"
backend_jar="$backend_dir/app.jar"
uploads_dir="$backend_dir/uploads"
backup_root="$deploy_dir/backups/$release_id"
mysql_container="${MYSQL_CONTAINER:-overseas-mysql}"
db_name="${DB_NAME:-overseas_purchase}"

read_env_value() {
  local key="$1"
  awk -F= -v key="$key" '$1 == key { sub(/^[^=]*=/, ""); value = $0 } END { print value }' "$env_file"
}

[[ -f "$env_file" ]] || { echo "Missing environment file: $env_file" >&2; exit 1; }
[[ -d "$frontend_dir" ]] || { echo "Missing frontend dist: $frontend_dir" >&2; exit 1; }
[[ -f "$backend_jar" ]] || { echo "Missing backend JAR: $backend_jar" >&2; exit 1; }
[[ -d "$uploads_dir" ]] || { echo "Missing uploads directory: $uploads_dir" >&2; exit 1; }
[[ ! -e "$backup_root" ]] || { echo "Backup already exists: $backup_root" >&2; exit 1; }
[[ "$(docker inspect -f '{{.State.Running}}' "$mysql_container" 2>/dev/null || true)" == "true" ]] || {
  echo "MySQL container is not running: $mysql_container" >&2
  exit 1
}

mysql_password="${MYSQL_DOCKER_PASSWORD:-$(read_env_value MYSQL_ROOT_PASSWORD)}"
[[ -n "$mysql_password" ]] || { echo "Missing MYSQL_ROOT_PASSWORD or MYSQL_DOCKER_PASSWORD" >&2; exit 1; }

mkdir -p "$backup_root"
cleanup_on_failure() {
  rm -rf -- "$backup_root"
}
trap cleanup_on_failure ERR

tar -C "$frontend_dir" -czf "$backup_root/frontend-dist.tar.gz" .
cp -- "$backend_jar" "$backup_root/app.jar"
tar -C "$backend_dir" -czf "$backup_root/uploads.tar.gz" uploads

docker exec -e "MYSQL_PWD=$mysql_password" "$mysql_container" \
  mysqldump -uroot --single-transaction --routines --triggers --add-drop-table "$db_name" \
  | gzip -c > "$backup_root/database.sql.gz"

(cd "$backup_root" && sha256sum frontend-dist.tar.gz app.jar database.sql.gz uploads.tar.gz > manifest.sha256)
(cd "$backup_root" && sha256sum -c manifest.sha256)
printf '%s\n' "$release_id" > "$backup_root/release-id"

trap - ERR
echo "Created verified four-part backup: $backup_root"

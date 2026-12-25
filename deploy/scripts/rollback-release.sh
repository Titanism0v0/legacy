#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

usage() {
  echo "Usage: DEPLOY_DIR=/absolute/deploy/path $0 <release-id> --yes" >&2
  exit 64
}

release_id="${1:-}"
confirmation="${2:-}"
[[ -n "$release_id" && "$confirmation" == "--yes" ]] || usage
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
backup_root="$deploy_dir/backups/$release_id"
frontend_dir="$deploy_dir/frontend/dist"
backend_dir="$deploy_dir/backend"
backend_jar="$backend_dir/app.jar"
uploads_dir="$backend_dir/uploads"
mysql_container="${MYSQL_CONTAINER:-overseas-mysql}"
db_name="${DB_NAME:-overseas_purchase}"

assert_private_permissions() {
  local path="$1"
  local mode
  while IFS= read -r -d '' entry; do
    mode="$(stat -c '%a' "$entry")"
    if (( (8#$mode & 077) != 0 )); then
      echo "Backup path has group/other permissions: $entry ($mode)" >&2
      return 1
    fi
  done < <(find "$path" -print0)
}

read_env_value() {
  local key="$1"
  awk -F= -v key="$key" '$1 == key { sub(/^[^=]*=/, ""); value = $0 } END { print value }' "$env_file"
}

clear_directory() {
  local directory="$1"
  [[ "$directory" == "$deploy_dir"/* ]] || { echo "Refusing to clear path outside DEPLOY_DIR" >&2; exit 1; }
  mkdir -p "$directory"
  find "$directory" -mindepth 1 -maxdepth 1 -exec rm -rf -- {} +
}

[[ -f "$env_file" ]] || { echo "Missing environment file: $env_file" >&2; exit 1; }
[[ -d "$backup_root" ]] || { echo "Backup not found: $backup_root" >&2; exit 1; }
[[ -f "$backup_root/manifest.sha256" ]] || { echo "Missing backup manifest" >&2; exit 1; }
assert_private_permissions "$backup_root"
[[ "$(docker inspect -f '{{.State.Running}}' "$mysql_container" 2>/dev/null || true)" == "true" ]] || {
  echo "MySQL container is not running: $mysql_container" >&2
  exit 1
}

mysql_password="${MYSQL_DOCKER_PASSWORD:-$(read_env_value MYSQL_ROOT_PASSWORD)}"
[[ -n "$mysql_password" ]] || { echo "Missing MYSQL_ROOT_PASSWORD or MYSQL_DOCKER_PASSWORD" >&2; exit 1; }

(cd "$backup_root" && sha256sum -c manifest.sha256)

if docker compose version >/dev/null 2>&1; then
  compose_cmd=(docker compose)
else
  compose_cmd=(docker-compose)
fi

echo "Stopping backend writes before rollback"
(cd "$deploy_dir" && "${compose_cmd[@]}" stop backend)

clear_directory "$frontend_dir"
tar -xzf "$backup_root/frontend-dist.tar.gz" -C "$frontend_dir"

clear_directory "$uploads_dir"
tar -xzf "$backup_root/uploads.tar.gz" -C "$backend_dir"

cp -- "$backup_root/app.jar" "$backend_jar"
gzip -dc "$backup_root/database.sql.gz" \
  | docker exec -i -e "MYSQL_PWD=$mysql_password" "$mysql_container" mysql -uroot "$db_name"

(cd "$deploy_dir" && "${compose_cmd[@]}" up -d --no-deps backend nginx)

check_url() {
  local url="$1"
  local expect="${2:-}"
  local attempts="${3:-30}"
  local body
  for _ in $(seq 1 "$attempts"); do
    body="$(curl -fsS --max-time 8 "$url" || true)"
    if [[ -z "$expect" && -n "$body" ]] || [[ -n "$expect" && "$body" == *"$expect"* ]]; then
      return 0
    fi
    sleep 2
  done
  return 1
}

check_url "http://127.0.0.1/api/actuator/health/readiness" '"status":"UP"'
check_url "http://127.0.0.1/"
check_url "http://127.0.0.1/api/product/list?status=ON_SALE&page=1&size=1" '"code":200'
echo "Rollback completed from verified backup: $backup_root"

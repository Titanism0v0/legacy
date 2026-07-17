#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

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
mirror_dir="${BACKUP_MIRROR_DIR:-}"
mirror_root=""
mirror_staging=""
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

[[ -f "$env_file" ]] || { echo "Missing environment file: $env_file" >&2; exit 1; }
[[ -d "$frontend_dir" ]] || { echo "Missing frontend dist: $frontend_dir" >&2; exit 1; }
[[ -f "$backend_jar" ]] || { echo "Missing backend JAR: $backend_jar" >&2; exit 1; }
[[ -d "$uploads_dir" ]] || { echo "Missing uploads directory: $uploads_dir" >&2; exit 1; }
[[ ! -e "$backup_root" ]] || { echo "Backup already exists: $backup_root" >&2; exit 1; }
if [[ -n "$mirror_dir" ]]; then
  [[ "$mirror_dir" = /* ]] || { echo "BACKUP_MIRROR_DIR must be an absolute path" >&2; exit 1; }
  [[ "$mirror_dir" != "$deploy_dir" && "$mirror_dir" != "$deploy_dir"/* ]] || {
    echo "BACKUP_MIRROR_DIR must be outside DEPLOY_DIR" >&2
    exit 1
  }
  mirror_root="$mirror_dir/$release_id"
  mirror_staging="$mirror_dir/.${release_id}.partial.$$"
  [[ ! -e "$mirror_root" && ! -e "$mirror_staging" ]] || {
    echo "Mirror backup already exists for release: $release_id" >&2
    exit 1
  }
fi
[[ "$(docker inspect -f '{{.State.Running}}' "$mysql_container" 2>/dev/null || true)" == "true" ]] || {
  echo "MySQL container is not running: $mysql_container" >&2
  exit 1
}

mysql_password="${MYSQL_DOCKER_PASSWORD:-$(read_env_value MYSQL_ROOT_PASSWORD)}"
[[ -n "$mysql_password" ]] || { echo "Missing MYSQL_ROOT_PASSWORD or MYSQL_DOCKER_PASSWORD" >&2; exit 1; }

cleanup_on_failure() {
  local exit_code=$?
  trap - ERR INT TERM
  rm -rf -- "$backup_root"
  [[ -z "$mirror_staging" ]] || rm -rf -- "$mirror_staging"
  [[ -z "$mirror_root" ]] || rm -rf -- "$mirror_root"
  exit "$exit_code"
}
trap cleanup_on_failure ERR INT TERM

mkdir -p "$backup_root"
chmod 700 "$backup_root"

tar -C "$frontend_dir" -czf "$backup_root/frontend-dist.tar.gz" .
cp -- "$backend_jar" "$backup_root/app.jar"
tar -C "$backend_dir" -czf "$backup_root/uploads.tar.gz" uploads

docker exec -e "MYSQL_PWD=$mysql_password" "$mysql_container" \
  mysqldump -uroot --single-transaction --routines --triggers --add-drop-table "$db_name" \
  | gzip -c > "$backup_root/database.sql.gz"

(cd "$backup_root" && sha256sum frontend-dist.tar.gz app.jar database.sql.gz uploads.tar.gz > manifest.sha256)
(cd "$backup_root" && sha256sum -c manifest.sha256)
printf '%s\n' "$release_id" > "$backup_root/release-id"
chmod 600 "$backup_root"/*
assert_private_permissions "$backup_root"

if [[ -n "$mirror_dir" ]]; then
  mkdir -p "$mirror_dir"
  chmod go-rwx "$mirror_dir"
  mkdir "$mirror_staging"
  cp -a "$backup_root"/. "$mirror_staging"/
  chmod -R go-rwx "$mirror_staging"
  (cd "$mirror_staging" && sha256sum -c manifest.sha256)
  assert_private_permissions "$mirror_staging"
  mv -- "$mirror_staging" "$mirror_root"
  mirror_staging=""
fi

trap - ERR INT TERM
echo "Created verified four-part backup: $backup_root"
[[ -z "$mirror_root" ]] || echo "Created verified mirror backup: $mirror_root"

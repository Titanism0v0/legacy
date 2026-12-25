#!/usr/bin/env bash
set -euo pipefail

MODE="rebuild"
DB_NAME="${DB_NAME:-overseas_purchase}"
MYSQL_CONTAINER="${MYSQL_CONTAINER:-overseas-mysql}"
BACKEND_CONTAINER="${BACKEND_CONTAINER:-overseas-backend}"
BACKEND_LOG_PATH="${BACKEND_LOG_PATH:-/root/overseas-purchase/deploy/backend/backend.log}"
SHOW_LOGS=1

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
DATA_FILE="${PROJECT_ROOT}/src/main/resources/db/data.sql"
MIGRATION_DB_URL="${MIGRATION_DB_URL:-}"
MIGRATION_DB_USER="${MIGRATION_DB_USER:-}"
MIGRATION_DB_PASSWORD="${MIGRATION_DB_PASSWORD:-}"

usage() {
  cat <<'EOF'
Usage:
  bash scripts/mysql_rebuild_and_verify.sh [options]

Options:
  --mode rebuild|encoding-only   Default: rebuild
  --db-name NAME                 Default: overseas_purchase
  --mysql-container NAME         Default: overseas-mysql
  --backend-container NAME       Default: overseas-backend
  --backend-log-path PATH        Default: /root/overseas-purchase/deploy/backend/backend.log
  --no-logs                      Skip backend log collection
  -h, --help                     Show this help

Environment variables:
  DB_NAME, MYSQL_CONTAINER, BACKEND_CONTAINER, BACKEND_LOG_PATH
  MYSQL_USER, MYSQL_PASSWORD, MYSQL_HOST, MYSQL_PORT
  MYSQL_ROOT_PASSWORD, DB_PASSWORD
  MYSQL_DOCKER_USER, MYSQL_DOCKER_PASSWORD
  MIGRATION_DB_URL, MIGRATION_DB_USER, MIGRATION_DB_PASSWORD

Migration notes:
  This script never imports db/schema.sql. It runs the project's Flyway Maven
  migrations. In Docker MySQL mode, set MIGRATION_DB_URL to a host-reachable,
  non-production JDBC URL (for example a locally published MySQL port).
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --mode)
      MODE="${2:-}"
      shift 2
      ;;
    --db-name)
      DB_NAME="${2:-}"
      shift 2
      ;;
    --mysql-container)
      MYSQL_CONTAINER="${2:-}"
      shift 2
      ;;
    --backend-container)
      BACKEND_CONTAINER="${2:-}"
      shift 2
      ;;
    --backend-log-path)
      BACKEND_LOG_PATH="${2:-}"
      shift 2
      ;;
    --no-logs)
      SHOW_LOGS=0
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1"
      usage
      exit 1
      ;;
  esac
done

if [[ "${MODE}" != "rebuild" && "${MODE}" != "encoding-only" ]]; then
  echo "Invalid --mode value: ${MODE}"
  exit 1
fi

if [[ "${MODE}" == "rebuild" && ! -f "${DATA_FILE}" ]]; then
  echo "data.sql not found: ${DATA_FILE}"
  exit 1
fi

use_docker_mysql=0
if command -v docker >/dev/null 2>&1; then
  if docker ps -a --format '{{.Names}}' | grep -Fxq "${MYSQL_CONTAINER}"; then
    use_docker_mysql=1
  fi
fi

MYSQL_BASE_CMD=()
if [[ ${use_docker_mysql} -eq 1 ]]; then
  is_running="$(docker inspect -f '{{.State.Running}}' "${MYSQL_CONTAINER}" 2>/dev/null || true)"
  if [[ "${is_running}" != "true" ]]; then
    echo "MySQL container exists but is not running: ${MYSQL_CONTAINER}"
    exit 1
  fi

  MYSQL_DOCKER_USER="${MYSQL_DOCKER_USER:-root}"
  MYSQL_DOCKER_PASSWORD="${MYSQL_DOCKER_PASSWORD:-${MYSQL_ROOT_PASSWORD:-${MYSQL_PASSWORD:-${DB_PASSWORD:-}}}}"
  if [[ -z "${MYSQL_DOCKER_PASSWORD}" ]]; then
    echo "Missing MySQL password for Docker mode. Set MYSQL_DOCKER_PASSWORD or MYSQL_ROOT_PASSWORD."
    exit 1
  fi

  MYSQL_BASE_CMD=(
    docker exec -i "${MYSQL_CONTAINER}"
    mysql --default-character-set=utf8mb4
    "-u${MYSQL_DOCKER_USER}" "-p${MYSQL_DOCKER_PASSWORD}"
  )
  echo "Detected MySQL source: docker container (${MYSQL_CONTAINER})"
else
  if ! command -v mysql >/dev/null 2>&1; then
    echo "mysql client not found and docker container not detected."
    exit 1
  fi

  MYSQL_USER="${MYSQL_USER:-root}"
  MYSQL_PASSWORD="${MYSQL_PASSWORD:-${DB_PASSWORD:-${MYSQL_ROOT_PASSWORD:-}}}"
  MYSQL_HOST="${MYSQL_HOST:-127.0.0.1}"
  MYSQL_PORT="${MYSQL_PORT:-3306}"

  MYSQL_BASE_CMD=(
    mysql --default-character-set=utf8mb4
    "-h${MYSQL_HOST}" "-P${MYSQL_PORT}" "-u${MYSQL_USER}"
  )
  if [[ -n "${MYSQL_PASSWORD}" ]]; then
    MYSQL_BASE_CMD+=("-p${MYSQL_PASSWORD}")
  fi
  echo "Detected MySQL source: host mysql client (${MYSQL_HOST}:${MYSQL_PORT})"
fi

mysql_stdin() {
  local db="${1:-}"
  if [[ -n "${db}" ]]; then
    "${MYSQL_BASE_CMD[@]}" "${db}"
  else
    "${MYSQL_BASE_CMD[@]}"
  fi
}

mysql_print() {
  local query="$1"
  local db="${2:-}"
  if [[ -n "${db}" ]]; then
    "${MYSQL_BASE_CMD[@]}" -e "${query}" "${db}"
  else
    "${MYSQL_BASE_CMD[@]}" -e "${query}"
  fi
}

mysql_query_no_header() {
  local query="$1"
  local db="${2:-}"
  if [[ -n "${db}" ]]; then
    "${MYSQL_BASE_CMD[@]}" --batch --skip-column-names -e "${query}" "${db}"
  else
    "${MYSQL_BASE_CMD[@]}" --batch --skip-column-names -e "${query}"
  fi
}

run_flyway_migrations() {
  local jdbc_url="${MIGRATION_DB_URL}"
  local migration_user="${MIGRATION_DB_USER}"
  local migration_password="${MIGRATION_DB_PASSWORD}"

  if [[ -z "${jdbc_url}" ]]; then
    if [[ ${use_docker_mysql} -eq 1 ]]; then
      echo "Docker MySQL requires MIGRATION_DB_URL for Maven/Flyway. Refusing to guess a container network address."
      exit 1
    fi
    jdbc_url="jdbc:mysql://${MYSQL_HOST}:${MYSQL_PORT}/${DB_NAME}?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"
  fi
  migration_user="${migration_user:-${MYSQL_USER:-root}}"
  migration_password="${migration_password:-${MYSQL_PASSWORD:-}}"

  echo "Running versioned Flyway migrations for ${DB_NAME}..."
  # Environment variables avoid exposing JDBC credentials in the process list.
  FLYWAY_URL="${jdbc_url}" \
  FLYWAY_USER="${migration_user}" \
  FLYWAY_PASSWORD="${migration_password}" \
    mvn -q -DskipTests flyway:migrate
}

echo "Preparing database ${DB_NAME} with utf8mb4..."
if [[ "${MODE}" == "rebuild" ]]; then
  mysql_print "DROP DATABASE IF EXISTS \`${DB_NAME}\`;"
fi
cat <<SQL | mysql_stdin
SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER DATABASE \`${DB_NAME}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
SQL

if [[ "${MODE}" == "rebuild" ]]; then
  run_flyway_migrations

  echo "Importing data.sql..."
  mysql_stdin "${DB_NAME}" < "${DATA_FILE}"
else
  echo "Applying utf8mb4 conversion on all tables in ${DB_NAME}..."
  table_list="$(mysql_query_no_header "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA='${DB_NAME}' AND TABLE_TYPE='BASE TABLE';")"
  if [[ -n "${table_list}" ]]; then
    while IFS= read -r table_name; do
      table_name="${table_name//$'\r'/}"
      [[ -z "${table_name}" ]] && continue
      cat <<SQL | mysql_stdin "${DB_NAME}"
ALTER TABLE \`${table_name}\` CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
SQL
    done <<< "${table_list}"
  fi
  run_flyway_migrations
fi

echo
echo "[Verify] character_set variables"
mysql_print "SHOW VARIABLES LIKE 'character_set_%';"
echo
echo "[Verify] collation variables"
mysql_print "SHOW VARIABLES LIKE 'collation_%';"
echo
echo "[Verify] category preview"
mysql_print "SELECT id, name FROM category ORDER BY id LIMIT 20;" "${DB_NAME}"
echo
echo "[Verify] product count"
mysql_print "SELECT COUNT(*) AS product_count FROM product;" "${DB_NAME}"
echo
echo "[Verify] Flyway history, private assets and expected indexes"
mysql_print "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;" "${DB_NAME}"
mysql_print "SELECT COUNT(*) AS upload_asset_table FROM information_schema.TABLES WHERE TABLE_SCHEMA='${DB_NAME}' AND TABLE_NAME='upload_asset';"
mysql_print "SELECT TABLE_NAME, INDEX_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA='${DB_NAME}' AND ((TABLE_NAME='upload_asset' AND INDEX_NAME IN ('uk_relative_path','idx_owner_type','idx_bound')) OR (TABLE_NAME='exchange_rate' AND INDEX_NAME='uk_currency')) ORDER BY TABLE_NAME, INDEX_NAME;"

if [[ ${SHOW_LOGS} -eq 1 ]]; then
  echo
  echo "[Logs] backend latest 200 lines"
  if command -v docker >/dev/null 2>&1 && docker ps -a --format '{{.Names}}' | grep -Fxq "${BACKEND_CONTAINER}"; then
    docker logs "${BACKEND_CONTAINER}" --tail=200 || true
  elif [[ -f "${BACKEND_LOG_PATH}" ]]; then
    tail -n 200 "${BACKEND_LOG_PATH}" || true
  else
    echo "Skip: backend log source not found."
    echo "Hint: set BACKEND_LOG_PATH or BACKEND_CONTAINER."
  fi
fi

echo
echo "Completed. Mode=${MODE}, DB=${DB_NAME}"

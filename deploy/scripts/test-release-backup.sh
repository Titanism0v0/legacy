#!/usr/bin/env bash
set -Eeuo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
work_dir="$(mktemp -d)"
deploy_dir="$work_dir/deploy"
mirror_dir="$work_dir/offsite-mirror"
fake_bin="$work_dir/bin"
release_id="backup-test"

cleanup() {
  rm -rf -- "$work_dir"
}
trap cleanup EXIT

mkdir -p "$deploy_dir/frontend/dist" "$deploy_dir/backend/uploads" "$fake_bin"
printf 'MYSQL_ROOT_PASSWORD=test-only-password\n' > "$deploy_dir/.env"
printf '<html>fixture</html>\n' > "$deploy_dir/frontend/dist/index.html"
printf 'fixture-jar\n' > "$deploy_dir/backend/app.jar"
printf 'fixture-upload\n' > "$deploy_dir/backend/uploads/sample.txt"

cat > "$fake_bin/docker" <<'EOF'
#!/usr/bin/env bash
set -Eeuo pipefail
if [[ "${FAKE_DOCKER_FAIL:-0}" == "1" ]]; then
  exit 1
fi
case "${1:-}" in
  inspect)
    printf 'true\n'
    ;;
  exec)
    printf '%s\n' '-- test-only SQL dump fixture'
    ;;
  *)
    echo "unexpected fake docker command" >&2
    exit 2
    ;;
esac
EOF
chmod 700 "$fake_bin/docker"

PATH="$fake_bin:$PATH" DEPLOY_DIR="$deploy_dir" BACKUP_MIRROR_DIR="$mirror_dir" \
  bash "$script_dir/create-release-backup.sh" "$release_id"

for copy in "$deploy_dir/backups/$release_id" "$mirror_dir/$release_id"; do
  [[ "$(stat -c '%a' "$copy")" == "700" ]]
  while IFS= read -r -d '' file; do
    [[ "$(stat -c '%a' "$file")" == "600" ]]
  done < <(find "$copy" -maxdepth 1 -type f -print0)
  (cd "$copy" && sha256sum -c manifest.sha256)
done

diff -u \
  "$deploy_dir/backups/$release_id/manifest.sha256" \
  "$mirror_dir/$release_id/manifest.sha256"

failed_release="failed-backup-test"
if PATH="$fake_bin:$PATH" FAKE_DOCKER_FAIL=1 DEPLOY_DIR="$deploy_dir" \
    BACKUP_MIRROR_DIR="$mirror_dir" bash "$script_dir/create-release-backup.sh" "$failed_release"; then
  echo "Expected backup failure" >&2
  exit 1
fi
[[ ! -e "$deploy_dir/backups/$failed_release" ]]
[[ ! -e "$mirror_dir/$failed_release" ]]
if find "$mirror_dir" -maxdepth 1 -name ".${failed_release}.partial.*" | grep -q .; then
  echo "Incomplete mirror staging directory was not removed" >&2
  exit 1
fi

printf 'corrupt\n' >> "$deploy_dir/backups/$release_id/app.jar"
if PATH="$fake_bin:$PATH" DEPLOY_DIR="$deploy_dir" \
    bash "$script_dir/rollback-release.sh" "$release_id" --yes; then
  echo "Rollback accepted a corrupt backup" >&2
  exit 1
fi

echo "Release backup tests passed"

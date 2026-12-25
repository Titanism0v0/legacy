#!/usr/bin/env bash
set -euo pipefail

manifest=''; upload_root=''; quarantine_root=''; batch_id=''; dry_run=0
while (($#)); do
  case "$1" in
    --manifest) manifest=${2:-}; shift 2 ;;
    --upload-root) upload_root=${2:-}; shift 2 ;;
    --quarantine-root) quarantine_root=${2:-}; shift 2 ;;
    --batch-id) batch_id=${2:-}; shift 2 ;;
    --dry-run) dry_run=1; shift ;;
    *) printf 'asset_id=- category=invalid_argument\n' >&2; exit 1 ;;
  esac
done

fail() { printf 'asset_id=%s category=%s\n' "$1" "$2" >&2; exit 1; }
[[ -n "$manifest" && -n "$upload_root" && -n "$quarantine_root" && "$batch_id" =~ ^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$ ]] || fail - missing_argument
[[ -f "$manifest" ]] || fail - manifest_missing

upload_root=$(realpath -m -- "$upload_root")
private_root=$(realpath -m -- "$upload_root/private")
quarantine_root=$(realpath -m -- "$quarantine_root")
files_root="$quarantine_root/$batch_id/files"

header=$(head -n 1 -- "$manifest" | tr -d '\r')
case "$header" in
  *$'\t'*) delimiter=$'\t' ;;
  *) delimiter=',' ;;
esac
[[ "$header" == *asset_id* && "$header" == *relative_path* && "$header" == *sha256* ]] || fail - manifest_columns

declare -A targets=()
count=0
while IFS="$delimiter" read -r asset_id relative_path sha256 _rest; do
  asset_id=${asset_id//$'\r'/}; relative_path=${relative_path//$'\r'/}; sha256=${sha256//$'\r'/}
  [[ -n "$asset_id" && -n "$relative_path" && -n "$sha256" ]] || fail "${asset_id:--}" manifest_row
  case "$relative_path" in /*|\\*|*'..'*) fail "$asset_id" unsafe_relative_path ;; esac

  source=$(realpath -m -- "$files_root/$relative_path")
  target=$(realpath -m -- "$upload_root/$relative_path")
  [[ "$source" == "$files_root/"* ]] || fail "$asset_id" outside_quarantine_root
  [[ "$target" == "$private_root/"* ]] || fail "$asset_id" outside_private_root
  [[ -f "$source" ]] || fail "$asset_id" quarantine_source_missing
  [[ -z "${targets[$target]+x}" && ! -e "$target" ]] || fail "$asset_id" restore_target_exists
  targets[$target]=1

  actual_hash=$(sha256sum -- "$source" | awk '{print tolower($1)}')
  [[ "$actual_hash" == "${sha256,,}" ]] || fail "$asset_id" hash_mismatch
  if ((dry_run == 0)); then
    install -d -m 700 -- "$(dirname -- "$target")"
    mv -- "$source" "$target"
  fi
  ((count+=1))
done < <(tail -n +2 -- "$manifest")

printf 'restore_count=%s batch_id=%s\n' "$count" "$batch_id"

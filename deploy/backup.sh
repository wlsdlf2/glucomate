#!/usr/bin/env bash
# DB를 떠서 공개키로 암호화한다. 개인키는 서버에 두지 않는다. cron으로 매일 돌린다 (docs/deploy.md)
set -euo pipefail
cd "$(dirname "$0")"

setting() {
	local value=${!1:-}
	# Compose처럼 앞뒤 따옴표는 벗긴다
	[ -n "$value" ] || value=$(sed -n "s/^$1=//p" .env | tail -n 1 | sed "s/^[\"']//; s/[\"']\$//")
	echo "${value:-$2}"
}

key=$(setting BACKUP_PUBLIC_KEY_FILE ./backup-public-key.asc)
dir=$(setting BACKUP_DIR ./backups)
keep=$(setting BACKUP_KEEP_DAYS 14)
remote=$(setting BACKUP_REMOTE "")
[ -f "$key" ] || { echo "공개키 파일이 없어요: $key" >&2; exit 1; }

umask 077
mkdir -p "$dir"
out="$dir/glucomate-$(date -u +%Y%m%dT%H%M%SZ).dump.gpg"
trap 'rm -f "$out.partial"' EXIT

docker compose exec -T db pg_dump -U glucomate -Fc glucomate |
	gpg --batch --trust-model always --recipient-file "$key" --encrypt >"$out.partial"
mv "$out.partial" "$out"

find "$dir" -name 'glucomate-*.dump.gpg' -mtime +"$keep" -delete
if [ -n "$remote" ]; then
	rclone copy "$out" "$remote"
	rclone delete --min-age "${keep}d" --include 'glucomate-*.dump.gpg' "$remote"
fi
echo "백업 완료: $out"

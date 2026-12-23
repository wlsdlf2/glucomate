#!/usr/bin/env bash
# 복호화한 백업을 표준 입력으로 받아 되돌린다:  gpg -d 백업.dump.gpg | ./restore.sh --yes
# 새 DB에 먼저 넣고, 성공하면 이름을 바꾼다. 지금 DB는 glucomate_before_<시각>으로 남는다
set -euo pipefail
cd "$(dirname "$0")"
[ "${1:-}" = "--yes" ] || { echo "지금 DB를 백업 시점으로 바꿔요. 맞으면 --yes를 붙여 주세요" >&2; exit 1; }

db() { docker compose exec -T db "$@"; }
old="glucomate_before_$(date -u +%Y%m%d%H%M%S)"

# -T exec는 표준 입력을 읽어 가므로, 백업을 받는 pg_restore 말고는 /dev/null을 준다
db dropdb -U glucomate --if-exists glucomate_restore </dev/null
db createdb -U glucomate glucomate_restore </dev/null
db pg_restore -U glucomate -d glucomate_restore --no-owner --exit-on-error

# 이름 바꾸기가 실패해도 앱은 다시 켠다
trap 'docker compose start app' EXIT
docker compose stop app
# 남은 접속(백업 · psql)이 있으면 이름을 바꿀 수 없다
db psql -U glucomate -d postgres -v ON_ERROR_STOP=1 -q -o /dev/null \
	-c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = 'glucomate'" </dev/null
db psql -U glucomate -d postgres -v ON_ERROR_STOP=1 -q --single-transaction \
	-c "ALTER DATABASE glucomate RENAME TO $old" \
	-c "ALTER DATABASE glucomate_restore RENAME TO glucomate" </dev/null
echo "복원 완료. 확인한 뒤 이전 DB를 지워 주세요: docker compose exec db dropdb -U glucomate $old"

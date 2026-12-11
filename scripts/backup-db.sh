#!/usr/bin/env bash
# 운영 DB(donggree)만 덤프해 백업 폴더에 최신본 1개로 보관한다. 홈서버 러너에서 실행.
#   사용: bash scripts/backup-db.sh <이름>   예) weekly → donggree-weekly.dump, pre-deploy → donggree-pre-deploy.dump
# 새 덤프를 임시 파일로 받아 목록을 읽을 수 있는지 확인한 뒤에만 이전 파일과 교체한다. 실패하면 이전 파일은 그대로 남는다.
# 복원(예): docker exec -i postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d <대상 DB> --clean --if-exists --no-owner' < donggree-weekly.dump
set -euo pipefail

NAME="${1:?백업 이름(weekly·pre-deploy)이 필요합니다}"
case "$NAME" in
  weekly | pre-deploy) ;;
  *) echo "알 수 없는 백업 이름: $NAME" >&2; exit 2 ;;
esac

BACKUP_DIR="${BACKUP_DIR:-$HOME/homeserver/backups/donggree-db}"
DB_CONTAINER="${DB_CONTAINER:-postgres}"
DB_NAME="${DB_NAME:-donggree}"
TARGET="$BACKUP_DIR/donggree-$NAME.dump"
TMP="$TARGET.tmp"

umask 077
mkdir -p "$BACKUP_DIR"
trap 'rm -f "$TMP"' EXIT

docker exec "$DB_CONTAINER" sh -c 'pg_dump -U "$POSTGRES_USER" -d "$1" -Fc' _ "$DB_NAME" > "$TMP"
test -s "$TMP"
docker exec -i "$DB_CONTAINER" pg_restore --list < "$TMP" > /dev/null

mv -f "$TMP" "$TARGET"
echo "백업 완료: $TARGET ($(du -h "$TARGET" | cut -f1))"

#!/bin/sh
set -eu

BACKUP_DIR="${BACKUP_DIR:-./backups}"
DB_CONTAINER="${DB_CONTAINER:-$(docker compose ps -q postgres)}"
DB_NAME="${DB_NAME:-omseek}"
DB_USER="${POSTGRES_USER:-$(docker compose exec -T backend printenv POSTGRES_USER)}"
UPLOADS_VOLUME="${UPLOADS_VOLUME:-$(docker volume ls -q --filter label=com.docker.compose.volume=uploads_data | head -n 1)}"
DATE="$(date +%Y%m%d_%H%M%S)"

if [ -z "$DB_CONTAINER" ] || [ -z "$DB_USER" ] || [ -z "$UPLOADS_VOLUME" ]; then
  echo "Could not resolve the PostgreSQL container, database user or uploads volume." >&2
  exit 1
fi

mkdir -p "$BACKUP_DIR/db" "$BACKUP_DIR/uploads"
docker volume inspect "$UPLOADS_VOLUME" >/dev/null
docker inspect "$DB_CONTAINER" >/dev/null

echo "Backing up PostgreSQL..."
docker exec "$DB_CONTAINER" pg_dump -U "$DB_USER" -d "$DB_NAME" --no-owner --no-acl | gzip > "$BACKUP_DIR/db/omseek_db_${DATE}.sql.gz"

echo "Backing up uploads volume..."
docker run --rm -v "${UPLOADS_VOLUME}:/data/uploads:ro" -v "$(cd "$BACKUP_DIR/uploads" && pwd):/backup" alpine:3.20 \
  tar czf "/backup/omseek_uploads_${DATE}.tar.gz" -C /data/uploads .

for directory in "$BACKUP_DIR/db" "$BACKUP_DIR/uploads"; do
  find "$directory" -maxdepth 1 -type f -name 'omseek_*_*.gz' -printf '%T@ %p\n' \
    | sort -nr | awk 'NR > 7 { $1=""; sub(/^ /, ""); print }' \
    | while IFS= read -r old_backup; do [ -z "$old_backup" ] || rm -f -- "$old_backup"; done
done

echo "Backup complete: $DATE"
echo "Database: $BACKUP_DIR/db/omseek_db_${DATE}.sql.gz"
echo "Uploads: $BACKUP_DIR/uploads/omseek_uploads_${DATE}.tar.gz"

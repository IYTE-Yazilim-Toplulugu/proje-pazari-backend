#!/bin/bash
set -euo pipefail
# restore-database.sh — Restore a PostgreSQL backup produced by backup-database.sh
#
# Usage:
#   ./scripts/restore-database.sh <backup-file>
#   ./scripts/restore-database.sh backups/postgres/proje_pazari_db_20250101_020000.dump
#
# Accepted inputs (by extension):
#   *.dump      — pg_dump custom format (-Fc), restored with pg_restore
#   *.dump.gz   — gzipped pg_dump custom format (what backup-database.sh writes)
#   *.sql       — plain SQL dump, restored with psql
#   *.sql.gz    — gzipped plain SQL dump
#
# Environment variables (all optional, defaults match docker-compose.yml):
#   POSTGRES_CONTAINER  — Docker container name (default: proje-pazari-db)
#   POSTGRES_USER       — Database user (default: yazilim)
#   POSTGRES_DB         — Database name (default: proje_pazari_db)
#                         Override this to rehearse into a scratch database.
#
# The script asks for confirmation before touching the database. pg_restore
# runs with --clean --if-exists, i.e. objects in the target database are
# dropped and recreated from the dump.

POSTGRES_CONTAINER="${POSTGRES_CONTAINER:-proje-pazari-db}"
POSTGRES_USER="${POSTGRES_USER:-yazilim}"
POSTGRES_DB="${POSTGRES_DB:-proje_pazari_db}"

if [ "$#" -ne 1 ]; then
  echo "Usage: $0 <backup-file>" >&2
  echo "  e.g. $0 backups/postgres/proje_pazari_db_20250101_020000.dump" >&2
  exit 1
fi

# Resolve relative paths against the caller's cwd, not the script location.
BACKUP_FILE="$1"
if [ ! -f "$BACKUP_FILE" ]; then
  echo "ERROR: Backup file not found: $BACKUP_FILE"
  exit 1
fi
BACKUP_FILE="$(cd "$(dirname "$BACKUP_FILE")" && pwd)/$(basename "$BACKUP_FILE")"

case "$BACKUP_FILE" in
  *.dump|*.dump.gz|*.sql|*.sql.gz) ;;
  *)
    echo "ERROR: Unsupported backup file (expected .dump, .dump.gz, .sql or .sql.gz): $BACKUP_FILE"
    exit 1
    ;;
esac

if ! grep -q "^${POSTGRES_CONTAINER}$" <<< "$(docker ps --format '{{.Names}}')"; then
  echo "ERROR: Container '$POSTGRES_CONTAINER' is not running."
  exit 1
fi

echo "Restore plan:"
echo "  Container : $POSTGRES_CONTAINER"
echo "  Database  : $POSTGRES_DB"
echo "  Source    : $BACKUP_FILE"
echo "WARNING: objects in '$POSTGRES_DB' will be dropped and recreated from this backup."
read -r -p "Continue? Type 'yes' to proceed: " CONFIRM
case "$CONFIRM" in
  yes|YES|Yes) ;;
  *)
    echo "Aborted."
    exit 1
    ;;
esac

case "$BACKUP_FILE" in
  *.dump.gz)
    gunzip -c "$BACKUP_FILE" | docker exec -i "$POSTGRES_CONTAINER" pg_restore \
      --clean --if-exists -U "$POSTGRES_USER" -d "$POSTGRES_DB"
    ;;
  *.dump)
    docker exec -i "$POSTGRES_CONTAINER" pg_restore \
      --clean --if-exists -U "$POSTGRES_USER" -d "$POSTGRES_DB" < "$BACKUP_FILE"
    ;;
  *.sql.gz)
    gunzip -c "$BACKUP_FILE" | docker exec -i "$POSTGRES_CONTAINER" psql \
      -U "$POSTGRES_USER" -d "$POSTGRES_DB"
    ;;
  *.sql)
    docker exec -i "$POSTGRES_CONTAINER" psql \
      -U "$POSTGRES_USER" -d "$POSTGRES_DB" < "$BACKUP_FILE"
    ;;
esac

echo "Restore completed from $BACKUP_FILE into '$POSTGRES_DB'."

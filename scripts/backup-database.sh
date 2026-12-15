#!/bin/bash
set -euo pipefail
# backup-database.sh — Automated PostgreSQL backup script
#
# Usage:
#   ./scripts/backup-database.sh
#
# Environment variables (all optional, defaults match docker-compose.yml):
#   POSTGRES_CONTAINER  — Docker container name (default: proje-pazari-db)
#   POSTGRES_USER       — Database user (default: yazilim)
#   POSTGRES_DB         — Database name (default: proje_pazari_db)
#   BACKUP_DIR          — Backup output directory (default: <project-root>/backups/postgres)
#   RETAIN_DAYS         — Days of backups to keep (default: 7)
#   OFFSITE_COMMAND     — Optional command run after a successful backup, with
#                         $BACKUP_FILE set in its environment (e.g.
#                         'rclone copy "$BACKUP_FILE" remote:bucket/').
#                         Unset by default; this script installs no tooling.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

POSTGRES_CONTAINER="${POSTGRES_CONTAINER:-proje-pazari-db}"
POSTGRES_USER="${POSTGRES_USER:-yazilim}"
POSTGRES_DB="${POSTGRES_DB:-proje_pazari_db}"
BACKUP_DIR="${BACKUP_DIR:-$SCRIPT_DIR/../backups/postgres}"
RETAIN_DAYS="${RETAIN_DAYS:-7}"

TIMESTAMP=$(date +%Y%m%d_%H%M%S)
# pg_dump -Fc writes PostgreSQL's custom format, which is already compressed.
BACKUP_FILE="$BACKUP_DIR/${POSTGRES_DB}_${TIMESTAMP}.dump"

mkdir -p "$BACKUP_DIR"

echo "Starting PostgreSQL backup..."
echo "  Container : $POSTGRES_CONTAINER"
echo "  Database  : $POSTGRES_DB"
echo "  Output    : $BACKUP_FILE"

if ! grep -q "^${POSTGRES_CONTAINER}$" <<< "$(docker ps --format '{{.Names}}')"; then
  echo "ERROR: Container '$POSTGRES_CONTAINER' is not running."
  exit 1
fi

if ! docker exec "$POSTGRES_CONTAINER" pg_dump \
  -U "$POSTGRES_USER" \
  -Fc \
  "$POSTGRES_DB" > "$BACKUP_FILE"; then
  echo "ERROR: Backup failed."
  rm -f "$BACKUP_FILE"
  exit 1
fi

if [ ! -s "$BACKUP_FILE" ]; then
  echo "ERROR: Backup file is empty."
  rm -f "$BACKUP_FILE"
  exit 1
fi

echo "Backup completed: $BACKUP_FILE ($(du -sh "$BACKUP_FILE" | cut -f1))"

# Remove backups older than RETAIN_DAYS
find "$BACKUP_DIR" -name "*.dump" -mtime +"$RETAIN_DAYS" -delete
echo "Cleaned up backups older than $RETAIN_DAYS days."

# Optional off-site copy hook: only runs when OFFSITE_COMMAND is set. The
# command runs via bash -c with BACKUP_FILE exported, e.g.
#   OFFSITE_COMMAND='rclone copy "$BACKUP_FILE" remote:backups/'
# A failing hook fails the script (set -e) so the missed copy is noticed.
if [ -n "${OFFSITE_COMMAND:-}" ]; then
  echo "Running off-site copy hook..."
  BACKUP_FILE="$BACKUP_FILE" bash -c "$OFFSITE_COMMAND"
  echo "Off-site copy hook completed."
fi

# Database backup & restore

PostgreSQL backups are taken with `scripts/backup-database.sh` and restored
with `scripts/restore-database.sh`. Both talk to the `proje-pazari-db`
container via `docker exec`; override `POSTGRES_CONTAINER`, `POSTGRES_USER`
or `POSTGRES_DB` (defaults match `docker-compose.yml`).

## Taking a backup

```bash
./scripts/backup-database.sh
# writes backups/postgres/proje_pazari_db_<YYYYMMDD_HHMMSS>.dump
# (pg_dump custom format, already compressed)
```

Environment variables:

| Variable | Default | Meaning |
|----------|---------|---------|
| `BACKUP_DIR` | `<repo>/backups/postgres` | Output directory |
| `RETAIN_DAYS` | `7` | Backups older than this many days are deleted |
| `OFFSITE_COMMAND` | _unset_ | Optional off-site copy hook, see below |

The script runs with `set -euo pipefail`, verifies the output is non-empty,
deletes `*.dump` files older than `RETAIN_DAYS`, and fails
loudly (non-zero exit) on any error.

### Optional off-site copy

No upload tool is installed or configured by the repo. If `OFFSITE_COMMAND`
is set, it is run via `bash -c` after a successful backup with `BACKUP_FILE`
exported, e.g.:

```bash
OFFSITE_COMMAND='rclone copy "$BACKUP_FILE" remote:proje-pazari-backups/' \
  ./scripts/backup-database.sh
```

A failing hook fails the backup run, so a missed copy is noticed.

- `TODO(insan): sunucu dışı hedef` — choose the off-site destination
  (provider, bucket/remote, credentials) and set `OFFSITE_COMMAND`
  accordingly on the server. Nothing is assumed here.
- `TODO(insan): cron/systemd timer ile zamanlama` — schedule
  `backup-database.sh` (e.g. nightly) via cron or a systemd timer on the
  server and confirm the first runs succeeded.

## Restore rehearsal

Rehearse into a scratch database first, never straight into production:

```bash
# 1. Create an empty scratch database in the same container
docker exec proje-pazari-db createdb -U yazilim proje_pazari_restore_test

# 2. Restore the newest backup into it (asks for confirmation)
POSTGRES_DB=proje_pazari_restore_test \
  ./scripts/restore-database.sh backups/postgres/<newest>.dump

# 3. Sanity-check row counts / spot-check tables, then drop the scratch DB
docker exec proje-pazari-db psql -U yazilim -d proje_pazari_restore_test \
  -c 'SELECT count(*) FROM users;'
docker exec proje-pazari-db dropdb -U yazilim proje_pazari_restore_test
```

Notes:

- `restore-database.sh` accepts `.dump` (what the backup script writes),
  `.dump.gz`, `.sql` and `.sql.gz`, and asks `yes` for confirmation before
  touching anything. For custom-format dumps it uses
  `pg_restore --clean --if-exists` (objects are dropped and recreated).
- A real restore is the same command against the production `POSTGRES_DB`,
  after stopping the app (or accepting writes during the restore will be
  lost) and taking a fresh backup of the current state first.
- Rehearse periodically (e.g. monthly) — an untested backup is not a backup.
- Uploaded files are backed up separately (object storage); see `STORAGE.md`.

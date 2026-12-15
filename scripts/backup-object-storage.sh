#!/bin/bash
# Copies the application buckets from the S3 store into ./backups/object-storage/<timestamp>.
set -euo pipefail

BACKUP_ROOT="${BACKUP_ROOT:-/backups/object-storage}"
BACKUP_DIR="${BACKUP_ROOT}/$(date +%Y%m%d_%H%M%S)"

mkdir -p "${BACKUP_DIR}"
for bucket in "${S3_FILES_BUCKET}" "${S3_AVATARS_BUCKET}" "${S3_DOCUMENTS_BUCKET}"; do
    echo "[storage-backup] Backing up ${bucket}..."
    aws --endpoint-url "${S3_ENDPOINT}" s3 sync "s3://${bucket}" "${BACKUP_DIR}/${bucket}" --only-show-errors
done
echo "[storage-backup] Backup completed at ${BACKUP_DIR}."

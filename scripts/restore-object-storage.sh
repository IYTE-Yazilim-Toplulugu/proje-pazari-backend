#!/bin/bash
# Restores a bucket backup into the object store.
#
# Usage: scripts/restore-object-storage.sh <backup-dir>
#
# <backup-dir> may be
#   - a backup made by storage-backup: backups/object-storage/<timestamp>/<bucket-name>/...
#   - a backup made by the old minio-backup service: backups/minio/<timestamp>/{files,avatars,documents}/...
# The second form is how existing MinIO data is moved to SeaweedFS (see STORAGE.md).
# Objects are uploaded with `aws s3 sync`, so re-running only copies what is missing.
set -euo pipefail

dir="${1:?usage: $0 <backup-dir>}"
dir="$(cd "$dir" && pwd)"
cd "$(dirname "$0")/.."

read -r -p "Restore ${dir} into the object store? Existing objects with the same key are overwritten. [y/N] " answer
[ "${answer}" = "y" ] || { echo "Aborted."; exit 1; }

docker compose --profile maintenance run --rm --no-deps -v "${dir}:/restore:ro" --entrypoint bash storage-backup -c '
set -euo pipefail
restore() {
    local src="$1" bucket="$2"
    if [ -d "/restore/${src}" ]; then
        echo "[storage-restore] /restore/${src} -> s3://${bucket}"
        aws --endpoint-url "${S3_ENDPOINT}" s3 sync "/restore/${src}" "s3://${bucket}" --only-show-errors
    fi
}
for bucket in "${S3_FILES_BUCKET}" "${S3_AVATARS_BUCKET}" "${S3_DOCUMENTS_BUCKET}"; do
    restore "${bucket}" "${bucket}"
done
restore files "${S3_FILES_BUCKET}"
restore avatars "${S3_AVATARS_BUCKET}"
restore documents "${S3_DOCUMENTS_BUCKET}"
echo "[storage-restore] Done."
'

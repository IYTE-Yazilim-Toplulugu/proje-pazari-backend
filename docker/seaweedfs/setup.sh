#!/bin/bash
# One-shot setup for the S3 store: creates the buckets, enables versioning on the files bucket and
# expires temporary uploads after 7 days. Runs with the admin identity; safe to re-run.
set -euo pipefail

aws_s3() { aws --endpoint-url "${S3_ENDPOINT}" "$@"; }

echo "[storage-setup] Waiting for ${S3_ENDPOINT}..."
until curl -fsS "${S3_ENDPOINT}/healthz" >/dev/null 2>&1; do sleep 2; done

for bucket in "${S3_FILES_BUCKET}" "${S3_AVATARS_BUCKET}" "${S3_DOCUMENTS_BUCKET}" "${S3_BACKUPS_BUCKET}"; do
    if aws_s3 s3api head-bucket --bucket "${bucket}" >/dev/null 2>&1; then
        echo "[storage-setup] Bucket exists: ${bucket}"
    else
        aws_s3 s3api create-bucket --bucket "${bucket}" >/dev/null
        echo "[storage-setup] Created bucket: ${bucket}"
    fi
done

aws_s3 s3api put-bucket-versioning --bucket "${S3_FILES_BUCKET}" \
    --versioning-configuration Status=Enabled
aws_s3 s3api put-bucket-lifecycle-configuration --bucket "${S3_FILES_BUCKET}" \
    --lifecycle-configuration '{"Rules":[{"ID":"expire-temp","Filter":{"Prefix":"temp/"},"Status":"Enabled","Expiration":{"Days":7}}]}'

# Public read access for avatars is granted by the "anonymous" identity in entrypoint.sh.
echo "[storage-setup] Done."

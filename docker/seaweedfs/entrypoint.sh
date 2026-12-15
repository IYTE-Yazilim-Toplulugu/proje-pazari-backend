#!/bin/sh
# Starts SeaweedFS with an S3 gateway. Identities are generated from the environment so that no
# secret is stored in the repository:
#   - admin: full access, used only by the setup and backup containers
#   - app:   read/write/list limited to the application's buckets
#   - anonymous: read-only on the avatars bucket (public profile pictures)
set -eu

: "${S3_ADMIN_ACCESS_KEY:?S3_ADMIN_ACCESS_KEY is required}"
: "${S3_ADMIN_SECRET_KEY:?S3_ADMIN_SECRET_KEY is required}"
: "${S3_APP_ACCESS_KEY:?S3_APP_ACCESS_KEY is required}"
: "${S3_APP_SECRET_KEY:?S3_APP_SECRET_KEY is required}"
FILES="${S3_FILES_BUCKET:-proje-pazari-files}"
AVATARS="${S3_AVATARS_BUCKET:-proje-pazari-avatars}"
DOCUMENTS="${S3_DOCUMENTS_BUCKET:-proje-pazari-documents}"
BACKUPS="${S3_BACKUPS_BUCKET:-proje-pazari-backups}"

app_actions=""
for b in "$FILES" "$AVATARS" "$DOCUMENTS" "$BACKUPS"; do
    app_actions="${app_actions}\"Read:$b\", \"Write:$b\", \"List:$b\", "
done

umask 077
cat > /tmp/s3.json <<JSON
{
  "identities": [
    {
      "name": "admin",
      "credentials": [{"accessKey": "${S3_ADMIN_ACCESS_KEY}", "secretKey": "${S3_ADMIN_SECRET_KEY}"}],
      "actions": ["Admin", "Read", "List", "Tagging", "Write"]
    },
    {
      "name": "app",
      "credentials": [{"accessKey": "${S3_APP_ACCESS_KEY}", "secretKey": "${S3_APP_SECRET_KEY}"}],
      "actions": [${app_actions%, }]
    },
    {
      "name": "anonymous",
      "actions": ["Read:${AVATARS}"]
    }
  ]
}
JSON

# Every bucket is a collection with its own volumes. With the default 30 GB volume size a small
# disk runs out of volume slots after a few buckets ("No writable volumes"), so volumes are kept
# small and their count is derived from free disk space (-volume.max=0).
exec weed server -dir=/data -s3 -s3.port=8333 -s3.config=/tmp/s3.json -metricsPort=9327 \
    -volume.max=0 -master.volumeSizeLimitMB="${S3_VOLUME_SIZE_LIMIT_MB:-1024}"

# File Storage

Uploaded files (profile pictures, project attachments, documents) are stored in an S3-compatible
object store.

## Why SeaweedFS

MinIO, which this project used before, no longer publishes server or `mc` client images
(`minio/minio`, `quay.io/minio/minio` and `minio/mc` cannot be pulled any more). The application
only uses standard S3 operations (buckets, put/get/stat/delete/list, presigned URLs), so the server
was replaced by [SeaweedFS](https://github.com/seaweedfs/seaweedfs) (Apache-2.0) and the code was
left unchanged: `MinioStorageAdapter` and the `minio.*` settings are the **client** side (MinIO's
Java SDK speaks plain S3). `MinioStorageAdapterIntegrationTest` runs against the same SeaweedFS
image and entrypoint as docker-compose.

## Services (docker-compose)

| Service | Image | Role |
|---|---|---|
| `object-storage` | `chrislusf/seaweedfs:4.58` | S3 API on port 8333 (host: `127.0.0.1:9002`), metrics on 9327 |
| `storage-setup` | `amazon/aws-cli:2.44.0` | One-shot: buckets, versioning on files, `temp/` expires after 7 days |
| `storage-backup` | `amazon/aws-cli:2.44.0` | `maintenance` profile: copies buckets to `./backups/object-storage/<timestamp>` |
| `storage-backup-scheduler` | `amazon/aws-cli:2.44.0` | `maintenance` profile: runs the backup every `BACKUP_INTERVAL_SECONDS` (default 86400) |

## Access control

`docker/seaweedfs/entrypoint.sh` writes SeaweedFS's identity file from the environment at start-up,
so no key is stored in the repository:

| Identity | Keys | Permissions |
|---|---|---|
| admin | `S3_ADMIN_ACCESS_KEY` / `S3_ADMIN_SECRET_KEY` | everything; used only by setup and backup containers |
| app | `S3_APP_ACCESS_KEY` / `S3_APP_SECRET_KEY` | read/write/list on the four application buckets only |
| anonymous | – | read on the avatars bucket (public profile pictures) |

The application receives the app keys as `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY`.

## Buckets

| Bucket | Access | Content |
|---|---|---|
| `proje-pazari-files` | private, versioned | attachments, `temp/` uploads (expire after 7 days) |
| `proje-pazari-avatars` | public read | `users/{userId}/avatar-{ULID}.{ext}` |
| `proje-pazari-documents` | private | project documents |
| `proje-pazari-backups` | private | reserved for backups |

Names can be changed with `S3_FILES_BUCKET`, `S3_AVATARS_BUCKET`, `S3_DOCUMENTS_BUCKET` and
`S3_BACKUPS_BUCKET`.

## Download links (public URL)

`GET /api/v1/files/...` redirects to a presigned URL. A URL signed for the internal address
(`http://object-storage:8333`) cannot be opened by browsers, so production sets `S3_PUBLIC_URL`
(passed to the app as `MINIO_PUBLIC_URL`) to a public origin that the reverse proxy forwards to
the object store, for example with Caddy:

```caddyfile
files.{$SITE_DOMAIN} {
    reverse_proxy 127.0.0.1:9002
}
```

Caddy passes the original `Host` header through, which the S3 signature covers, so the proxy must
not rewrite it. Set the frontend's `NEXT_PUBLIC_FILES_ORIGIN` to the same origin so its
Content-Security-Policy allows the images. TODO(insan): create the DNS record for the files
subdomain on the server.

## Backup and restore

```bash
# one-off backup
docker compose --profile maintenance run --rm storage-backup
# recurring backups
docker compose --profile maintenance up -d storage-backup-scheduler
# restore (asks for confirmation; re-running only copies missing objects)
scripts/restore-object-storage.sh backups/object-storage/<timestamp>
```

Backups stay on the same server. TODO(insan): copy `./backups` to an off-site location.

## Moving existing MinIO data (one-time, production)

The old `minio_data` volume uses MinIO's on-disk format, which SeaweedFS cannot read. Move the
objects through a backup. The old MinIO image is still in the server's local Docker cache as long
as it is not pruned, so do step 1 **before** pulling the new compose file.

1. On the currently deployed version, mirror the buckets:
   `docker compose --profile maintenance up minio-backup`
   (writes `./backups/minio/<timestamp>/{files,avatars,documents}`). Check that the file counts
   match what you expect.
2. Deploy the new version with the `S3_*` keys set in `.env` (see `.env.example`).
   `storage-setup` creates the buckets.
3. Restore: `scripts/restore-object-storage.sh backups/minio/<timestamp>`
   (the script recognises the old `files/avatars/documents` layout).
4. Open a profile picture and a project attachment in the browser to confirm.
5. After a successful check, the old volume can be removed: `docker volume rm <project>_minio_data`.

## Troubleshooting

- Setup logs: `docker compose logs storage-setup`; re-run with `docker compose up storage-setup`.
- `No writable volumes and no free volumes left` in `object-storage` logs: the disk is (nearly) full.
  SeaweedFS reserves space per bucket in volumes of `S3_VOLUME_SIZE_LIMIT_MB` (default 1024 MB).
- Metrics: Prometheus job `object-storage`; alerts in `docker/prometheus/alerts.yml`.

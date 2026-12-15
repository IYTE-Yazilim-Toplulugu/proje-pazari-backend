# Proje Pazarı: `dev` → `main` sürüm kontrol listesi (WP12)

Sürümü insan yapar. Bu liste, 15.12.2026'da açılan PR'lar `dev`'e merge edildikten sonra kullanılmak üzere hazırlandı. PR açma, merge ve deploy adımlarının hiçbiri otomatik değil.

## 0. Merge sırası (dev'e)

Bazı PR'lar birbirine bağlı ve bir kısmı bir öncekinin dalından açıldı (taban dal PR'da yazıyor). Bir taban dal merge edilince GitHub sonraki PR'ı otomatik olarak `dev`'e yeniden hedefler.

Frontend (proje-pazari):

> **CI notu:** FE `dev`'de CI workflow'u yok, onu #123 ekliyor. #123 dışındaki FE PR'larında bu yüzden henüz hiç kontrol koşmadı. #123 merge edilince diğerleri `dev`'e yeniden hedeflenir ve CI koşar. Bütün FE PR'larının birleşik hali yerelde lint, tsc, 283 jest testi ve `next build`'den geçti.

1. #123 WP0 (CI, tek lockfile). Diğer FE PR'larının çoğu bunun üzerinde.
2. #124 rotalar → #127 CSP
3. #126 API tipleri → #130 → #131 → #132 (proje CRUD), #133 (admin), #136 (şikâyet butonu), #135 (httpOnly refresh)
4. #125 KVKK kayıt onayı → #134 yasal sayfalar i18n
5. #128 bağımlılık açıkları, #137 test klasörü ve erişilebilirlik
6. #129 profil fotoğrafı (dev tabanlı; #127 ile `next.config.ts`'te çakışır, sonraki rebase edilir)

Backend (proje-pazari-backend):

> **CI notu:** #181 dışındaki BE PR'larında `Build & Test` kırmızı. 1143 testten tek düşen `MinioStorageAdapterIntegrationTest`, çünkü MinIO imajı artık hiçbir registry'den çekilemiyor. Aynı test `dev`'de de düşer. Bu testi #181 SeaweedFS ile değiştiriyor. Bu yüzden önce 1. zinciri merge edin (#179 → #180 → #181; ilk ikisi aynı sebeple kırmızı). Ardından diğer dallara `dev`'i merge edip (rebase ya da force-push değil) CI'ı yeniden çalıştırın.

1. #179 mail → #180 compose sertleştirme → #181 SeaweedFS → #187 herkese açık depolama URL'si
2. #177 güvenilir proxy → #186 rate limit kapsamı
3. #183 actuator/swagger/CORS/dosyalar. **#180 ile aynı anda ya da ondan sonra** merge edilmeli (healthcheck).
4. #182 KVKK rıza → #184 silme/dışa aktarma, #185 kullanıcı şikâyeti. #178 arama indeksleme **#182'den sonra** gelmeli: #182 Flyway V7'yi, #178 V8'i ekliyor. V8 önce uygulanırsa Flyway V7'yi reddeder.
5. #193 refresh gövdede, #188 OpenAPI export, #189 ops belgeleri, #190 Dependabot, #191 kapsam, #192 k6

Birlikte merge edilmesi gereken çiftler (biri tek başına giderse uygulama bozulur):
- BE #182 ↔ FE #125: kayıt onay alanları
- BE #193 ↔ FE #135: refresh gövdede ve httpOnly çerez
- BE #185 ↔ FE #136: kullanıcı şikâyet ucu
- BE #187 ↔ FE #129 ve #127: herkese açık depolama adresi (`S3_PUBLIC_URL` = `NEXT_PUBLIC_FILES_ORIGIN`)

Yerelde bilinen merge çakışmaları (hepsi entegrasyon dalında çözüldü):
- BE `build.gradle` (#178 ↔ #191): Jacoco listesinde komşu satırlar; iki silmenin birleşimi.
- FE `.github/workflows/ci.yml` (#126 ↔ #128): ikisi de `npm ci`'den sonra adım ekliyor; ikisini de tutun.

## 1. Sürümden önce (staging)

- [ ] `dev`'deki tüm PR'lardan sonra BE PR Validation ve FE CI yeşil.
- [ ] Staging `.env` yeni değişkenlerle dolduruldu (`.env.example`'a bakın):
  - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` (SMTP sağlayıcısı: TODO(insan))
  - `REDIS_PASSWORD`, `GF_SECURITY_ADMIN_PASSWORD`, `PGADMIN_DEFAULT_EMAIL`/`PASSWORD`
  - `S3_ADMIN_ACCESS_KEY`/`SECRET`, `S3_APP_ACCESS_KEY`/`SECRET`, `S3_PUBLIC_URL`
  - `TRUSTED_PROXIES` (reverse proxy'nin app'e bağlandığı adres; varsayılan `172.16.0.0/12`)
  - `CORS_ALLOWED_ORIGINS` (gerekirse), `MANAGEMENT_PORT` (varsayılan 8081)
  - Frontend build argümanları: `NEXT_PUBLIC_API_BASE_URL`, `NEXT_PUBLIC_FILES_ORIGIN`. `NEXT_PUBLIC_API_BASE_URL` herkese açık API adresi olmalı (`localhost` ya da yalnızca tarayıcının ulaşabildiği bir adres olmamalı), çünkü FE sunucusu da (server action'lar) bu adrese istek atıyor.
  - `APP_LEGAL_PRIVACY_VERSION`, `APP_LEGAL_TERMS_VERSION`: varsayılan `2026-12-draft`. Kesinleşen KVKK metinlerinin sürümüyle değiştirilir (TODO(insan): aydınlatma metni ve kullanım koşulları hukuk onaylı olmalı, FE `/privacy` ve `/terms` sayfaları güncellenmeli).
- [ ] Reverse proxy (Caddy örneği: `deployment/caddy/`), DNS ve TLS; depolama için `files.` alt alanı (STORAGE.md).
- [ ] SMTP: sağlayıcı STARTTLS desteklemeli (uygulamada zorunlu). Gönderen alan adı için SPF, DKIM ve DMARC kayıtları (TODO(insan)).
- [ ] FE deploy pipeline'ı (TODO(insan): repoda FE için CD yok; imaj `Dockerfile` ile, build argümanları yukarıda).
- [ ] GitHub: `dev` ve `main` için zorunlu kontroller (BE `CI Gate`, FE `CI`) branch protection'a eklenir. FE E2E için `TEST_USER_EMAIL` ve `TEST_USER_PASSWORD` secret'ları tanımlanır (`.github/workflows/e2e.yml`).
- [ ] Sunucu diski izleniyor: Elasticsearch disk %90'ı geçince shard atamayı durdurur ve indeksleme 503 ile düşer.
- [ ] Prometheus app hedefi `app:8081` (yönetim portu), depolama hedefi `object-storage:9327`.
- [ ] Smoke testi (bölüm 4) staging'de yeşil.
- [ ] k6 `load/k6/browse.js` staging'de koşturuldu; p95 eşikleri ve Hikari havuzu değerlendirildi.

## 2. Production verisi (ilk kez main'e çıkarken)

`main` 9 ay geride. Canlı veritabanı varsa:
- [ ] **Veritabanı yedeği** alındı (`scripts/backup-database.sh`) ve geri yükleme provası yapıldı (`docs/BACKUP.md`).
- [ ] **Flyway V4 baseline** (DEPLOYMENT.md, "Existing database: mandatory explicit V4 baseline"): önce geri yüklenmiş bir kopyada `baseline -baselineVersion=4` ve `validate`, uygulama kopyaya karşı sağlıklı açılıyor; sonra yazmalar durdurulup yeni yedekle production'da aynı adımlar. V5–V8 (V7 `user_consents`, V8 `pending_index` genelleştirmesi) bundan sonra normal migrasyonla uygulanır.
- [ ] **MinIO verisini taşıma** (STORAGE.md, "Moving existing MinIO data"): yeni compose çekilmeden önce eski sürümde `docker compose --profile maintenance up minio-backup`; yeni sürümde `scripts/restore-object-storage.sh backups/minio/<timestamp>`; avatar ve ekin tarayıcıda açıldığı görülür.
- [ ] **Elasticsearch yeniden indeksleme** (eski dokümanlarda e-posta var ve eski projeler hiç indekslenmemiş): `POST /api/v1/admin/elasticsearch/reindex/projects` ve `/users`.
- [ ] Mevcut kullanıcıların rıza kaydı yok. Yeniden onay istenip istenmeyeceği hukukun kararı (TODO(insan)).

## 3. Sürüm

- [ ] `dev` → `main` PR'ı insan tarafından açılır ve gözden geçirilir (BE PR #124 DDD refactor'ının bu sürüme girip girmeyeceği ayrı karar).
- [ ] Prod CD `main`'den deploy eder. Deploy sonrası bölüm 4 production'da (test hesaplarıyla) tekrarlanır.
- [ ] Geri dönüş planı: bir önceki imaj etiketi ve bölüm 2'deki yedekler hazır.

## 4. Smoke testi

`smoke.mjs` (`docs/release/`) tarayıcı ve API adımlarıyla uçtan uca kontrol yapar. Mail doğrulamasını Mailpit üzerinden okuduğu için staging'de SMTP yerine Mailpit kullanılmalı ya da 3. adım elle yapılmalı.

```bash
npm i -D @playwright/test && npx playwright install chromium
FE=https://staging... API=https://staging.../api-origin MAILPIT=http://mailpit:8025 node smoke.mjs
```

Kontroller:
- Dışarıdan görünen sertleştirme: health; prometheus ve OpenAPI dokümanı kapalı; CORS bilinmeyen origin'i reddediyor; query string'deki refresh 400.
- Kayıt: onaysız engelleniyor, onaylı doğrulama adımına geçiyor; doğrulama e-postası geliyor.
- Giriş: refresh çerezi httpOnly ve JS'den okunamıyor.
- Proje: UI'dan oluşturma; projenin aramada görünmesi (BE #176).
- Oturum ve KVKK: refresh gövdeyle; veri dışa aktarma.
- Avatar: yükleme; herkese açık depolama URL'sine yönlendirme ve indirme.
- Gizlilik: herkese açık profil ve proje detayında e-posta yok.
- Şikâyet: kullanıcı şikâyeti kabul, anonim şikâyet ret.
- Oturumlu sayfalarda CSP ihlali yok.
- Silme: proje silme; hesap silme ve silinen hesapla giriş yapılamaması.
- Login rate limit 429.

Smoke testi arka arkaya koşturulacaksa araya bir dakika koyun. Son kontrol login rate limitini dolduruyor (IP başına dakikada 5).

### Yerel prova (15.12.2026): 27/27 geçti

Bütün PR'ların birleştiği haliyle (BE ve FE entegrasyon dalları) tam yığın üzerinde koşturuldu. Çıktı `SMOKE_RESULT.txt`'de. Bu klasördeki dosyalarla tekrarlamak için:

```bash
# BE checkout'unda; overlay'deki frontend build context'i FE checkout'unu gösterecek şekilde düzenlenir
cp docs/release/docker-compose.smoke.yml docker-compose.smoke.local.yml
cp docs/release/smoke.env.example smoke.env   # değerleri doldurun
docker compose -p smoke --env-file smoke.env -f docker-compose.yml -f docker-compose.smoke.local.yml \
  up -d --build postgres redis object-storage storage-setup elasticsearch mailpit app frontend
# FE checkout'unda (Playwright orada kurulu)
cp <BE>/docs/release/smoke.mjs ./smoke.tmp.mjs && node smoke.tmp.mjs
docker compose -p smoke ... down -v   # bittiğinde
```

Provada çıkanlar:
- Uygulama hataları, hepsi düzeltildi:
  - Kapalı `/v3/api-docs` gibi eşleşmeyen yollar 500 dönüyordu, artık 404 (#183).
  - "Projelerim" sayfasındaki "Yeni Proje" butonunun çevirisi eksikti (proje-pazari#131).
  - Kayıtta, hiç var olmayan `welcome.html` şablonuyla ikinci bir mail gönderilmeye çalışılıyor ve her seferinde hata alındığı halde "sent successfully" loglanıyordu. Bu kopya handler silindi; doğrulama maili `EmailVerificationEventHandler`'dan gidiyor (#179).
  - Kullanıcı indekslemesi düşerse yeniden denenmiyordu. Projelerdeki yeniden deneme kuyruğu kullanıcıları da kapsayacak şekilde genişletildi (V8, #178).
- Ortama özgü, overlay'de çözüldü: Mailpit STARTTLS desteklemiyor (prod'da STARTTLS zorunlu kalıyor). FE server action'ları API'ye `NEXT_PUBLIC_API_BASE_URL` ile gidiyor, bu yüzden frontend container'ı bu adrese ulaşabilmeli. Prod'da bu herkese açık API domain'i olmalı, `localhost` olmamalı. Disk %90'ın üstündeyse Elasticsearch shard atamıyor ve indeksleme 503 ile düşüyor. Prod sunucusunda disk izlenmeli.
- ES kesintisinde başarısız olan indekslemeler `pending_index` kuyruğundan dakikada bir, 10 denemeye kadar tekrarlanıyor. Daha uzun bir kesintiden sonra `FAILED` kalan kayıtlar için bölüm 2'deki reindex adımı çalıştırılır.

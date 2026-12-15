# Wallet Backend — Mimari Özeti

> Bu dosya projenin mimarisinin **güncel** özetidir. Mimariyi, modülleri, veri modelini,
> API'yi veya altyapıyı etkileyen her değişiklikte güncellenir (bkz. [Değişiklik geçmişi](#9-değişiklik-geçmişi)).
>
> Son güncelleme: 2026-12-15 (D3: imajların GitHub Container Registry'ye gönderilmesi)
>
> Projeyi ilk kez görenler için çalıştırma ve deneme rehberi: [GETTING_STARTED.md](GETTING_STARTED.md)

## 1. Genel bakış

| | |
|---|---|
| **Mimari tarzı** | Modüler monolit, mikroservise dönüşmeye hazır |
| **Amaç** | Öğrenmek: her adımda tek yeni kavram, adımlar kolaydan zora |
| **Aşama** | 2/3: Business kod devam ediyor. Kullanıcı kaydı, cüzdan, ledger, para transferi ve mutabakat veritabanında; modüller event ile haberleşiyor |
| **Teknoloji** | Java 21, Spring Boot 3.3.5, Spring Data JPA (Hibernate), Spring Modulith 1.2.5, Micrometer, Maven multi-module |
| **Veritabanı** | PostgreSQL 16 (yerelde `compose.yaml`, host portu 5433), Docker olmadan H2 (`h2` profili) |
| **Migration** | Flyway, modül başına ayrı şema ve ayrı geçmiş tablosu |
| **İstemci** | Frontend `http://localhost:3000` (CORS ile izinli) |

Tek bir uygulama olarak deploy edilir. İçeride her modül ileride ayrı bir servis olacakmış gibi izole tutulur.

## 2. Modüller

```mermaid
graph TD
    app[app<br/>bootstrap] --> user
    app --> wallet
    app --> admin
    wallet[wallet-module<br/>cüzdan + ledger] -->|UserApi| user[user-module<br/>kullanıcı]
    user -.->|UserRegistered event| wallet
    user --> common[common<br/>altyapı]
    wallet --> common
    admin[admin-module<br/>yönetim] --> common
```

Düz ok = kod bağımlılığı (çağrı), kesikli ok = event. User modülü wallet'ı tanımaz; wallet onun event'ini dinler.

| Maven modülü | Kök paket | Public API | DB şeması | Durum | İleride |
|---|---|---|---|---|---|
| `common` | `com.wallet.common` | Tümü (OPEN modül) | yok | Hazır | Ortak kütüphane |
| `user-module` | `com.wallet.user` | `UserApi`, `UserSummary`, event: `UserRegistered` | `users` | Kayıt + okuma (JPA) | user-service |
| `wallet-module` | `com.wallet.wallet` | Henüz yok | `wallet` | Cüzdan, ledger, transfer, mutabakat | wallet-service |
| `admin-module` | `com.wallet.admin` | Henüz yok | Henüz yok | Boş | admin-service |
| `app` | `com.wallet` | — | — | Hazır | Kaldırılacak |

**common içeriği:** `ApiResponse` (standart yanıt), `BusinessException` + `GlobalExceptionHandler`, `CorsConfig`, `AsyncConfig` (`@EnableAsync`), `SchedulingConfig` (`@EnableScheduling`), `ModuleMigration` + `ModuleMigrationsConfig`, `logging` paketi (`CorrelationIdFilter`, `MdcTaskDecorator`).

## 3. Modül kuralları

1. **Public API kök pakette, implementasyon `internal` altında.** Üst seviye modüllere (feature) göre, modülün içi katmanlara göre ayrılır. Her modül aynı şablonu izler (ihtiyaç olmayan paket oluşturulmaz):
   ```
   com.wallet.<modül>          public API: XxxApi, XxxSummary, event'ler
   └── internal
       ├── config              modül konfigürasyonu (ModuleMigration bean'i)
       ├── consumer            event dinleyicileri (@ApplicationModuleListener)
       ├── controller          REST controller'lar
       ├── dto                 istek/yanıt nesneleri
       ├── entity              JPA entity'leri
       ├── enums               enum'lar
       ├── exception           BusinessException'dan türeyen hatalar
       ├── mapper              entity ↔ DTO dönüşümleri (XxxMapper)
       ├── repository          Spring Data repository'leri
       ├── scheduler           zamanlanmış job'lar (@Scheduled)
       └── service             servis interface'leri ve yardımcılar
           └── impl            servis implementasyonları (XxxServiceImpl)
   ```
   - Katmanlar arası erişim gerektiği için `internal` sınıflarının çoğu `public`'tir. Başka modüllerin bunlara erişmesini derleyici değil **`ModularityTest`** engeller. `XxxServiceImpl`, controller, consumer, scheduler ve config sınıfları package-private kalır.
   - JPA entity'leri modül dışına çıkmaz; dışarıya `UserSummary` gibi bir record verilir.
   - Entity ↔ DTO dönüşümleri `mapper` paketindeki `XxxMapper` sınıfında toplanır; servislerde dönüşüm kodu yazılmaz.
   - Servisler **interface + `Impl`** olarak yazılır (`service/UserService` / `service/impl/UserServiceImpl`). Metot imzaları ve sözleşme (ne yapar, hangi hatayı fırlatır) interface'in Javadoc'unda; uygulama detayı Impl'de.
   - Controller'lar, consumer'lar ve scheduler'lar ince tutulur, sadece servis interface'ini çağırır; iş mantığı serviste olur.
   - User modülünde iki servis katmanı var: `UserApi` (public, diğer modüller için) ve onu genişleten `UserService` (internal, ör. `register`).
2. **Modüller arası erişim sadece public API ile olur.** Örnek: wallet, kullanıcı adını `UserApi.currentUser()` ile alır.
3. **İzin verilen bağımlılıklar** `package-info.java` içindeki `@ApplicationModule(allowedDependencies = ...)` ile tanımlıdır. Wallet modülü şu an sadece `user` ve `common`'a erişebilir.
4. **Döngüsel bağımlılık yasak.** İki modülün birbirini çağırması gerekiyorsa biri event yayınlar.
5. **Yan etkiler event ile yayılır.** `ApplicationEventPublisher` ile yayınlanır, `@ApplicationModuleListener` ile dinlenir.
   - Event'ler geçmiş zamanla adlandırılır (`UserRegistered`), yayınlayan modülün kök paketinde durur, sadece basit veri taşır (entity değil).
   - Dinleyici yayınlayan transaction **commit olduktan sonra**, **ayrı thread'de** ve **kendi transaction'ında** çalışır. Sonuç eventual consistency: kısa bir an "kullanıcı var, cüzdanı yok" olabilir.
   - Dinleyiciler **idempotent** yazılır (aynı event iki kez gelirse sonuç değişmez).
   - Bilinen eksik: Dinleyici hata verirse veya uygulama o an kapanırsa event kaybolur. Adım 2.8'de (outbox) çözülecek.

   | Event | Yayınlayan | Dinleyen | Etki |
   |---|---|---|---|
   | `UserRegistered(userId, fullName)` | user (`POST /api/users`) | wallet (`consumer/UserRegisteredListener` → `WalletService.openWalletFor`) | 0 bakiyeli TRY cüzdan açılır |
6. **Gözlemlenebilirlik (log + metrik).**
   - Her isteğe bir **correlation ID** verilir (`X-Correlation-Id` başlığı; istemci göndermezse UUID üretilir, güvensiz değer reddedilir). MDC'ye konur, her log satırında `[cid=...]` olarak görünür ve yanıt başlığında döner.
   - MDC thread'e bağlıdır: `MdcTaskDecorator` ID'yi `@Async` thread'lerine (event dinleyicileri) taşır; zamanlanmış job'lar kendi ID'sini verir (`job-reconciliation-...`).
   - İş kuralı hataları `WARN` (tek satır), beklenmeyen hatalar `ERROR` (stack trace ile) loglanır.
   - İş metrikleri modüllerin kendisinde Micrometer ile üretilir; `/actuator/metrics` üzerinden okunur. Etiket değerleri sınırlı kümeden gelir (kullanıcı ID'si, tutar etiket yapılmaz).

   | Metrik | Tür | Etiket | Anlamı |
   |---|---|---|---|
   | `wallet.transfers` | Counter | `outcome` (`success` / `replayed` / hata kodu) | Transfer denemeleri, sonuca göre |
   | `wallet.reconciliation.runs` | Counter | — | Mutabakat çalışma sayısı |
   | `wallet.reconciliation.mismatches` | Gauge | — | Son mutabakatta bulunan tutarsızlık sayısı (alarm için) |
   | `http.server.requests` | Timer | `uri`, `method`, `status` | Spring Boot'un otomatik endpoint süre/sayı metriği |
7. **Denetim iki katmanlı.** Maven bağımlılıkları derleme anında, `ModularityTest` test anında kontrol eder. İhlalde build kırılır.

## 4. Veri

- Her modül kendi şemasına sahiptir: `users`, `wallet`.
- Migration'lar `<modül>/src/main/resources/db/migration/<modül>/` altında, `V<n>__<açıklama>.sql` formatında tutulur. Çalışmış bir migration asla değiştirilmez; değişiklik yeni bir dosyayla yapılır.
- **Şemalar arası foreign key, join veya doğrudan SQL erişimi yoktur.** Başka modülün verisine referans sadece ID kolonu ile verilir (ör. `wallet.wallets.user_id`). Entity'de de `@ManyToOne` değil düz `Long userId` alanı kullanılır. İki modülün verisi Java'da birleştirilir (ör. `WalletMapper`: cüzdan + `UserApi`'den gelen kullanıcı adı). `WalletModuleTests` şemalar arası foreign key olmadığını doğrular.
- Aynı şema içindeki tablolar arasında foreign key serbesttir (ör. `wallet_transactions.wallet_id → wallets.id`).
- Spring Boot'un varsayılan Flyway'i kapalıdır. Migration'ları `ModuleMigrationsConfig` çalıştırır ve JPA bu migration'lar bittikten sonra başlar.
- **Tabloları Flyway oluşturur, Hibernate oluşturmaz** (`ddl-auto: validate`). Hibernate sadece entity ile tablonun uyumunu kontrol eder; uyumsuzsa uygulama açılmaz.
- Veri erişimi: Spring Data JPA repository'leri. Çalışan SQL'ler `org.hibernate.SQL` log'unda görünür.
- Para tutarları `numeric(19,2)` / `BigDecimal`; asla `double`.
- **Ledger kuralı:** Her bakiye değişikliği `wallet_transactions`'a bir satır yazar; bakiye = hareketlerin toplamı. Ledger satırları güncellenmez/silinmez.
- **Transfer tutarlılığı:** Transfer tek bir DB transaction'ıdır (`@Transactional`): iki bakiye + iki ledger satırı ya birlikte kaydedilir ya hiç. Eşzamanlı transferlere karşı iki cüzdan satır kilidiyle (`PESSIMISTIC_WRITE`, `select ... for update`) ve deadlock'u önlemek için **her zaman küçük ID'den büyüğe** sırayla kilitlenir. Kilitlemeden önce sadece ID'ler okunur ki kilitli okumada güncel bakiye gelsin.
- **Idempotency:** Her transfer isteği `Idempotency-Key` başlığı taşır. Anahtar, istek gövdesinin SHA-256 parmak izi ve transfer ID'si `transfer_idempotency_keys` tablosuna **transferle aynı transaction'da**, para hareket etmeden önce yazılır. Aynı anahtar + aynı istek tekrar gelirse para gönderilmez, ilk transferin yanıtı ledger'dan üretilip döner. Aynı anahtar + farklı istek reddedilir. Aynı anda gelen kopyaları `(user_id, idempotency_key)` unique kısıtı ayırır: biri anahtarı yazar, diğerleri onun commit'ini bekler ve 409 alır. Reddedilen transferde anahtar da rollback olur, tekrar kullanılabilir.
- **Mutabakat:** `ReconciliationJob` (`wallet.reconciliation.cron`) iki kuralı veritabanında doğrular: (1) her cüzdanın bakiyesi = hareketlerinin toplamı, (2) her transferin tam 2 bacağı var ve toplamları 0. Tutarsızlıkta ERROR loglar ve rapor döner; veriyi düzeltmez. Kontrol 1 tek sorguda yapılır ki bakiye ve toplam aynı anın görüntüsünden okunsun.
- **Tasarım kararı:** Bakiye ile işlem kaydı aynı transaction'da atomik değişmelidir. Bu yüzden *transaction* ayrı bir modül değil, wallet modülünün içindedir.

**Tablolar:**

| Tablo | Modül | Kolonlar | Not |
|---|---|---|---|
| `users.users` | user | `id` (identity), `full_name`, `email` (unique, küçük harfe çevrilerek saklanır), `created_at` | Demo kullanıcılar: id=1 Ahmet Yılmaz, id=2 Mehmet Kaya |
| `wallet.wallets` | wallet | `id`, `user_id` (unique, FK yok), `wallet_number` (unique), `balance`, `currency`, `created_at` | Kullanıcı başına tek cüzdan; yeni kullanıcıya event ile otomatik açılır (numara rastgele üretilir, gerçek IBAN değil). Demo cüzdanlar: Ahmet, Mehmet |
| `wallet.transfer_idempotency_keys` | wallet | `id`, `user_id`, `idempotency_key` (≤64), `request_fingerprint` (SHA-256 hex), `transfer_id`, `created_at` | Unique `(user_id, idempotency_key)`. Sadece başarılı transferler yazılır; satırlar şimdilik silinmez |
| `wallet.wallet_transactions` | wallet | `id`, `wallet_id` (FK → wallets), `transfer_id` (uuid, iki bacağı bağlar), `type` (`OPENING`/`TRANSFER_OUT`/`TRANSFER_IN`), `amount` (işaretli), `balance_after`, `description`, `counterparty_wallet_id`, `created_at` | Ledger. Index: `(wallet_id, created_at)` |

## 5. API

| Metot | Yol | Modül | Açıklama | Durum |
|---|---|---|---|---|
| GET | `/api/wallet` | wallet | Kullanıcının cüzdan özeti ve son 20 hareketi | DB'den. Cüzdan yoksa 404 `WALLET_NOT_FOUND` |
| POST | `/api/wallet/transfers` | wallet | Giriş yapmış kullanıcıdan başka cüzdana transfer. Başlık: `Idempotency-Key` (zorunlu, ≤64 karakter, her yeni transfer için yeni değer). Gövde: `toWalletNumber`, `amount`, `description?`. Yanıt `ApiResponse<TransferResponse>`; aynı anahtarla tekrar gelirse aynı yanıt | Hazır |
| POST | `/api/users` | user | Kullanıcı kaydı. Gövde: `fullName`, `email`. 201 + `ApiResponse<UserSummary>`. Cüzdan event ile asenkron açılır | Hazır |
| POST | `/api/admin/reconciliation` | wallet | Mutabakatı elle çalıştırır, `ApiResponse<ReconciliationReport>` döner (`consistent`, `balanceMismatches`, `transferMismatches`). Kimlik doğrulama gelince sadece yöneticiler | Hazır |
| GET | `/actuator/health` | app | Sağlık kontrolü | Hazır |
| GET | `/actuator/metrics`, `/actuator/metrics/{ad}?tag=k:v` | app | Metrik listesi ve değerleri | Hazır |

Tüm yanıtlarda `X-Correlation-Id` başlığı döner; istemci aynı başlıkla kendi ID'sini gönderebilir.

**Hata yanıtı formatı** (`ApiResponse`):
```json
{ "success": false, "code": "NOT_FOUND", "message": "Kaynak bulunamadı", "data": null, "timestamp": "..." }
```

`BusinessException` beklenen iş kuralı hatasıdır, mesajı istemciye gösterilir. `GlobalExceptionHandler` tüm exception'ları yakalayıp bu formata çevirir; beklenmeyen hataların detayı sadece loga yazılır.

| Durum | Kod | Ne zaman |
|---|---|---|
| 400 | `VALIDATION_ERROR` | `@Valid` başarısız, `data` alan hatalarını içerir |
| 400 | `MALFORMED_REQUEST` | Bozuk JSON / yanlış tip |
| 400 | `IDEMPOTENCY_KEY_REQUIRED` / `IDEMPOTENCY_KEY_INVALID` | Transferde `Idempotency-Key` yok / 64 karakterden uzun |
| 404 | `NOT_FOUND` | Bilinmeyen yol |
| 404 | `WALLET_NOT_FOUND` | Kullanıcının cüzdanı yok |
| 404 | `RECEIVER_WALLET_NOT_FOUND` | Transferde alıcı cüzdan yok |
| 409 | `EMAIL_ALREADY_REGISTERED` | Aynı e-postayla kayıtlı kullanıcı var |
| 409 | `IDEMPOTENCY_KEY_IN_PROGRESS` | Aynı anahtarla başka bir transfer şu an işleniyor (aynı anda gelen kopya) |
| 422 | `IDEMPOTENCY_KEY_REUSED` | Anahtar daha önce farklı bir transfer isteğiyle kullanılmış |
| 422 | `INSUFFICIENT_BALANCE` / `SAME_WALLET_TRANSFER` / `CURRENCY_MISMATCH` | Transfer iş kuralı ihlali |
| 500 | `INTERNAL_ERROR` | Beklenmeyen hata. Detay sadece loga yazılır |

> Not: `GET /api/wallet` geriye uyumluluk için `ApiResponse` ile sarılmadan doğrudan DTO döner.

**Kimlik doğrulama:** Henüz yok. `UserApi.currentUser()` veritabanındaki demo kullanıcıyı (id=1) döner.

## 6. Konfigürasyon ve çalıştırma

| Ayar | Ortam değişkeni | Varsayılan |
|---|---|---|
| DB URL | `DB_URL` | `jdbc:postgresql://localhost:5433/wallet` (Docker; 5432 yerel PostgreSQL servisinde) |
| DB kullanıcı / şifre | `DB_USERNAME` / `DB_PASSWORD` | `wallet` / `wallet` |
| CORS origin'leri | `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` |
| Log formatı | — | `logging.pattern.level`: seviye + `[cid=...]` |
| Açık actuator endpoint'leri | — | `health`, `info`, `metrics` |
| Mutabakat zamanlaması | `RECONCILIATION_CRON` | `0 */5 * * * *` (5 dakikada bir; `-` kapatır) |

- `run_spring.bat`: PostgreSQL ile çalıştırır (önce `docker compose up -d`).
- `run_spring.bat h2`: Docker olmadan, bellek içi H2 ile çalıştırır.
- Migration'lar build sırasında değil, **uygulama açılırken** çalışır.

**Container (D1):**

- `Dockerfile` iki aşamalı: `maven:3.9-eclipse-temurin-21` ile `mvn package -DskipTests` (Maven önbelleği BuildKit cache mount'ta), sonra `eclipse-temurin:21-jre` üzerinde sadece `app/target/wallet-backend.jar`. Uygulama root olmayan `wallet` kullanıcısıyla, `-XX:MaxRAMPercentage=75` ile çalışır. Testler imaj build'inde çalışmaz (CI'a, D2).
- `compose.yaml` içindeki `backend` servisi `app` profilinde: `docker compose up -d` sadece PostgreSQL'i açar (IDE ile geliştirme bozulmaz), `docker compose --profile app up -d --build` backend'i de açar.
- Container içinden DB'ye `DB_URL=jdbc:postgresql://postgres:5432/wallet` ile gidilir (servis adı + container içi port). Host portu `BACKEND_PORT` ile değişir (varsayılan 8080).
- Backend, compose'un kendi ağına ek olarak sabit isimli `wallet-net` ağına da bağlanır. Frontend'in ayrı compose'u bu ağa `external` olarak katılır ve backend'e `http://backend:8080` ile ulaşır. Ağı backend oluşturduğu için önce backend kaldırılır.
- `.dockerignore`: `target`, `.git`, `.idea`, `docs`, `postman` build context'e gönderilmez.

## 7. Test

| Test | Ne doğrular |
|---|---|
| `ModularityTest` | Modül sınırları ve döngü yokluğu. Ayrıca `app/target/spring-modulith-docs` altına diyagram üretir |
| `WalletApplicationTests` | Uygulama açılışı (H2), `/api/wallet`, şema başına migration, hata formatı |
| `UserModuleTests` | `UserApi` verisinin gerçekten veritabanından okunması |
| `UserMapperTest` (user-module) | Entity → DTO dönüşümü. Spring'siz saf birim testi |
| `WalletModuleTests` | Cüzdanın DB'den gelmesi, cüzdan yoksa 404, şemalar arası foreign key olmaması |
| `TransferTests` | Başarılı transfer ve ledger, iş kuralı hataları, validasyon, **20 eşzamanlı transferde bakiyenin bozulmaması** (kilit kaldırılınca bu test başarısız olur) |
| `IdempotencyTests` | Tekrar isteğinde paranın bir kez gitmesi ve aynı yanıt, tutar yazımının (100 / 100.00) aynı sayılması, farklı istekle anahtar tekrarı, reddedilen transferin anahtarı harcamaması, başlık zorunluluğu, **aynı anahtarla 10 eşzamanlı kopyada tek transfer** |
| `ObservabilityTests` | Correlation ID üretimi/yeniden kullanımı/güvensiz değerin reddi, transfer sayaçları (`outcome`), mutabakat gauge'u |
| `MdcTaskDecoratorTest` (common) | MDC'nin başka thread'e kopyalanması ve sonra temizlenmesi |
| `UserRegistrationTests` | Kayıt sonrası cüzdanın event ile açılması (asenkron bekleyerek), e-posta tekrarı, validasyon. `@Transactional` değil, çünkü event commit sonrası çalışır |
| `ReconciliationTests` | Veriyi bilerek bozarak mutabakatın yakaladığını doğrular: ledger'sız bakiye değişikliği, tek bacaklı transfer, endpoint |

Testler `h2` profiliyle çalışır; migration'lar her test çalıştırmasında H2'de sıfırdan uygulanır.

**CI (D2, D3):** `.github/workflows/ci.yml`, `master`'a her push'ta ve her pull request'te GitHub Actions'ta çalışır:

| Job | Ne yapar | Ne zaman |
|---|---|---|
| `build` | Temurin JDK 21 (Maven önbelleğiyle) + `mvn -B install`: derleme ve yukarıdaki tüm testler | Her zaman |
| `docker` | `docker build` (Dockerfile hâlâ derleniyor mu); `master`'a push'ta imajı ghcr.io'ya gönderir | `build` yeşilse (`needs`) |

PR'da GitHub dalın `master` ile birleştirilmiş hâlini test eder. Docker build içinde de `mvn package` çalıştığı için backend iki kez derlenir; `build` job'ının jar'ı artifact olarak aktarılırsa kalkabilir (açık konu).

**Registry (D3):** `docker` job'ı imajı iki etiketle derler: commit SHA'sı (`ghcr.io/ayhanozgurbaris/wallet-backend:<sha>`, hangi koddan geldiği kesin) ve `latest`. Sadece `master`'a **push**'ta (`if: github.event_name == 'push'`) `GITHUB_TOKEN` ile `ghcr.io`'ya giriş yapıp ikisini gönderir; PR'da derler ama göndermez. Job'a özel `permissions: packages: write` verilir. `org.opencontainers.image.source` etiketi paketi repoya bağlar (repo sayfasında **Packages**). Test geçmeyen commit'in imajı `needs: build` sayesinde hiç gönderilmez. Paket, private repodan geldiği için private'tır; çekmek için `docker login ghcr.io` gerekir.

## 8. Yol haritası

Her adımda tek bir yeni kavram; sıralama kolaydan zora. Her adım bir öncekinin araçlarını kullanır (ör. 2.6'daki metrikler 2.9'daki ölçümde, 2.7'deki idempotency 2.8'deki tekrar denemede).

**Proje hedefleri** (projenin olmazsa olmazları):

| # | Hedef | Durum |
|---|---|---|
| H1 | **Double-entry ledger**: her işlem borç/alacak kayıtları olarak yazılır, bakiye bu kayıtlardan türetilir | 🟡 Kısmen: hareket tablosu ve iki bacaklı transfer var; ama bakiye ayrı alanda güncelleniyor, açılış bakiyesinin karşı hesabı yok |
| H2 | **Idempotency**: aynı transfer isteği iki kez gelirse para iki kez gitmez (idempotency key) | ✅ 2.7: transfer endpoint'i `Idempotency-Key` ile; event dinleyicisi de idempotent. Event'lerin tekrar teslimi 2.8'de |
| H3 | **Concurrency**: 100 eşzamanlı istekte bakiye bozulmaz; optimistic ve pessimistic locking karşılaştırılır ve ölçülür | 🟡 Kısmen: pessimistic lock + 20 eşzamanlı istek testi var; optimistic ve ölçüm yok |
| H4 | **Dağıtık işlem**: servisler arası transfer saga ile, event yayını outbox ile; 2PC'nin neden kullanılmadığı açıklanır | ⬜ Yok (event'ler var ama outbox ve saga yok) |
| H5 | **Mutabakat (reconciliation)**: ledger ile bakiyeleri karşılaştırıp tutarsızlığı yakalayan job | ✅ 2.5: zamanlanmış job + elle tetikleme endpoint'i. 2.10'da double-entry kurallarıyla genişleyecek |
| H6 | **Hata senaryoları**: işlem ortasında servisi öldürmek, mesajı iki kez göndermek, veritabanını yavaşlatmak | ⬜ Yok (sadece rollback testleri) |
| H7 | **Gözlemlenebilirlik**: log, metrik, distributed tracing; bir transferin servisler arası yolculuğu izlenebilir | 🟡 Kısmen: 2.6'da correlation ID'li log ve iş metrikleri; distributed tracing 3.3'te |

**Aşama 1 — İskelet** ✅ Multi-module yapı, modül sınırları, şema ayrımı, hata yönetimi.

**Aşama 2 — Business (modüler monolit)** ⏳

| Adım | Konu | Kavram | Hedef | Zorluk | Durum |
|---|---|---|---|---|---|
| 2.1 | User tablosu | JPA, entity, repository, Flyway | — | ★ | ✅ |
| 2.2 | Wallet tablosu | Modüller arası ID referansı (FK yok) | — | ★ | ✅ |
| 2.3 | Para transferi | `@Transactional`, pessimistic lock, ledger | H1, H3 | ★★ | ✅ |
| 2.4 | Kayıtta cüzdan açılması | Modüller arası event, eventual consistency | H4 | ★★ | ✅ |
| — | Ara refactor'ler | Mapper, servis interface + Impl, katman paketleri | — | ★ | ✅ |
| 2.5 | Mutabakat job'u | `@Scheduled`, ledger toplamı ile bakiyenin karşılaştırılması, tutarsızlık raporu | H5 | ★ | ✅ |
| 2.6 | Log ve metrik | Correlation ID'li yapılandırılmış log (MDC), Micrometer metrikleri, actuator | H7 | ★★ | ✅ |
| 2.7 | Transferde idempotency key | `Idempotency-Key` başlığı, tekrar eden isteğe aynı yanıt, aynı anda gelen iki kopya | H2 | ★★ | ✅ |
| 2.8 | Outbox | Event publication registry; event kaybolmaz, tekrar denenir (en az bir kez teslimat) | H4 | ★★★ | ⏭️ Sırada |
| 2.9 | Locking karşılaştırması | Optimistic (`@Version` + retry) vs pessimistic, 100 eşzamanlı istekle ölçüm | H3 | ★★★ | 🔜 |
| 2.10 | Double-entry ledger | Hesaplar, yevmiye kaydı + borç/alacak satırları (toplam = 0), sistem hesapları, bakiyenin kayıtlardan türetilmesi, mevcut verinin taşınması | H1 | ★★★★ | 🔜 |
| 2.11 | Kimlik doğrulama | Spring Security, JWT; "demo kullanıcı id=1" kalkar | — | ★★★ | 🔜 |

**Aşama 3 — Mikroservis** 🔜

| Adım | Konu | Kavram | Hedef | Zorluk |
|---|---|---|---|---|
| 3.1 | user-service'i ayırma | Ayrı uygulama ve veritabanı, `UserApi` → HTTP client, timeout | — | ★★★ |
| 3.2 | Message broker | Outbox'taki event'ler Kafka/RabbitMQ üzerinden; en az bir kez teslimat | H4 | ★★★ |
| 3.3 | Distributed tracing | OpenTelemetry, trace'in HTTP ve mesaj üzerinden taşınması | H7 | ★★★ |
| 3.4 | API Gateway | Spring Cloud Gateway, tek giriş noktası, JWT doğrulama | — | ★★★ |
| 3.5 | Servisler arası transfer (saga) | Orchestration/choreography, telafi (compensation) adımları; 2PC neden yok | H4 | ★★★★★ |
| 3.6 | Hata senaryoları | Servisi işlem ortasında öldürme, mesaj tekrarı, yavaş DB (Testcontainers + Toxiproxy) | H6 | ★★★★★ |

**Deployment hattı** (frontend ile ortak; ayrıntı frontend `docs/ARCHITECTURE.md` §9)

| Adım | Konu | Kavram | Durum |
|---|---|---|---|
| D1 | Docker imajları, backend ve frontend ayrı komutlarla container'da | Multi-stage build, container ağı, ortam değişkeniyle konfigürasyon | ✅ |
| D2 | CI: her push'ta ve PR'da `mvn install` (testler dahil) ve Docker build | GitHub Actions: workflow, job, step, `needs`, önbellek | ✅ |
| D3 | `master`'a gelen her commit'te imajın registry'ye gönderilmesi | GHCR, imaj etiketleme (SHA + `latest`), koşullu adım, job yetkileri | ✅ |
| D4 | Gerçek ortam (VPS / PaaS), HTTPS, secret'lar, health check | Ortamlar, secret yönetimi | 🔜 2.11'den sonra |

**Açık konular:** Saga için ikinci bir para servisi hangisi olacak (ör. ayrı transfer/limit servisi), message broker seçimi (Kafka / RabbitMQ), kimlik doğrulama yöntemi (JWT / OAuth2), kullanıcı başına birden fazla cüzdan / para birimi, 2.10'da bakiye alanı tamamen kalkacak mı yoksa doğrulanmış önbellek olarak mı kalacak, zamanlanmış job'ların çoklu instance'ta tek çalışması (ShedLock), eski idempotency kayıtlarının temizlenmesi (ör. 24 saat sonra silen bir job).

## 9. Değişiklik geçmişi

| Tarih | Değişiklik |
|---|---|
| 2026-11-21 | Tek modüllü yapı modüler monolite çevrildi: `common`, `user`, `wallet`, `admin`, `app` modülleri; Spring Modulith; şema başına Flyway; PostgreSQL compose; H2 profili; hata işleyicide iç hata sızıntısı giderildi. |
| 2026-11-21 | Docker PostgreSQL host portu 5432 → 5433 (yerel PostgreSQL 17 servisiyle çakışma). |
| 2026-11-21 | Adım 2.1: `users.users` tablosu, `User` entity, `UserRepository` (Spring Data JPA); `ddl-auto: validate`. Entity → DTO dönüşümü için `UserMapper`. |
| 2026-11-22 | Adım 2.2: `wallet.wallets` tablosu (user_id ile referans, FK yok), `WalletRepository`, `WalletMapper`, `WALLET_NOT_FOUND`; şemalar arası FK yok testi. |
| 2026-11-22 | Adım 2.3: `wallet_transactions` ledger tablosu, `POST /api/wallet/transfers`, pessimistic lock + sıralı kilitleme, işlem geçmişi ledger'dan; ikinci demo kullanıcı/cüzdan; `MALFORMED_REQUEST`; eşzamanlılık testi. |
| 2026-11-27 | Adım 2.4: `POST /api/users`, `UserRegistered` event'i, wallet'ta `@ApplicationModuleListener` ile otomatik cüzdan; `@EnableAsync`; `EMAIL_ALREADY_REGISTERED`. |
| 2026-11-27 | Refactor: servisler interface + Impl; cüzdan açma mantığı dinleyiciden `WalletService.openWalletFor`'a taşındı; modüllerin `internal` paketi katmanlara ayrıldı. |
| 2026-11-27 | Yol haritası: proje hedefleri H1–H7 eklendi, adımlar kolaydan zora sıralandı. |
| 2026-11-27 | Adım 2.5: mutabakat — `ReconciliationService`, `ReconciliationJob` (`@Scheduled`), `POST /api/admin/reconciliation`, `@EnableScheduling`; `scheduler` paketi şablona eklendi. |
| 2026-11-27 | Doküman yeniden oluşturuldu (önceki kopya commit'lenmeden silinmişti); bundan sonra git'te takip ediliyor. |
| 2026-11-27 | Adım 2.6: correlation ID (`CorrelationIdFilter`, MDC, `X-Correlation-Id`), `MdcTaskDecorator` ile @Async'e taşıma, job ID'si; Micrometer metrikleri (`wallet.transfers`, `wallet.reconciliation.*`), `/actuator/metrics`; iş hataları WARN loglanıyor. |
| 2026-12-05 | `docs/GETTING_STARTED.md` eklendi: yeni gelenler için yapılanlar, çalıştırma, demo verisi ve elle denenebilecek senaryolar. |
| 2026-12-05 | Adım 2.7: transferde zorunlu `Idempotency-Key` başlığı, `transfer_idempotency_keys` tablosu (V5), tekrar isteğe aynı yanıt, `IDEMPOTENCY_KEY_*` hata kodları, `replayed` metrik sonucu, `IdempotencyTests`. |
| 2026-12-12 | D1: iki aşamalı `Dockerfile`, `.dockerignore`, compose'a `app` profilli `backend` servisi ve frontend ile ortak `wallet-net` ağı; yol haritasına deployment hattı (D1–D4) eklendi. |
| 2026-12-15 | D2: GitHub Actions CI (`.github/workflows/ci.yml`): `build` (JDK 21, `mvn -B install`) ve ona bağlı `docker` job'ı; push (`master`) ve pull request'te. |
| 2026-12-15 | D3: CI'daki `docker` job'ı `master`'a push'ta imajı `ghcr.io/ayhanozgurbaris/wallet-backend` olarak SHA ve `latest` etiketleriyle gönderiyor (`GITHUB_TOKEN`, `packages: write`, repo bağlantı etiketi); PR'da gönderme atlanıyor. |

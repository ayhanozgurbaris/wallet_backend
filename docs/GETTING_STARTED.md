# Wallet Backend: Projeye Giriş ve Deneme Rehberi

> Projeyi ilk kez görenler için: ne yapıldı, nasıl çalıştırılır, neler denenebilir.
> Mimarinin ayrıntıları (kurallar, tablolar, yol haritası) [ARCHITECTURE.md](ARCHITECTURE.md) dosyasında.
>
> Son güncelleme: 2026-12-15 (D3: imaj registry'de)

## 1. Bu proje nedir?

Basit bir **dijital cüzdan** backend'i. Kullanıcılar kayıt olur, her kullanıcıya otomatik bir cüzdan açılır ve cüzdanlar arasında para transferi yapılır. Sistem her işlemi kayıt altına alır ve bakiyelerin bu kayıtlarla tutarlı olduğunu düzenli olarak kontrol eder.

Projenin asıl amacı **öğrenmek**. Her adımda tek bir yeni kavram eklenir, adımlar kolaydan zora sıralanır. Hedef, ileride mikroservislere bölünecek bir sistemi önce tek uygulama içinde doğru sınırlarla kurmak (**modüler monolit**).

**Teknolojiler:** Java 21, Spring Boot 3.3, Spring Data JPA, Spring Modulith, Flyway, PostgreSQL 16 (Docker), H2 (Docker'sız çalışma ve testler), Micrometer.

## 2. Şu ana kadar neler yapıldı?

| Adım | Ne eklendi | Öğrenilen kavram |
|---|---|---|
| 1 | Proje modüllere bölündü, her modülün kendi veritabanı şeması var | Modüler monolit, modül sınırlarının testle korunması |
| 2.1 | Kullanıcı tablosu | JPA entity, repository, Flyway migration |
| 2.2 | Cüzdan tablosu, kullanıcıya sadece ID ile bağlı | Modüller arası foreign key kullanmamak |
| 2.3 | Para transferi ve işlem geçmişi (ledger) | `@Transactional`, satır kilidi, deadlock'tan kaçınma |
| 2.4 | Kayıt olunca cüzdanın otomatik açılması | Modüller arası event, eventual consistency |
| — | Kod düzeni: mapper'lar, servis interface + Impl, katman paketleri | Temiz kod yapısı |
| 2.5 | Mutabakat: bakiye ile işlem kayıtları düzenli karşılaştırılır | `@Scheduled` job, tutarlılık kontrolü |
| 2.6 | İstek takibi (correlation ID) ve metrikler | MDC ile log, Micrometer, actuator |
| 2.7 | Aynı transfer isteği iki kez gelirse para bir kez gider | Idempotency key, unique kısıt ile eşzamanlı kopyaların ayrılması |

**Sırada:** 2.8, outbox (event'lerin kaybolmaması).

## 3. Modüller (servisler)

Şu an tek bir uygulama var, ama içi ileride ayrı servis olacak modüllere bölünmüş:

| Modül | Ne yapar | Veritabanı şeması |
|---|---|---|
| `user-module` | Kullanıcı kaydı ve kullanıcı bilgisi | `users` |
| `wallet-module` | Cüzdan, para transferi, işlem geçmişi, mutabakat | `wallet` |
| `admin-module` | Henüz boş (yönetim işleri için ayrıldı) | — |
| `common` | Ortak altyapı: standart yanıt formatı, hata yönetimi, log takibi | — |
| `app` | Uygulamayı başlatan modül, testler burada | — |

Modüller birbirinin içine erişemez. Wallet, kullanıcı adını sadece user modülünün açtığı `UserApi` üzerinden alır. Yeni kullanıcı kaydında user modülü `UserRegistered` event'i yayınlar, wallet modülü de bunu dinleyip cüzdan açar.

## 4. Çalıştırma

Gerekenler: JDK 21, Maven 3.9, isterseniz Docker.

**Seçenek A: Docker olmadan (en kolay, her açılışta temiz veri)**
```powershell
.\run_spring.bat h2
```
Veriler bellekte tutulur, uygulama kapanınca silinir. Rehberdeki örnekleri denemek için en uygun seçenek budur, çünkü her açılışta başlangıç bakiyeleri aynıdır.

**Seçenek B: PostgreSQL ile (veriler kalıcı)**
```powershell
docker compose up -d
```
```powershell
.\run_spring.bat
```
PostgreSQL host'ta **5433** portundadır (kullanıcı/şifre/veritabanı: `wallet`). IntelliJ'de bağlanırken Schemas sekmesinde `users` ve `wallet` şemalarını işaretleyin.

**Seçenek C: Backend de container içinde (JDK/Maven gerekmez, sadece Docker)**
```powershell
docker compose --profile app up -d --build
```
Backend, `Dockerfile` ile imaja çevrilir ve PostgreSQL'in yanında container olarak çalışır. Önce IDE'de veya `run_spring.bat` ile çalışan backend'i kapatın, ikisi de 8080'i ister. Kapatmak istemezseniz farklı bir host portu verin: `$env:BACKEND_PORT=18080; docker compose --profile app up -d --build`.

| İş | Komut |
|---|---|
| Logları izlemek | `docker compose logs -f backend` |
| Kod değişince yeniden kurmak | `docker compose --profile app up -d --build` |
| Backend container'ını durdurmak (DB çalışmaya devam eder) | `docker compose --profile app rm -sf backend` |

Frontend container'ı bu backend'e `wallet-net` ağı üzerinden bağlanır (frontend reposundaki `docs/GETTING_STARTED.md`).

Uygulama `http://localhost:8080` adresinde açılır. Tablolar uygulama açılırken Flyway tarafından otomatik oluşturulur.

**Çalıştığını kontrol etmek için:**
```
GET http://localhost:8080/actuator/health      → {"status":"UP"}
```

## 5. Hazır demo verisi

| Kullanıcı | id | Cüzdan numarası | Başlangıç bakiyesi |
|---|---|---|---|
| Ahmet Yılmaz | 1 | `TR92 0006 1000 0000 1234 5678 90` | 14.850,75 TRY |
| Mehmet Kaya | 2 | `TR33 0006 1000 0000 9876 5432 10` | 1.000,00 TRY |

**Kimlik doğrulama henüz yok.** Uygulama her isteği Ahmet (id=1) yapıyormuş gibi davranır. "Benim cüzdanım" her zaman Ahmet'in cüzdanıdır ve transferler hep Ahmet'ten çıkar. Gerçek giriş sistemi adım 2.11'de gelecek.

## 6. Neleri deneyebilirim?

İstekleri Postman'den veya IntelliJ HTTP Client'tan atabilirsiniz. Tüm POST isteklerinde `Content-Type: application/json` başlığı gerekir. Tutarlar örnekler H2 ile temiz başlangıca göre yazılmıştır.

### 6.1 Cüzdanımı görmek
```
GET http://localhost:8080/api/wallet
```
Ahmet'in adı, cüzdan numarası, bakiyesi ve son 20 işlemi döner. İlk açılışta tek işlem görünür: "Açılış bakiyesi".

### 6.2 Para transferi
Transfer isteklerinde **`Idempotency-Key` başlığı zorunludur**. Her yeni transfer için yeni bir değer gönderin (ör. bir UUID; Postman'de `{{$guid}}` yazabilirsiniz). Neden gerektiği 6.3'te.
```
POST http://localhost:8080/api/wallet/transfers
Idempotency-Key: kira-aralik-1

{
  "toWalletNumber": "TR33 0006 1000 0000 9876 5432 10",
  "amount": 100.00,
  "description": "Kira payı"
}
```
Yanıtta `transferId` ve Ahmet'in yeni bakiyesi (`balanceAfter`: 14750.75) döner. Ardından `GET /api/wallet` ile işlem geçmişinde "Kira payı" satırını görebilirsiniz.

**Hata senaryoları** (hepsi aynı formatta döner: `success: false`, `code`, `message`):

| Ne denenir | Gövde | Beklenen yanıt |
|---|---|---|
| Bakiyeden fazla para | `amount: 999999` | 422 `INSUFFICIENT_BALANCE` |
| Kendine transfer | Ahmet'in kendi cüzdan numarası | 422 `SAME_WALLET_TRANSFER` |
| Olmayan cüzdan | `toWalletNumber: "TR00 1111"` | 404 `RECEIVER_WALLET_NOT_FOUND` |
| Sıfır / negatif tutar | `amount: 0` | 400 `VALIDATION_ERROR` (`data` içinde hangi alanın hatalı olduğu yazar) |
| Kuruştan fazla basamak | `amount: 10.555` | 400 `VALIDATION_ERROR` |
| Bozuk JSON | `{ "amount": ` | 400 `MALFORMED_REQUEST` |
| Olmayan adres | `GET /api/yok` | 404 `NOT_FOUND` |
| `Idempotency-Key` başlığı yok | — | 400 `IDEMPOTENCY_KEY_REQUIRED` |

Reddedilen bir transferde hiçbir bakiye değişmez ve işlem geçmişine satır eklenmez.

### 6.3 Aynı transferi iki kez göndermek (idempotency)
Gerçek hayatta istemci yanıtı alamayabilir (ağ koptu, zaman aşımı) ve aynı isteği tekrar gönderir; ya da kullanıcı butona iki kez basar. Para iki kez gitmemeli.

1. 6.2'deki isteği **aynı `Idempotency-Key` ile** ikinci kez gönderin → yine 200 döner, ama `transferId` ve `balanceAfter` ilk yanıtla **aynıdır**. `GET /api/wallet` ile bakın: para bir kez gitti, işlem geçmişinde tek satır var.
2. Aynı anahtarla **farklı bir tutar** gönderin → 422 `IDEMPOTENCY_KEY_REUSED`. Sistem anahtarın başka bir istek için kullanıldığını anlar.
3. Aynı anahtarla bakiyeden fazla tutar gönderip (422 `INSUFFICIENT_BALANCE`) sonra aynı anahtarla geçerli bir tutar gönderin → transfer yapılır. Reddedilen transferler anahtarı harcamaz.
4. Metrik: `GET /actuator/metrics/wallet.transfers?tag=outcome:replayed` tekrar eden istek sayısını gösterir.

Aynı anahtarla gelen kopyalar **aynı anda** ulaşırsa biri transferi yapar, diğerleri 409 `IDEMPOTENCY_KEY_IN_PROGRESS` alır (bir süre sonra tekrar denediklerinde ilk yanıtı alırlar). Bunu elle denemek zor; `IdempotencyTests` 10 eşzamanlı kopyayla doğrular.

### 6.4 Yeni kullanıcı kaydı ve otomatik cüzdan
```
POST http://localhost:8080/api/users
{
  "fullName": "Elif Demir",
  "email": "elif@example.com"
}
```
201 ile yeni kullanıcının `id`'si döner. Cüzdan **arka planda** açılır: kayıt yanıtı cüzdanı beklemez. Uygulama loglarında `Kullanıcı 3 için cüzdan açıldı: TR...` satırını görürsünüz. PostgreSQL kullanıyorsanız `wallet.wallets` tablosunda 0 bakiyeli yeni cüzdanı görebilirsiniz.

- Aynı e-postayla tekrar kayıt → 409 `EMAIL_ALREADY_REGISTERED` (büyük/küçük harf fark etmez).
- Geçersiz e-posta veya boş ad → 400 `VALIDATION_ERROR`.

> Not: Yeni kullanıcının cüzdanını API'den göremezsiniz, çünkü `GET /api/wallet` hep Ahmet'i döner (giriş sistemi yok). Yeni cüzdanın numarasını veritabanından alıp ona transfer yapabilirsiniz.

### 6.5 Mutabakat (tutarlılık kontrolü)
Sistem her 5 dakikada bir şunları kontrol eder: her cüzdanın bakiyesi işlem kayıtlarının toplamına eşit mi, her transferin iki bacağı var mı ve toplamları sıfır mı. Beklemeden elle de çalıştırabilirsiniz:
```
POST http://localhost:8080/api/admin/reconciliation
```
Normalde `"message": "Tutarsızlık yok"` ve `consistent: true` döner.

**Tutarsızlığı yakalatmak** (sadece PostgreSQL ile): bir bakiyeyi işlem kaydı yazmadan elle değiştirin.
```powershell
docker compose exec postgres psql -U wallet -d wallet -c "update wallet.wallets set balance = balance + 100 where id = 1"
```
Mutabakatı tekrar çalıştırın. `consistent: false` döner ve `balanceMismatches` içinde fark (`difference: 100`) görünür; loglarda ERROR satırı çıkar. Sonra eski haline getirin:
```powershell
docker compose exec postgres psql -U wallet -d wallet -c "update wallet.wallets set balance = balance - 100 where id = 1"
```

### 6.6 İstek takibi (correlation ID)
Her yanıtta bir `X-Correlation-Id` başlığı döner. Uygulama loglarında o isteğe ait her satırda `[cid=...]` olarak aynı değeri görürsünüz. Böylece yüzlerce log satırı arasından tek bir isteğin izini sürebilirsiniz.

- İstekte kendiniz `X-Correlation-Id: deneme-1` gönderin → yanıtta ve loglarda `deneme-1` görünür.
- Kayıt isteğinde de deneyin: arka planda cüzdanı açan thread'in logu da aynı ID'yi taşır.
- Mutabakat job'u kendi ID'sini kullanır: `cid=job-reconciliation-...`.

### 6.7 Metrikler
```
GET http://localhost:8080/actuator/metrics
GET http://localhost:8080/actuator/metrics/wallet.transfers
GET http://localhost:8080/actuator/metrics/wallet.transfers?tag=outcome:success
GET http://localhost:8080/actuator/metrics/wallet.transfers?tag=outcome:INSUFFICIENT_BALANCE
GET http://localhost:8080/actuator/metrics/wallet.reconciliation.mismatches
GET http://localhost:8080/actuator/metrics/http.server.requests
```
Birkaç başarılı ve başarısız transfer yapıp `wallet.transfers` sayacının sonuca göre nasıl arttığını izleyin.

## 7. Otomatik testler

```powershell
mvn install
```
Tüm testler Docker gerektirmez (H2 ile çalışır). Önemli olanlar:

| Test | Ne kanıtlıyor |
|---|---|
| `ModularityTest` | Hiçbir modül başka modülün iç sınıflarına erişmiyor |
| `TransferTests` | Transfer kuralları; **20 eşzamanlı transferde bakiyenin bozulmaması** (kilit sayesinde) |
| `IdempotencyTests` | Aynı anahtarla tekrar eden istekte paranın bir kez gitmesi, eşzamanlı kopyalar |
| `UserRegistrationTests` | Kayıttan sonra cüzdanın event ile açılması |
| `ReconciliationTests` | Veri bilerek bozulduğunda mutabakatın yakalaması |
| `ObservabilityTests` | Correlation ID ve metrikler |
| `WalletModuleTests` | Şemalar arası foreign key olmaması |

Tam liste: [ARCHITECTURE.md §7](ARCHITECTURE.md#7-test).

**GitHub'da otomatik (CI):** Aynı testler `master`'a her push'ta ve her pull request'te GitHub Actions'ta da çalışır (`.github/workflows/ci.yml`). Sonuç repo sayfasında commit'in yanında ✅/❌, ayrıntılı log **Actions** sekmesinde. Değişikliği bir dalda yapıp PR açarsanız, `master`'a girmeden önce testlerin geçip geçmediğini görürsünüz. Kasıtlı bir hata denemesi de bu yüzden dalda yapılmalı, `master`'da değil.

**Hazır imaj (registry):** `master`'daki her commit'in test edilmiş imajı GitHub Container Registry'de durur; derlemeden çekip çalıştırılabilir. Paket private olduğu için önce `read:packages` yetkili bir GitHub token'ı ile `docker login ghcr.io`:
```powershell
docker pull ghcr.io/ayhanozgurbaris/wallet-backend:latest
```
Belirli bir sürüm için `latest` yerine commit SHA'sı yazılır. Paket: repo sayfasının sağ kolonunda **Packages**.

## 8. Henüz olmayanlar (bilinen sınırlar)

- **Giriş sistemi yok:** Herkes Ahmet olarak işlem yapar (2.11).
- **Event kaybolabilir:** Cüzdan açılırken hata olursa ya da uygulama o an kapanırsa kullanıcı cüzdansız kalır (2.8, outbox).
- Kullanıcı başına tek cüzdan ve sadece TRY.
- Mutabakat endpoint'i herkese açık; giriş sistemi gelince sadece yöneticiler kullanabilecek.

## 9. Kod nerede?

| Aradığınız | Yer |
|---|---|
| Endpoint'ler | `*-module/src/main/java/.../internal/controller/` |
| İş kuralları | `.../internal/service/impl/` (sözleşmeler `.../internal/service/` altındaki interface'lerde) |
| Tablolar (SQL) | `*-module/src/main/resources/db/migration/<modül>/` |
| Ayarlar | `app/src/main/resources/application.yml` |
| Testler | `app/src/test/java/com/wallet/` |

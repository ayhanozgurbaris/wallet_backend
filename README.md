# Wallet Backend

Mikroservise dönüştürülmeye hazır **modüler monolit** (Java 21, Spring Boot 3.3, Spring Modulith).

🚀 **Projeyi ilk kez mi görüyorsunuz?** Ne yapıldığı, nasıl çalıştırıldığı ve neler denenebileceği: [docs/GETTING_STARTED.md](docs/GETTING_STARTED.md)

📐 **Mimari, modül kuralları, veri, API ve yol haritası:** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)

## Çalıştırma

```powershell
docker compose up -d        # PostgreSQL
.\run_spring.bat            # PostgreSQL ile
.\run_spring.bat h2         # Docker olmadan, bellek içi H2
```

- API: `GET http://localhost:8080/api/wallet`
- Sağlık: `GET http://localhost:8080/actuator/health`
- Test: `mvn install`

## Yeni modül eklemek

1. `xxx-module/pom.xml` oluştur (`common`'a bağımlı), kök `pom.xml`'de `<modules>` ve `dependencyManagement`'a, `app/pom.xml`'e ekle.
2. `com.wallet.xxx` paketine `package-info.java` ve public API'yi koy, implementasyonu `com.wallet.xxx.internal` altına yaz.
3. `internal` altında bir `ModuleMigration("xxx", "xxx", "classpath:db/migration/xxx")` bean'i tanımla.
4. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) dosyasını güncelle.

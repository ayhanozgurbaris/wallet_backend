# Backend imajı. İki aşamalı (multi-stage) build:
#   1) build:   Maven + JDK ile jar üretilir (büyük imaj, sadece derleme için)
#   2) runtime: Sadece JRE + jar (küçük imaj, çalıştırılan budur)
# Son imaja Maven, kaynak kod ve .m2 önbelleği girmez.

# ---------- 1) build ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src

COPY . .
# --mount=type=cache: indirilen Maven bağımlılıkları build'ler arasında saklanır (imaja girmez),
# böylece her build'de internetten tekrar indirilmez.
# Testler burada çalışmaz: imaj build'i hızlı kalsın; testler CI'da (D2) çalışacak.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests

# ---------- 2) runtime ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Uygulama root olarak çalışmasın: container ele geçirilirse yetkisi kısıtlı olsun.
RUN useradd --system --uid 10001 wallet
USER wallet

COPY --from=build /src/app/target/wallet-backend.jar app.jar

EXPOSE 8080
# Container belleğine göre heap: sabit -Xmx yerine container limitinin %75'i.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]

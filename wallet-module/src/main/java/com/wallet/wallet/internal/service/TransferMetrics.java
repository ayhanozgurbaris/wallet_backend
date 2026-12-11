package com.wallet.wallet.internal.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Transfer iş metrikleri (Micrometer).
 * <p>
 * Metrik = zaman içinde sayılan/ölçülen bir değer. Log "ne oldu?" sorusunu tek tek olaylar için
 * cevaplar; metrik "ne kadar/ne sıklıkla oluyor?" sorusunu toplu olarak cevaplar
 * (ör. "son 5 dakikada kaç transfer yetersiz bakiyeden reddedildi?").
 * <p>
 * {@code wallet.transfers} sayacı {@code outcome} etiketiyle (tag) ayrışır:
 * {@code success}, {@code replayed} (aynı Idempotency-Key ile tekrar), {@code INSUFFICIENT_BALANCE},
 * {@code SAME_WALLET_TRANSFER} ...
 * Etiket değerleri SINIRLI bir kümeden gelmeli: kullanıcı ID'si, tutar gibi sınırsız değerler
 * etiket yapılmaz, yoksa her değer için ayrı bir zaman serisi oluşur ve bellek şişer.
 * <p>
 * Süre ölçümü ayrıca yazılmadı: Spring Boot her endpoint için {@code http.server.requests}
 * zamanlayıcısını otomatik tutar.
 */
@Component
public class TransferMetrics {

    private static final String NAME = "wallet.transfers";

    private final MeterRegistry registry;

    public TransferMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    public void succeeded() {
        counter("success").increment();
    }

    /** Aynı Idempotency-Key ile tekrar gelen istek: para gönderilmedi, eski yanıt döndü. */
    public void replayed() {
        counter("replayed").increment();
    }

    public void rejected(String code) {
        counter(code).increment();
    }

    private Counter counter(String outcome) {
        // Aynı isim + etiketle ikinci çağrıda yeni sayaç oluşmaz, mevcut olan döner.
        return Counter.builder(NAME)
                .description("Transfer denemeleri, sonucuna göre")
                .tag("outcome", outcome)
                .register(registry);
    }
}

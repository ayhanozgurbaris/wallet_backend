package com.wallet.common.logging;

/**
 * Correlation ID: Bir isteğe (veya job çalışmasına) verilen benzersiz kimlik.
 * O işin ürettiği TÜM log satırlarına yazılır; böylece binlerce satır arasından
 * tek bir isteğin hikayesi {@code grep <id>} ile çıkarılabilir.
 * <p>
 * Değer SLF4J'nin MDC'sinde (Mapped Diagnostic Context) tutulur. MDC thread'e bağlı bir
 * anahtar-değer haritasıdır; log pattern'indeki {@code %X{correlationId}} buradan okur.
 */
public final class CorrelationId {

    /** İstek/yanıt başlığı. İstemci gönderirse aynısı kullanılır, göndermezse üretilir. */
    public static final String HEADER = "X-Correlation-Id";

    /** MDC anahtarı (log pattern'inde {@code %X{correlationId}}). */
    public static final String MDC_KEY = "correlationId";

    private CorrelationId() {
    }
}

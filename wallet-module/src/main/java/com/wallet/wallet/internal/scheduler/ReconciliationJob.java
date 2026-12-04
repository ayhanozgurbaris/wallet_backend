package com.wallet.wallet.internal.scheduler;

import com.wallet.common.logging.CorrelationId;
import com.wallet.wallet.internal.service.ReconciliationService;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mutabakatı düzenli aralıklarla çalıştırır. Controller ve consumer gibi ince bir giriş noktasıdır;
 * iş mantığı {@link ReconciliationService}'tedir.
 * <p>
 * Zamanlama cron ifadesiyle ayarlanır: {@code wallet.reconciliation.cron}
 * (saniye dakika saat gün ay haftanın-günü). "-" verilirse job kapanır.
 * <p>
 * Not: Uygulamanın birden fazla kopyası (instance) çalıştığında bu job her kopyada ayrı ayrı çalışır.
 * Mikroservis aşamasında bunu tek kopyada çalıştırmak için kilit (ör. ShedLock) gerekecek.
 */
@Component
class ReconciliationJob {

    private final ReconciliationService reconciliationService;

    ReconciliationJob(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Scheduled(cron = "${wallet.reconciliation.cron}")
    void run() {
        // Job bir HTTP isteğinden gelmediği için CorrelationIdFilter çalışmaz; ID'yi kendimiz veriyoruz.
        // "job-" öneki, logda bu satırların bir istekten değil job'dan geldiğini gösterir.
        MDC.put(CorrelationId.MDC_KEY, "job-reconciliation-" + UUID.randomUUID().toString().substring(0, 8));
        try {
            reconciliationService.reconcile();
        } finally {
            MDC.remove(CorrelationId.MDC_KEY);
        }
    }
}

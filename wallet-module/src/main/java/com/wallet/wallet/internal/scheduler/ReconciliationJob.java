package com.wallet.wallet.internal.scheduler;

import com.wallet.wallet.internal.service.ReconciliationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
        reconciliationService.reconcile();
    }
}

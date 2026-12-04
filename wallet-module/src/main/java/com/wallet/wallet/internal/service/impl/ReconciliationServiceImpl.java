package com.wallet.wallet.internal.service.impl;

import com.wallet.wallet.internal.dto.BalanceMismatch;
import com.wallet.wallet.internal.dto.ReconciliationReport;
import com.wallet.wallet.internal.dto.TransferMismatch;
import com.wallet.wallet.internal.repository.WalletRepository;
import com.wallet.wallet.internal.repository.WalletTransactionRepository;
import com.wallet.wallet.internal.service.ReconciliationService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Transactional(readOnly = true)
class ReconciliationServiceImpl implements ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationServiceImpl.class);

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    /**
     * Son mutabakatta bulunan tutarsızlık sayısı. Gauge (gösterge): sayaç gibi sürekli artmaz,
     * o anki değeri gösterir. İzleme sisteminde "0'dan büyükse alarm ver" kuralı bunun üzerine kurulur.
     */
    private final AtomicInteger lastMismatchCount;
    private final Counter runs;

    ReconciliationServiceImpl(WalletRepository walletRepository, WalletTransactionRepository transactionRepository,
                              MeterRegistry registry) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.lastMismatchCount = registry.gauge("wallet.reconciliation.mismatches", new AtomicInteger(0));
        this.runs = Counter.builder("wallet.reconciliation.runs")
                .description("Mutabakat çalışma sayısı")
                .register(registry);
    }

    @Override
    public ReconciliationReport reconcile() {
        long walletsChecked = walletRepository.count();
        List<BalanceMismatch> balanceMismatches = transactionRepository.findBalanceMismatches();
        List<TransferMismatch> transferMismatches = transactionRepository.findTransferMismatches();

        ReconciliationReport report = new ReconciliationReport(
                Instant.now(), walletsChecked, balanceMismatches, transferMismatches);

        runs.increment();
        lastMismatchCount.set(balanceMismatches.size() + transferMismatches.size());

        if (report.consistent()) {
            log.info("Mutabakat başarılı: {} cüzdan kontrol edildi, tutarsızlık yok", walletsChecked);
        } else {
            balanceMismatches.forEach(m -> log.error(
                    "MUTABAKAT HATASI: cüzdan {} bakiyesi {} ama hareketlerin toplamı {} (fark {})",
                    m.walletId(), m.storedBalance(), m.ledgerBalance(), m.difference()));
            transferMismatches.forEach(m -> log.error(
                    "MUTABAKAT HATASI: transfer {} dengesiz: {} bacak, toplam {}",
                    m.transferId(), m.legCount(), m.legSum()));
        }
        return report;
    }
}

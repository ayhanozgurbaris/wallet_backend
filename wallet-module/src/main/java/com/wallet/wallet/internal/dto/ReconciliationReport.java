package com.wallet.wallet.internal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * Bir mutabakat çalışmasının sonucu.
 */
public record ReconciliationReport(
        Instant checkedAt,
        long walletsChecked,
        List<BalanceMismatch> balanceMismatches,
        List<TransferMismatch> transferMismatches
) {

    /**
     * Hiç tutarsızlık yoksa true.
     * {@code @JsonProperty}: Jackson record'larda sadece bileşenleri (yukarıdaki 4 alan) JSON'a yazar;
     * ek metotların da yazılması için açıkça işaretlenmeleri gerekir.
     */
    @JsonProperty
    public boolean consistent() {
        return balanceMismatches.isEmpty() && transferMismatches.isEmpty();
    }
}

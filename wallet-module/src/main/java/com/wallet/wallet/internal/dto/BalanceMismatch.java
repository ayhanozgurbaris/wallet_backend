package com.wallet.wallet.internal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

/**
 * Bakiyesi, hareketlerinin toplamıyla uyuşmayan cüzdan.
 *
 * @param walletId      cüzdan
 * @param storedBalance wallets.balance kolonundaki değer
 * @param ledgerBalance wallet_transactions'taki hareketlerin toplamı (olması gereken bakiye)
 */
public record BalanceMismatch(Long walletId, BigDecimal storedBalance, BigDecimal ledgerBalance) {

    /** Fark: pozitifse cüzdanda olması gerekenden fazla para görünüyor. */
    @JsonProperty
    public BigDecimal difference() {
        return storedBalance.subtract(ledgerBalance);
    }
}

package com.wallet.wallet.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Bacakları dengesiz transfer. Sağlıklı bir transferin tam iki bacağı vardır ve toplamları sıfırdır
 * (gönderende −X, alıcıda +X). Toplam sıfır değilse para yoktan var olmuş ya da kaybolmuştur.
 *
 * @param transferId transfer
 * @param legCount   bacak sayısı (2 olmalı)
 * @param legSum     bacakların toplamı (0 olmalı)
 */
public record TransferMismatch(UUID transferId, Long legCount, BigDecimal legSum) {
}

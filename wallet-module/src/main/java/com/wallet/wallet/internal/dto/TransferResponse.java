package com.wallet.wallet.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TransferResponse(
        UUID transferId,
        String toWalletNumber,
        BigDecimal amount,
        BigDecimal balanceAfter
) {
}

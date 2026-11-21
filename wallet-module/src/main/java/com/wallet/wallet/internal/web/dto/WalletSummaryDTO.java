package com.wallet.wallet.internal.web.dto;

import java.math.BigDecimal;
import java.util.List;

public record WalletSummaryDTO(
        String userName,
        String walletNumber,
        BigDecimal balance,
        String currency,
        List<TransactionDTO> transactions
) {
    public record TransactionDTO(Long id, String title, BigDecimal amount, String date) {
    }
}

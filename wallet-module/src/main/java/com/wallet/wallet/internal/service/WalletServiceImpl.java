package com.wallet.wallet.internal.service;

import com.wallet.user.UserApi;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO.TransactionDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
class WalletServiceImpl implements WalletService {

    // Diğer modüle sadece public API'si üzerinden erişilir.
    private final UserApi userApi;

    WalletServiceImpl(UserApi userApi) {
        this.userApi = userApi;
    }

    @Override
    public WalletSummaryDTO getWalletSummary() {
        var user = userApi.currentUser();

        // DB eklenene kadar mock veri
        List<TransactionDTO> transactions = List.of(
                new TransactionDTO(1L, "Market Alışverişi", new BigDecimal("-350.50"), "2026-11-18"),
                new TransactionDTO(2L, "Maaş Ödemesi", new BigDecimal("25000.00"), "2026-11-15"),
                new TransactionDTO(3L, "Kahve", new BigDecimal("-85.00"), "2026-11-17")
        );

        return new WalletSummaryDTO(
                user.fullName(),
                "TR92 0006 1000 0000 1234 5678 90",
                new BigDecimal("14850.75"),
                "TRY",
                transactions
        );
    }
}

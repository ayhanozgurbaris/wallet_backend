package com.wallet.modules.wallet.service;

import com.wallet.modules.wallet.dto.WalletSummaryDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class WalletServiceImpl implements WalletService {

    @Override
    public WalletSummaryDTO getWalletSummary() {
        // DB eklenene kadar mock veri
        List<WalletSummaryDTO.TransactionDTO> transactions = List.of(
                new WalletSummaryDTO.TransactionDTO(1L, "Market Alışverişi", new BigDecimal("-350.50"), "2026-11-18"),
                new WalletSummaryDTO.TransactionDTO(2L, "Maaş Ödemesi", new BigDecimal("25000.00"), "2026-11-15"),
                new WalletSummaryDTO.TransactionDTO(3L, "Kahve", new BigDecimal("-85.00"), "2026-11-17")
        );

        return new WalletSummaryDTO(
                "Ahmet Yılmaz",
                "TR92 0006 1000 0000 1234 5678 90",
                new BigDecimal("14850.75"),
                "TRY",
                transactions
        );
    }
}

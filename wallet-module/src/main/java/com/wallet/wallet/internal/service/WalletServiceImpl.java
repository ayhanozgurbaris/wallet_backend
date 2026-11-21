package com.wallet.wallet.internal.service;

import com.wallet.user.UserApi;
import com.wallet.user.UserSummary;
import com.wallet.wallet.internal.persistence.Wallet;
import com.wallet.wallet.internal.persistence.WalletRepository;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO.TransactionDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
class WalletServiceImpl implements WalletService {

    // Diğer modüle sadece public API'si üzerinden erişilir.
    private final UserApi userApi;
    private final WalletRepository walletRepository;
    private final WalletMapper walletMapper;

    WalletServiceImpl(UserApi userApi, WalletRepository walletRepository, WalletMapper walletMapper) {
        this.userApi = userApi;
        this.walletRepository = walletRepository;
        this.walletMapper = walletMapper;
    }

    @Override
    public WalletSummaryDTO getWalletSummary() {
        UserSummary user = userApi.currentUser();                 // 1) user modülüne sor
        Wallet wallet = walletRepository.findByUserId(user.id())  // 2) kendi tablomuzda ID ile ara
                .orElseThrow(WalletNotFoundException::new);

        return walletMapper.toSummary(wallet, user, mockTransactions());
    }

    private static List<TransactionDTO> mockTransactions() {
        return List.of(
                new TransactionDTO(1L, "Market Alışverişi", new BigDecimal("-350.50"), "2026-11-18"),
                new TransactionDTO(2L, "Maaş Ödemesi", new BigDecimal("25000.00"), "2026-11-15"),
                new TransactionDTO(3L, "Kahve", new BigDecimal("-85.00"), "2026-11-17")
        );
    }
}

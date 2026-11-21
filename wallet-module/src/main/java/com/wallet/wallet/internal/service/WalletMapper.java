package com.wallet.wallet.internal.service;

import com.wallet.user.UserSummary;
import com.wallet.wallet.internal.persistence.Wallet;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO;
import com.wallet.wallet.internal.web.dto.WalletSummaryDTO.TransactionDTO;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Wallet entity'si ve diğer kaynaklardan gelen veriyi API DTO'larına dönüştürür.
 */
@Component
class WalletMapper {

    /**
     * Yanıt iki modülün verisini birleştirir: cüzdan bu modülün tablosundan,
     * kullanıcı adı user modülünden (UserApi) gelir. SQL join yok, birleştirme Java'da yapılır.
     */
    WalletSummaryDTO toSummary(Wallet wallet, UserSummary owner, List<TransactionDTO> transactions) {
        return new WalletSummaryDTO(
                owner.fullName(),
                wallet.getWalletNumber(),
                wallet.getBalance(),
                wallet.getCurrency(),
                transactions
        );
    }
}

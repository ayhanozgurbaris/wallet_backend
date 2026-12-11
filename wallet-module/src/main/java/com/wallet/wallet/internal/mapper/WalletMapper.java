package com.wallet.wallet.internal.mapper;

import com.wallet.user.UserSummary;
import com.wallet.wallet.internal.entity.Wallet;
import com.wallet.wallet.internal.entity.WalletTransaction;
import com.wallet.wallet.internal.dto.TransferResponse;
import com.wallet.wallet.internal.dto.WalletSummaryDTO;
import com.wallet.wallet.internal.dto.WalletSummaryDTO.TransactionDTO;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Wallet entity'leri ve diğer kaynaklardan gelen veriyi API DTO'larına dönüştürür.
 */
@Component
public class WalletMapper {

    // Veritabanında zaman UTC tutulur; kullanıcıya Türkiye saatiyle gösterilir.
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Europe/Istanbul");

    /**
     * Yanıt iki modülün verisini birleştirir: cüzdan bu modülün tablosundan,
     * kullanıcı adı user modülünden (UserApi) gelir. SQL join yok, birleştirme Java'da yapılır.
     */
    public WalletSummaryDTO toSummary(Wallet wallet, UserSummary owner, List<WalletTransaction> transactions) {
        return new WalletSummaryDTO(
                owner.fullName(),
                wallet.getWalletNumber(),
                wallet.getBalance(),
                wallet.getCurrency(),
                transactions.stream().map(this::toTransactionDto).toList()
        );
    }

    public TransactionDTO toTransactionDto(WalletTransaction tx) {
        return new TransactionDTO(
                tx.getId(),
                titleOf(tx),
                tx.getAmount(),
                tx.getCreatedAt().atZone(DISPLAY_ZONE).toLocalDate().toString()
        );
    }

    public TransferResponse toTransferResponse(UUID transferId, Wallet to, BigDecimal amount, BigDecimal balanceAfter) {
        return new TransferResponse(transferId, to.getWalletNumber(), amount, balanceAfter);
    }

    /**
     * Daha önce yapılmış bir transferin yanıtını ledger'dan yeniden üretir (idempotent tekrar).
     * Gönderen bacağın tutarı negatiftir; yanıtta pozitif gösterilir. balanceAfter o transferin
     * hemen sonrasındaki bakiyedir, bugünkü bakiye değil: yanıt ilk yanıtla birebir aynı olmalı.
     */
    public TransferResponse toTransferResponse(WalletTransaction outgoingLeg, Wallet to) {
        return new TransferResponse(outgoingLeg.getTransferId(), to.getWalletNumber(),
                outgoingLeg.getAmount().negate(), outgoingLeg.getBalanceAfter());
    }

    private static String titleOf(WalletTransaction tx) {
        if (tx.getDescription() != null && !tx.getDescription().isBlank()) {
            return tx.getDescription();
        }
        return switch (tx.getType()) {
            case OPENING -> "Açılış bakiyesi";
            case TRANSFER_OUT -> "Gönderilen transfer";
            case TRANSFER_IN -> "Gelen transfer";
        };
    }
}

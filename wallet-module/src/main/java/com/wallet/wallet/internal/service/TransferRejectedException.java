package com.wallet.wallet.internal.service;

import com.wallet.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Transferin iş kuralları nedeniyle reddedilmesi. RuntimeException olduğu için
 * fırlatıldığında @Transactional, o ana kadar yapılan tüm değişiklikleri geri alır (rollback).
 */
class TransferRejectedException extends BusinessException {

    private TransferRejectedException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    static TransferRejectedException receiverNotFound() {
        return new TransferRejectedException(HttpStatus.NOT_FOUND,
                "RECEIVER_WALLET_NOT_FOUND", "Alıcı cüzdan bulunamadı");
    }

    static TransferRejectedException sameWallet() {
        return new TransferRejectedException(HttpStatus.UNPROCESSABLE_ENTITY,
                "SAME_WALLET_TRANSFER", "Aynı cüzdana transfer yapılamaz");
    }

    static TransferRejectedException currencyMismatch() {
        return new TransferRejectedException(HttpStatus.UNPROCESSABLE_ENTITY,
                "CURRENCY_MISMATCH", "Farklı para birimindeki cüzdanlar arasında transfer yapılamaz");
    }

    static TransferRejectedException insufficientBalance() {
        return new TransferRejectedException(HttpStatus.UNPROCESSABLE_ENTITY,
                "INSUFFICIENT_BALANCE", "Yetersiz bakiye");
    }
}

package com.wallet.wallet.internal.service;

import com.wallet.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

class WalletNotFoundException extends BusinessException {

    WalletNotFoundException() {
        super(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Kullanıcıya ait cüzdan bulunamadı");
    }
}

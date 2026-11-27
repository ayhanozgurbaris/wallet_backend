package com.wallet.wallet.internal.exception;

import com.wallet.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class WalletNotFoundException extends BusinessException {

    public WalletNotFoundException() {
        super(HttpStatus.NOT_FOUND, "WALLET_NOT_FOUND", "Kullanıcıya ait cüzdan bulunamadı");
    }
}

package com.wallet.user.internal.exception;

import com.wallet.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class EmailAlreadyRegisteredException extends BusinessException {

    public EmailAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Bu e-posta adresiyle kayıtlı bir kullanıcı var");
    }
}

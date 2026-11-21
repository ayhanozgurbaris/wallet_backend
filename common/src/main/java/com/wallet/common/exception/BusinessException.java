package com.wallet.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Beklenen iş kuralı hataları için temel sınıf (ör. yetersiz bakiye).
 * Mesajı istemciye gösterilir, bu yüzden iç detay içermemelidir.
 * Modüller kendi hatalarını bundan türetir, ör. InsufficientBalanceException.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public BusinessException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}

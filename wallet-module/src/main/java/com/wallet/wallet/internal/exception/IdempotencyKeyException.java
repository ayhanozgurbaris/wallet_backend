package com.wallet.wallet.internal.exception;

import com.wallet.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

/**
 * Idempotency-Key başlığıyla ilgili hatalar.
 */
public class IdempotencyKeyException extends BusinessException {

    private IdempotencyKeyException(HttpStatus status, String code, String message) {
        super(status, code, message);
    }

    public static IdempotencyKeyException required() {
        return new IdempotencyKeyException(HttpStatus.BAD_REQUEST,
                "IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key başlığı zorunludur");
    }

    public static IdempotencyKeyException tooLong(int maxLength) {
        return new IdempotencyKeyException(HttpStatus.BAD_REQUEST,
                "IDEMPOTENCY_KEY_INVALID", "Idempotency-Key en fazla " + maxLength + " karakter olabilir");
    }

    /** Aynı anahtar daha önce FARKLI bir istekle kullanılmış: büyük ihtimalle istemci hatası. */
    public static IdempotencyKeyException reusedWithDifferentRequest() {
        return new IdempotencyKeyException(HttpStatus.UNPROCESSABLE_ENTITY,
                "IDEMPOTENCY_KEY_REUSED", "Bu Idempotency-Key farklı bir istekle kullanılmış");
    }

    /** Aynı anahtarla başka bir istek şu an işleniyor (aynı anda gelen iki kopya). */
    public static IdempotencyKeyException inProgress() {
        return new IdempotencyKeyException(HttpStatus.CONFLICT,
                "IDEMPOTENCY_KEY_IN_PROGRESS", "Bu Idempotency-Key ile bir istek zaten işleniyor, biraz sonra tekrar deneyin");
    }
}

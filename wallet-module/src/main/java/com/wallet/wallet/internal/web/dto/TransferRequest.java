package com.wallet.wallet.internal.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Transfer isteği. Anotasyonlar controller'daki {@code @Valid} ile kontrol edilir;
 * kurala uymayan istek servise hiç ulaşmaz, 400 VALIDATION_ERROR döner.
 */
public record TransferRequest(
        @NotBlank(message = "Alıcı cüzdan numarası zorunludur")
        String toWalletNumber,

        @NotNull(message = "Tutar zorunludur")
        @DecimalMin(value = "0.01", message = "Tutar en az 0.01 olmalıdır")
        @Digits(integer = 17, fraction = 2, message = "Tutar en fazla 2 ondalık basamak içerebilir")
        BigDecimal amount,

        @Size(max = 140, message = "Açıklama en fazla 140 karakter olabilir")
        String description
) {
}

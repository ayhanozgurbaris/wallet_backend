package com.wallet.wallet.internal.service;

import com.wallet.wallet.internal.dto.TransferRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Transfer isteğinin parmak izi: aynı içerikteki iki istek aynı değeri, farklı içerikteki iki istek
 * farklı değeri üretir (SHA-256, 64 karakter hex).
 * <p>
 * Idempotency anahtarıyla birlikte saklanır. Aynı anahtar farklı bir istekle gelirse (ör. istemci
 * anahtarı yanlışlıkla iki farklı transferde kullandı) eski sonucu döndürmek yerine hata verilir.
 * <p>
 * Tutar normalize edilir: {@code 100}, {@code 100.0} ve {@code 100.00} aynı istektir.
 */
public final class TransferFingerprint {

    private TransferFingerprint() {
    }

    public static String of(TransferRequest request) {
        String canonical = String.join("\n",
                request.toWalletNumber().trim(),
                request.amount().stripTrailingZeros().toPlainString(),
                Objects.toString(request.description(), ""));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 her JVM'de bulunur", e);
        }
    }
}

package com.wallet.wallet.internal.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * IBAN biçiminde cüzdan numarası üretir: "TRxx xxxx xxxx xxxx xxxx xxxx xx".
 * Not: Gerçek bir IBAN değildir, kontrol basamakları hesaplanmaz. Benzersizliği
 * veritabanındaki unique kısıtı garanti eder.
 */
@Component
public class WalletNumberGenerator {

    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder digits = new StringBuilder("TR");
        for (int i = 0; i < 24; i++) {
            digits.append(random.nextInt(10));
        }
        // Her 4 karakterde bir boşluk
        StringBuilder formatted = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && i % 4 == 0) formatted.append(' ');
            formatted.append(digits.charAt(i));
        }
        return formatted.toString();
    }
}

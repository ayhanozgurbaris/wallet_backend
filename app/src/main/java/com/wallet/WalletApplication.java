package com.wallet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Modüler monolitin giriş noktası. com.wallet altındaki her doğrudan alt paket
 * (user, wallet, admin, common) bir uygulama modülüdür.
 */
@SpringBootApplication
public class WalletApplication {

    public static void main(String[] args) {
        SpringApplication.run(WalletApplication.class, args);
    }
}

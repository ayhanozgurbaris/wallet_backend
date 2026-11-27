/**
 * Cüzdan ve işlem (ledger) modülü.
 * <p>
 * Bakiye değişikliği ile işlem kaydı aynı veritabanı transaction'ında atomik olmalıdır,
 * bu yüzden ikisi ayrı modül/servis değil, bu modülün içindedir.
 * <p>
 * Diğer modüllerin kullanması gereken tipler bu kök pakete konur (ör. WalletApi, olaylar);
 * geri kalan her şey internal altındadır.
 */
@ApplicationModule(displayName = "Wallet", allowedDependencies = {"user", "common"})
package com.wallet.wallet;


import org.springframework.modulith.ApplicationModule;

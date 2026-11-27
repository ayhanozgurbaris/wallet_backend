package com.wallet.wallet.internal.consumer;

import com.wallet.wallet.internal.service.WalletService;

import com.wallet.user.UserRegistered;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * User modülünün "kullanıcı kaydoldu" olayını dinler ve kullanıcıya bir cüzdan açtırır.
 * Controller gibi ince bir giriş noktasıdır: iş mantığı {@link WalletService}'tedir.
 * <p>
 * {@code @ApplicationModuleListener} üç şeyin kısaltmasıdır:
 * <ul>
 *   <li>{@code @TransactionalEventListener}: olayı yayınlayan transaction COMMIT olduktan sonra çalışır.
 *       Kullanıcı kaydı geri alınırsa bu metot hiç çağrılmaz.</li>
 *   <li>{@code @Async}: ayrı bir thread'de çalışır. Kayıt isteği cüzdanın açılmasını beklemez.</li>
 *   <li>{@code @Transactional(REQUIRES_NEW)}: kendi transaction'ını açar. Burada hata olursa
 *       kullanıcı kaydı geri ALINMAZ (o çoktan commit oldu).</li>
 * </ul>
 * Sonuç: Kullanıcı ve cüzdan iki ayrı transaction'da oluşur. Arada çok kısa bir an
 * "kullanıcı var, cüzdanı yok" durumu yaşanır. Buna eventual consistency (sonunda tutarlılık) denir.
 */
@Component
class UserRegisteredListener {

    private final WalletService walletService;

    UserRegisteredListener(WalletService walletService) {
        this.walletService = walletService;
    }

    @ApplicationModuleListener
    void on(UserRegistered event) {
        walletService.openWalletFor(event.userId());
    }
}

package com.wallet.user;

import java.util.Optional;

/**
 * User modülünün diğer modüllere açtığı tek kapı.
 * <p>
 * Diğer modüller sadece bu paketteki (com.wallet.user) tipleri kullanabilir;
 * com.wallet.user.internal altına erişim ModularityTest tarafından engellenir.
 * <p>
 * user-service ayrıldığında bu interface'in implementasyonu, diğer servislerde
 * bir HTTP client (ör. Spring HTTP Interface / OpenFeign) olur; çağıran kod değişmez.
 */
public interface UserApi {

    Optional<UserSummary> findById(Long userId);

    /** Kimlik doğrulama eklenene kadar veritabanındaki demo kullanıcıyı (id=1) döner. */
    UserSummary currentUser();
}

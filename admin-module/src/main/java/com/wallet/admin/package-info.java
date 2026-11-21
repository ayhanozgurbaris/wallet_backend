/**
 * Yönetim modülü (henüz boş).
 * <p>
 * Diğer modüllere sadece onların kök paketindeki API'ler üzerinden erişir.
 * Yeni bir modül eklerken aynı düzeni izleyin: kök pakette public API,
 * internal altında implementasyon, db/migration/&lt;modül&gt; altında kendi şeması.
 */
@ApplicationModule(displayName = "Admin")
package com.wallet.admin;

import org.springframework.modulith.ApplicationModule;

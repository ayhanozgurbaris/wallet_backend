package com.wallet.user.internal;

import com.wallet.user.UserSummary;
import org.springframework.stereotype.Component;

/**
 * User entity'si ile modülün dışarı verdiği/aldığı nesneler arasındaki tüm dönüşümler burada toplanır.
 * <p>
 * Servis sadece iş akışını yönetir, "hangi alan nereye gider" bilgisi bu sınıftadır.
 * Yeni bir DTO eklendiğinde (ör. UserDetailResponse) dönüşüm metodu da buraya eklenir.
 * <p>
 * Dönüşümler çoğalıp elle yazmak yorucu hale gelirse bu sınıf MapStruct ile
 * otomatik üretilen bir interface'e çevrilebilir; kullanan kod değişmez.
 */
@Component
class UserMapper {

    UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getFullName());
    }
}

package com.wallet.user.internal.mapper;

import com.wallet.user.internal.entity.User;

import com.wallet.user.UserSummary;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Saf birim testi: Spring context ve veritabanı yok, bu yüzden milisaniyeler içinde çalışır.
 */
class UserMapperTest {

    private final UserMapper mapper = new UserMapper();

    @Test
    void mapsUserToSummary() {
        User user = new User("Ahmet Yılmaz", "ahmet@example.com");
        // id normalde veritabanı tarafından verilir; testte elle atıyoruz.
        ReflectionTestUtils.setField(user, "id", 42L);

        UserSummary summary = mapper.toSummary(user);

        assertThat(summary).isEqualTo(new UserSummary(42L, "Ahmet Yılmaz"));
    }
}

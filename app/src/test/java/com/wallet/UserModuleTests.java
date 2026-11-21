package com.wallet;

import com.wallet.user.UserApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("h2")
class UserModuleTests {

    @Autowired
    UserApi userApi;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void findsSeededDemoUser() {
        assertThat(userApi.findById(1L))
                .hasValueSatisfying(u -> assertThat(u.fullName()).isEqualTo("Ahmet Yılmaz"));
    }

    @Test
    void returnsEmptyForUnknownUser() {
        assertThat(userApi.findById(999L)).isEmpty();
    }

    @Test
    @Transactional // test bitince değişiklik geri alınır, diğer testler etkilenmez
    void currentUserIsReadFromDatabase() {
        jdbc.update("update users.users set full_name = 'Ayşe Demir' where id = 1");

        assertThat(userApi.currentUser().fullName()).isEqualTo("Ayşe Demir");
    }
}

package com.wallet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bu testler @Transactional DEĞİL: cüzdan, kullanıcı kaydı COMMIT olduktan sonra açılır.
 * Test transaction'ı rollback ile bitseydi commit hiç olmaz, dinleyici hiç çalışmazdı.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class UserRegistrationTests {

    private static final String TEST_EMAIL_PATTERN = "%@registration.test";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        List<Long> ids = jdbc.queryForList("select id from users.users where email like ?", Long.class, TEST_EMAIL_PATTERN);
        for (Long id : ids) {
            jdbc.update("delete from wallet.wallets where user_id = ?", id);
            jdbc.update("delete from users.users where id = ?", id);
        }
    }

    @Test
    void registeringUserOpensWalletViaEvent() throws Exception {
        register("Zeynep Ak", "zeynep@registration.test")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fullName").value("Zeynep Ak"));

        Long userId = jdbc.queryForObject("select id from users.users where email = ?", Long.class,
                "zeynep@registration.test");

        // Cüzdan başka bir thread'de, kayıt commit olduktan sonra açılıyor. Hemen bakarsak
        // henüz olmayabilir; bu yüzden kısa bir süre bekleyerek kontrol ediyoruz.
        Map<String, Object> wallet = awaitWalletOf(userId, Duration.ofSeconds(5));

        assertThat((BigDecimal) wallet.get("balance")).isEqualByComparingTo("0");
        assertThat(wallet.get("currency")).isEqualTo("TRY");
        assertThat((String) wallet.get("wallet_number")).matches("TR\\d{2}( \\d{4}){5} \\d{2}");
    }

    @Test
    void rejectsDuplicateEmail() throws Exception {
        register("Ali Veli", "ali@registration.test").andExpect(status().isCreated());

        register("Başka Biri", "ALI@registration.test") // büyük/küçük harf farkı aynı e-posta sayılır
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void validatesRequest() throws Exception {
        register("", "e-posta-degil")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.fullName").exists())
                .andExpect(jsonPath("$.data.email").exists());
    }

    private ResultActions register(String fullName, String email) throws Exception {
        String body = """
                {"fullName": "%s", "email": "%s"}
                """.formatted(fullName, email);
        return mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private Map<String, Object> awaitWalletOf(Long userId, Duration timeout) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "select balance, currency, wallet_number from wallet.wallets where user_id = ?", userId);
            if (!rows.isEmpty()) {
                return rows.get(0);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Kullanıcı " + userId + " için " + timeout + " içinde cüzdan açılmadı");
    }
}

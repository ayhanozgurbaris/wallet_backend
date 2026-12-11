package com.wallet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.common.exception.BusinessException;
import com.wallet.wallet.internal.dto.TransferRequest;
import com.wallet.wallet.internal.dto.TransferResponse;
import com.wallet.wallet.internal.service.WalletService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Transferde idempotency: aynı Idempotency-Key ile gelen tekrar isteği parayı ikinci kez göndermez.
 * <p>
 * Testler @Transactional DEĞİL: "ilk istek commit oldu, ikinci istek sonra geldi" durumunu gerçekten
 * yaşamak için her istek kendi transaction'ını commit eder. Temizliği @AfterEach yapar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class IdempotencyTests {

    private static final String MEHMET_WALLET = "TR33 0006 1000 0000 9876 5432 10";

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletService walletService;
    @Autowired MeterRegistry registry;
    @Autowired ObjectMapper objectMapper;

    @AfterEach
    void resetToOpeningBalances() {
        jdbc.update("delete from wallet.transfer_idempotency_keys");
        jdbc.update("delete from wallet.wallet_transactions where type <> 'OPENING'");
        jdbc.update("""
                update wallet.wallets w set balance =
                  (select t.amount from wallet.wallet_transactions t where t.wallet_id = w.id and t.type = 'OPENING')
                """);
    }

    @Test
    void retryWithSameKeyReturnsSameResultAndMovesMoneyOnce() throws Exception {
        double replayedBefore = count("replayed");

        JsonNode first = body(transfer("istek-1", "100.00").andExpect(status().isOk()));
        // İstemci yanıtı alamadı (ör. ağ koptu) ve aynı isteği aynı anahtarla tekrar gönderdi.
        JsonNode retry = body(transfer("istek-1", "100.00").andExpect(status().isOk()));

        assertThat(retry.get("data")).isEqualTo(first.get("data")); // transferId, balanceAfter dahil birebir aynı
        assertThat(balanceOfUser(1)).isEqualByComparingTo("14750.75"); // 200 değil, sadece 100 düştü
        assertThat(balanceOfUser(2)).isEqualByComparingTo("1100.00");
        assertThat(transferLegCount()).isEqualTo(2);
        assertThat(count("replayed")).isEqualTo(replayedBefore + 1);
    }

    @Test
    void sameAmountWrittenDifferentlyIsTheSameRequest() throws Exception {
        transfer("istek-2", "100").andExpect(status().isOk());
        transfer("istek-2", "100.00").andExpect(status().isOk());

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14750.75");
    }

    @Test
    void sameKeyWithDifferentRequestIsRejected() throws Exception {
        transfer("istek-3", "100.00").andExpect(status().isOk());

        transfer("istek-3", "250.00")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14750.75");
    }

    @Test
    void rejectedTransferDoesNotUseUpTheKey() throws Exception {
        transfer("istek-4", "20000.00")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));

        // Rollback idempotency satırını da geri aldı: anahtar hiç kullanılmamış sayılır.
        assertThat(jdbc.queryForObject("select count(*) from wallet.transfer_idempotency_keys", Integer.class)).isZero();
        transfer("istek-4", "100.00").andExpect(status().isOk());
    }

    @Test
    void keyIsRequiredAndLimited() throws Exception {
        mockMvc.perform(post("/api/wallet/transfers").contentType(MediaType.APPLICATION_JSON).content(body("100.00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));

        transfer("x".repeat(65), "100.00")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_INVALID"));

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14850.75");
    }

    @Test
    void keysAreTrackedPerUserSoDifferentKeysAreDifferentTransfers() throws Exception {
        transfer("istek-5a", "100.00").andExpect(status().isOk());
        transfer("istek-5b", "100.00").andExpect(status().isOk());

        assertThat(balanceOfUser(1)).isEqualByComparingTo("14650.75");
    }

    /**
     * Aynı isteğin 10 kopyası AYNI ANDA gelir (ör. kullanıcı butona art arda bastı, istemci zaman aşımında
     * tekrar denedi). Hepsi "bu anahtar kayıtlı mı?" sorusuna aynı anda "hayır" cevabını alabilir;
     * para yine de bir kez gitmeli. Bunu unique kısıt sağlar: sadece biri anahtarı yazabilir.
     * Diğerleri ya 409 IDEMPOTENCY_KEY_IN_PROGRESS alır ya da (ilki bittikten sonra geldilerse) aynı yanıtı.
     */
    @Test
    void concurrentDuplicatesMoveMoneyOnlyOnce() throws Exception {
        int copies = 10;
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(copies);
        List<Future<Object>> results = new ArrayList<>();
        TransferRequest request = new TransferRequest(MEHMET_WALLET, new BigDecimal("100.00"), null);

        for (int i = 0; i < copies; i++) {
            results.add(pool.submit(() -> {
                startGate.await();
                try {
                    return walletService.transfer("cift-tiklama", request);
                } catch (BusinessException e) {
                    return e.getCode();
                }
            }));
        }
        startGate.countDown();

        Set<UUID> transferIds = new HashSet<>();
        for (Future<Object> result : results) {
            Object outcome = result.get();
            if (outcome instanceof TransferResponse response) {
                transferIds.add(response.transferId());
            } else {
                assertThat(outcome).isEqualTo("IDEMPOTENCY_KEY_IN_PROGRESS");
            }
        }
        pool.shutdown();

        assertThat(transferIds).hasSize(1); // başarılı yanıtların hepsi AYNI transferi gösteriyor
        assertThat(balanceOfUser(1)).isEqualByComparingTo("14750.75");
        assertThat(transferLegCount()).isEqualTo(2);
    }

    private ResultActions transfer(String idempotencyKey, String amount) throws Exception {
        return mockMvc.perform(post("/api/wallet/transfers")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(amount)));
    }

    private static String body(String amount) {
        return "{\"toWalletNumber\": \"%s\", \"amount\": %s}".formatted(MEHMET_WALLET, amount);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private BigDecimal balanceOfUser(long userId) {
        return jdbc.queryForObject("select balance from wallet.wallets where user_id = ?", BigDecimal.class, userId);
    }

    private int transferLegCount() {
        return jdbc.queryForObject("select count(*) from wallet.wallet_transactions where transfer_id is not null", Integer.class);
    }

    private double count(String outcome) {
        Counter counter = registry.find("wallet.transfers").tag("outcome", outcome).counter();
        return counter == null ? 0 : counter.count();
    }
}
